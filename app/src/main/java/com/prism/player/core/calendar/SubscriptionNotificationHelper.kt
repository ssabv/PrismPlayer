package com.prism.player.core.calendar

import android.Manifest
import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.prism.player.MainActivity
import com.prism.player.R
import com.prism.player.core.server.MediaServerClient
import com.prism.player.core.server.MediaServerConfig
import java.time.LocalDate

/**
 * 追剧订阅系统通知助手：
 * 当已订阅的剧集有新集入库或今日更新时，通过系统通知栏提醒用户（去重防打扰）。
 */
object SubscriptionNotificationHelper {
    private const val CHANNEL_ID = "prism_series_updates"
    private const val CHANNEL_NAME = "追剧更新提醒"
    private const val PREFS_NAME = "prism_sub_notified_eps"
    private const val KEY_NOTIFIED_SET = "notified_keys"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "订阅的追剧有新集入库或今日更新时发送通知提醒"
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    fun requestPermissionIfNeeded(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
            return
        }
        val activity = context as? Activity ?: return
        runCatching {
            ActivityCompat.requestPermissions(activity, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 9103)
        }
    }

    fun canNotify(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                return false
            }
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun notifyNewEpisodeIfUnseen(
        context: Context,
        serverId: String,
        seriesId: String,
        seriesName: String,
        ep: MediaServerClient.SeriesScheduleEpisode
    ) {
        if (!canNotify(context)) return
        ensureChannel(context)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val notified = prefs.getStringSet(KEY_NOTIFIED_SET, emptySet())?.toMutableSet() ?: mutableSetOf()
        val key = "${serverId}_${seriesId}_S${ep.seasonNumber}E${ep.episodeNumber}_${if (ep.inLibrary) "lib" else "air"}"
        if (key in notified) return

        val epCode = "S${ep.seasonNumber}E${ep.episodeNumber}"
        val statusDesc = if (ep.inLibrary) "已入库，点击立即观看" else "今日更新"
        val title = "《$seriesName》更新提醒"
        val body = buildString {
            append(epCode)
            if (ep.name.isNotBlank()) append(" · ${ep.name}")
            append("（$statusDesc）")
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            key.hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        try {
            NotificationManagerCompat.from(context).notify(key.hashCode(), notification)
            notified.add(key)
            // Keep set bounded
            val trimmed = if (notified.size > 400) notified.toList().takeLast(300).toSet() else notified
            prefs.edit().putStringSet(KEY_NOTIFIED_SET, trimmed).apply()
        } catch (_: SecurityException) {
            return
        } catch (_: Throwable) {
            return
        }
    }

    /**
     * 检查指定单部已订阅剧集的排期，若有近 3 天内新入库或今日更新的集数则发通知。
     */
    fun notifyFromScheduleIfSubscribed(
        context: Context,
        serverId: String,
        seriesId: String,
        seriesName: String,
        schedule: MediaServerClient.SeriesScheduleResult?
    ) {
        if (schedule == null) return
        val today = LocalDate.now()
        val recentCutoff = today.minusDays(3).toString()
        val todayIso = today.toString()
        val latestCandidate = schedule.episodes.lastOrNull { ep ->
            val d = ep.airDate.take(10)
            (ep.inLibrary && !ep.isPlayed && d.length == 10 && d >= recentCutoff && d <= todayIso) ||
                (!ep.inLibrary && d == todayIso)
        } ?: return
        notifyNewEpisodeIfUnseen(context, serverId, seriesId, seriesName, latestCandidate)
    }
}
