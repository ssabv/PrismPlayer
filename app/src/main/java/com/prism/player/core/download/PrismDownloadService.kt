package com.prism.player.core.download

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.prism.player.MainActivity
import com.prism.player.R
import com.prism.player.core.player.DownloadStorageLogic
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class PrismDownloadService : Service() {
    companion object {
        private const val CHANNEL_ID = "prism_downloads"
        private const val NOTIF_ID = 4102
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var collectorStarted = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        PrismDownloadManager.init(applicationContext)
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForegroundCompat(buildNotification(PrismDownloadManager.tasks.value))
        if (!collectorStarted) {
            collectorStarted = true
            serviceScope.launch {
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                var idleTicks = 0
                PrismDownloadManager.tasks.collect { list ->
                    val active = list.filter {
                        it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED
                    }
                    if (active.isEmpty()) {
                        idleTicks++
                        // Give newly enqueued items a moment before shutting down service
                        delay(800L)
                        val stillEmpty = PrismDownloadManager.tasks.value.none {
                            it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED
                        }
                        if (stillEmpty) {
                            stopForeground(STOP_FOREGROUND_REMOVE)
                            stopSelf()
                        }
                    } else {
                        idleTicks = 0
                        nm.notify(NOTIF_ID, buildNotification(list))
                    }
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val ch = NotificationChannel(
                CHANNEL_ID,
                "离线下载",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "显示离线缓存影片的下载进度"
                setShowBadge(false)
            }
            nm.createNotificationChannel(ch)
        }
    }

    private fun buildNotification(list: List<DownloadTask>): Notification {
        val active = list.filter {
            it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED
        }
        val primary = active.firstOrNull { it.status == DownloadStatus.DOWNLOADING } ?: active.firstOrNull()
        val totalSpeed = active.sumOf { it.speedBytesPerSec }
        val pct = if (primary != null && primary.totalBytes > 0L) {
            (DownloadStorageLogic.computeProgressFraction(primary.downloadedBytes, primary.totalBytes) * 100f).toInt()
        } else {
            0
        }
        val contentTitle = when {
            active.isEmpty() -> "离线下载已完成"
            active.size == 1 -> primary?.title ?: "正在下载"
            else -> "正在下载 ${active.size} 个任务 · ${primary?.title.orEmpty()}"
        }
        val contentText = if (primary != null) {
            buildString {
                if (primary.totalBytes > 0L) append("${pct}% · ")
                append(DownloadStorageLogic.formatSpeedBytesPerSec(totalSpeed))
            }
        } else {
            "点击返回棱镜播放器"
        }

        val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            piFlags
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(contentTitle)
            .setContentText(contentText)
            .setContentIntent(openIntent)
            .setOngoing(active.isNotEmpty())
            .setOnlyAlertOnce(true)
            .setProgress(100, pct, active.isNotEmpty() && (primary?.totalBytes ?: -1L) <= 0L)
            .build()
    }
}
