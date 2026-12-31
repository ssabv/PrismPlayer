package com.prism.player.core.download

enum class DownloadStatus(val label: String) {
    QUEUED("排队中"),
    DOWNLOADING("下载中"),
    PAUSED("已暂停"),
    COMPLETED("已下载"),
    FAILED("失败")
}

data class DownloadTask(
    val id: String,
    val title: String,
    val subtitle: String = "",
    val seriesId: String? = null,
    val seriesTitle: String? = null,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val mediaItemId: String,
    val serverId: String? = null,
    val serverName: String = "",
    val posterUrl: String = "",
    val specLine: String = "",
    val hdrTag: String = "",
    val sourceUri: String,
    val entryUri: String = "",
    val userAgent: String = "",
    val authorization: String = "",
    val customHeaders: Map<String, String> = emptyMap(),
    val localFilePath: String,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = -1L,
    val speedBytesPerSec: Long = 0L,
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val errorMessage: String? = null,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)
