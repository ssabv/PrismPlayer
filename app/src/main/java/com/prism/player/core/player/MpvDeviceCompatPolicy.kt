package com.prism.player.core.player

import java.util.Locale

/**
 * Pure Kotlin Findroid-style device workaround & dynamic hardware-decode failure policy.
 * ZERO android.* / androidx.* / org.json.* imports so unit tests can compile with kotlinc directly.
 */
enum class CompatFailureKind {
    GPU_NEXT_BROKEN,
    DIRECT_HWDEC_BROKEN,
    COPY_HWDEC_BROKEN
}

data class DeviceCompatRecord(
    val deviceKey: String,
    val codec: String,
    val kind: CompatFailureKind,
    val reason: String,
    val recordedAtMs: Long = 0L
)

data class ResolvedVideoCompat(
    val vo: String,
    val hwdec: String,
    val appliedNotes: List<String>
)

object MpvDeviceCompatLogic {
    private data class AudioOutputRule(
        val manufacturer: String,
        val models: List<String>? = null,
        val broken: String,
        val working: String,
        val reason: String
    ) {
        val specificity: Int get() = if (models == null) 0 else 1
        fun matches(mfg: String, model: String): Boolean =
            manufacturer.equals(mfg.trim(), ignoreCase = true) &&
                (models?.any { it.equals(model.trim(), ignoreCase = true) } ?: true)
    }

    private data class VideoRule(
        val manufacturer: String,
        val models: List<String>? = null,
        val brokenVo: String? = null,
        val brokenHwdec: String? = null,
        val workingVo: String? = null,
        val workingHwdec: String? = null,
        val reason: String
    ) {
        val specificity: Int
            get() = (if (models == null) 0 else 1) +
                listOf(brokenVo, brokenHwdec).count { it != null }
        fun matches(mfg: String, model: String): Boolean =
            manufacturer.equals(mfg.trim(), ignoreCase = true) &&
                (models?.any { it.equals(model.trim(), ignoreCase = true) } ?: true)
    }

    // Verified static rules adapted from Findroid MPVDeviceWorkarounds.kt
    private val staticAudioRules = listOf(
        AudioOutputRule(
            manufacturer = "samsung",
            broken = "aaudio",
            working = "audiotrack",
            reason = "Samsung AAudio 拖动卡死规避"
        )
    )

    private val staticVideoRules = listOf(
        VideoRule(
            manufacturer = "Google",
            models = listOf("Pixel 11", "Pixel 11 Pro", "Pixel 11 Pro XL", "Pixel 11 Pro Fold"),
            brokenHwdec = "mediacodec",
            workingHwdec = "mediacodec-copy",
            reason = "Pixel 11 零拷贝切字幕冻结规避"
        )
    )

    fun buildDeviceKey(manufacturer: String, model: String, sdkInt: Int): String =
        "${manufacturer.trim()}|${model.trim()}|SDK$sdkInt"

    fun normalizeVideoCodec(raw: String): String {
        val s = raw.trim().lowercase(Locale.US)
        if (s.isEmpty() || s == "-") return "*"
        return when {
            s.contains("hevc") || s.contains("h265") || s.contains("h.265") ||
                s.contains("dvhe") || s.contains("dvh1") -> "hevc"
            s.contains("h264") || s.contains("h.264") || s.contains("avc") -> "h264"
            s.contains("av1") || s.contains("av01") -> "av1"
            s.contains("vp9") -> "vp9"
            s.contains("vp8") -> "vp8"
            s.contains("mpeg2") -> "mpeg2"
            s.contains("vc1") || s.contains("vc-1") -> "vc1"
            else -> s.substringBefore(' ').substringAfter('/').ifBlank { "*" }
        }
    }

    fun resolveAudioOutput(
        manufacturer: String,
        model: String,
        requestedAo: String
    ): Pair<String, String?> {
        val reqTokens = requestedAo.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        val primary = reqTokens.firstOrNull().orEmpty().ifBlank { requestedAo }
        val rule = staticAudioRules
            .filter { it.matches(manufacturer, model) && reqTokens.any { tok -> tok.equals(it.broken, ignoreCase = true) } }
            .maxByOrNull { it.specificity }
            ?: return requestedAo to null
        return if (primary.equals(rule.broken, ignoreCase = true) || requestedAo.equals(rule.broken, ignoreCase = true)) {
            rule.working to rule.reason
        } else {
            val filtered = reqTokens.filterNot { it.equals(rule.broken, ignoreCase = true) }
            val result = if (filtered.isNotEmpty()) filtered.joinToString(",") else rule.working
            result to rule.reason
        }
    }

