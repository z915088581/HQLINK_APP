package com.hqzl.car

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
import androidx.core.content.ContextCompat

/**
 * 前台下载保活服务：应用切到后台时继续完成更新包下载，并在通知栏展示实时进度。
 * 点击通知回到应用即进入安装/授权环节。
 */
class UpdateDownloadService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel(this)
        val notification = buildNotification(this, "正在准备下载更新…", null)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
            } else {
                startForeground(NOTIF_ID, notification)
            }
        } catch (_: Exception) {
            stopSelf()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_NOT_STICKY

    companion object {
        private const val CHANNEL_ID = "hq_update_download"
        private const val NOTIF_ID = 0x4851
        private const val DONE_NOTIF_ID = 0x4852

        fun start(ctx: Context, label: String) {
            try {
                val app = ctx.applicationContext
                ensureChannel(app)
                ContextCompat.startForegroundService(app, Intent(app, UpdateDownloadService::class.java))
                update(app, null, 0, 0, "正在连接更新服务器（$label）")
            } catch (_: Exception) {
            }
        }

        fun update(ctx: Context, percent: Int?, bytes: Long, total: Long, label: String? = null) {
            try {
                val app = ctx.applicationContext
                val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
                val text = if (percent != null) {
                    buildString {
                        append("后台下载中 ")
                        append(percent)
                        append("%")
                        if (total > 0) append(" · ${fmtSize(bytes)} / ${fmtSize(total)}")
                    }
                } else {
                    label ?: "正在连接更新服务器…"
                }
                nm.notify(NOTIF_ID, buildNotification(app, text, percent))
            } catch (_: Exception) {
            }
        }

        /** 后台下载完成：结束后台服务，改发可点击的「下载完成，点击安装」通知 */
        fun complete(ctx: Context, label: String) {
            val app = ctx.applicationContext
            try {
                app.stopService(Intent(app, UpdateDownloadService::class.java))
            } catch (_: Exception) {
            }
            try {
                val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                nm?.cancel(NOTIF_ID)
                val open = Intent(app, ComposeMainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                }
                val pi = PendingIntent.getActivity(
                    app, 0, open,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val done = NotificationCompat.Builder(app, CHANNEL_ID)
                    .setSmallIcon(android.R.drawable.stat_sys_download_done)
                    .setContentTitle("红旗LINK 更新下载完成")
                    .setContentText("点击返回应用安装 $label")
                    .setContentIntent(pi)
                    .setAutoCancel(true)
                    .setPriority(NotificationCompat.PRIORITY_LOW)
                    .setCategory(NotificationCompat.CATEGORY_PROGRESS)
                    .build()
                nm?.notify(DONE_NOTIF_ID, done)
            } catch (_: Exception) {
            }
        }

        fun stop(ctx: Context) {
            try {
                val app = ctx.applicationContext
                app.stopService(Intent(app, UpdateDownloadService::class.java))
            } catch (_: Exception) {
            }
            try {
                val app = ctx.applicationContext
                val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                nm?.cancel(NOTIF_ID)
                nm?.cancel(DONE_NOTIF_ID)
            } catch (_: Exception) {
            }
        }

        private fun ensureChannel(ctx: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) != null) return
            val channel = NotificationChannel(CHANNEL_ID, "应用更新下载", NotificationManager.IMPORTANCE_LOW).apply {
                description = "后台下载新版本安装包时显示进度"
                setShowBadge(false)
                enableLights(false)
                enableVibration(false)
            }
            nm.createNotificationChannel(channel)
        }

        private fun buildNotification(ctx: Context, text: String, percent: Int?): Notification {
            val open = Intent(ctx, ComposeMainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            val pi = PendingIntent.getActivity(
                ctx, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val builder = NotificationCompat.Builder(ctx, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.stat_sys_download)
                .setContentTitle("红旗LINK 更新下载")
                .setContentText(text)
                .setContentIntent(pi)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            if (percent != null) {
                builder.setProgress(100, percent.coerceIn(0, 100), false)
            } else {
                builder.setProgress(0, 0, true)
            }
            return builder.build()
        }

        private fun fmtSize(bytes: Long): String {
            if (bytes <= 0) return "0 B"
            val kb = 1024.0
            val mb = kb * 1024
            return when {
                bytes >= mb -> String.format("%.1f MB", bytes / mb)
                bytes >= kb -> String.format("%.0f KB", bytes / kb)
                else -> "$bytes B"
            }
        }
    }
}