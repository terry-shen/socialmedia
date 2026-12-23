package com.deepseed.casting.player

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.deepseed.casting.MainActivity
import com.deepseed.casting.R

/**
 * 电视 WebView 播放的前台保活服务。
 *
 * 真正的音频/视频仍由电视 WebView 持有；这个服务只负责在电视播放期间把
 * 进程提升为前台并显示常驻通知，避免 App 进入后台后因为进程优先级降低
 * 而切断网页声音。页面/WebView 本身不会被卸载。
 */
class TvPlaybackService : Service() {
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopPlayback()
            return START_NOT_STICKY
        }
        startForegroundCompat()
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onTaskRemoved(rootIntent: Intent?) {
        stopPlayback()
    }

    override fun onDestroy() {
        releaseWakeLock()
        super.onDestroy()
    }

    private fun startForegroundCompat() {
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_tv)
            .setContentTitle("声视界正在播放电视")
            .setContentText("点按返回电视页")
            .setContentIntent(
                PendingIntent.getActivity(
                    this,
                    0,
                    Intent(this, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        acquireWakeLock()
    }

    private fun stopPlayback() {
        releaseWakeLock()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        stopSelf()
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val manager = getSystemService(PowerManager::class.java)
        wakeLock = manager.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "Casting:TvPlayback"
        ).apply {
            setReferenceCounted(false)
            acquire()
        }
    }

    private fun releaseWakeLock() {
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            "电视后台播放",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "电视页面在后台继续播放时显示"
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        private const val CHANNEL_ID = "tv_playback"
        private const val NOTIFICATION_ID = 2901
        private const val ACTION_START = "com.deepseed.casting.action.START_TV_PLAYBACK"
        private const val ACTION_STOP = "com.deepseed.casting.action.STOP_TV_PLAYBACK"

        fun start(context: Context) {
            try {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, TvPlaybackService::class.java).setAction(ACTION_START)
                )
            } catch (_: Throwable) {
                // 后台启动前台服务可能被系统限制；不要因为保活失败打断页面播放。
            }
        }

        fun stop(context: Context) {
            // 显式 stopService 会进入 onDestroy 并释放 WakeLock/通知；已经停止时无副作用。
            try {
                context.stopService(Intent(context, TvPlaybackService::class.java))
            } catch (_: Throwable) {
            }
        }
    }
}