    fun resolveVideoConfig(
        manufacturer: String,
        model: String,
        deviceKey: String,
        codecRaw: String,
        requestedVo: String,
        requestedHwdec: String,
        records: List<DeviceCompatRecord>
    ): ResolvedVideoCompat {
        var vo = requestedVo
        var hwdec = requestedHwdec
        val notes = mutableListOf<String>()
        val normCodec = normalizeVideoCodec(codecRaw)

        // 1. Static Findroid manufacturer/model rules (most specific wins).
        val staticMatch = staticVideoRules
            .filter {
                it.matches(manufacturer, model) &&
                    (it.brokenVo == null || it.brokenVo.equals(vo, ignoreCase = true)) &&
                    (it.brokenHwdec == null || hwdec.split(',').any { tok -> tok.trim().equals(it.brokenHwdec, ignoreCase = true) } &&
                        hwdec.startsWith(it.brokenHwdec, ignoreCase = true))
            }
            .maxByOrNull { it.specificity }
        if (staticMatch != null) {
            staticMatch.workingVo?.let { vo = it }
            staticMatch.workingHwdec?.let { hwdec = it }
            notes.add(staticMatch.reason)
        }

        // 2. Dynamic per-device & per-codec failure records (never leak across devices or unrelated codecs).
        val matchingRecords = records.filter { rec ->
            rec.deviceKey.equals(deviceKey, ignoreCase = true) &&
                (rec.codec == "*" || (normCodec != "*" && rec.codec.equals(normCodec, ignoreCase = true)))
        }

        if (vo.equals("gpu-next", ignoreCase = true) &&
            matchingRecords.any { it.kind == CompatFailureKind.GPU_NEXT_BROKEN }
        ) {
            vo = "gpu"
            notes.add("已规避本机异常 gpu-next → gpu")
        }

        if (!hwdec.equals("no", ignoreCase = true)) {
            val copyBroken = matchingRecords.any { it.kind == CompatFailureKind.COPY_HWDEC_BROKEN }
            val directBroken = matchingRecords.any { it.kind == CompatFailureKind.DIRECT_HWDEC_BROKEN }
            if (copyBroken) {
                hwdec = "no"
                notes.add("已规避本机 $normCodec 硬解拷贝异常 → 软解")
            } else if (directBroken && hwdec.startsWith("mediacodec", ignoreCase = true) &&
                !hwdec.startsWith("mediacodec-copy", ignoreCase = true)
            ) {
                hwdec = "mediacodec-copy,mediacodec"
                notes.add("已规避本机 $normCodec 直出异常 → 拷贝硬解")
            }
        }

        return ResolvedVideoCompat(vo = vo, hwdec = hwdec, appliedNotes = notes)
    }

    fun upsertRecord(
        existing: List<DeviceCompatRecord>,
        record: DeviceCompatRecord,
        maxSize: Int = 32
    ): List<DeviceCompatRecord> {
        val normRecord = record.copy(codec = normalizeVideoCodec(record.codec))
        val filtered = existing.filterNot {
            it.deviceKey.equals(normRecord.deviceKey, ignoreCase = true) &&
                it.codec.equals(normRecord.codec, ignoreCase = true) &&
                it.kind == normRecord.kind
        }
        return (filtered + normRecord).takeLast(maxSize.coerceAtLeast(1))
    }

    fun clearRecordsForManualRecovery(
        existing: List<DeviceCompatRecord>,
        deviceKey: String,
        recoverVo: Boolean,
        recoverHwdec: Boolean
    ): List<DeviceCompatRecord> {
        if (!recoverVo && !recoverHwdec) return existing
        return existing.filterNot { rec ->
            rec.deviceKey.equals(deviceKey, ignoreCase = true) && (
                (recoverVo && rec.kind == CompatFailureKind.GPU_NEXT_BROKEN) ||
                    (recoverHwdec && (rec.kind == CompatFailureKind.DIRECT_HWDEC_BROKEN || rec.kind == CompatFailureKind.COPY_HWDEC_BROKEN))
                )
        }
    }
}
