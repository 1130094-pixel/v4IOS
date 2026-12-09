package com.aquosr9.homeindicator.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.provider.Settings
import com.aquosr9.homeindicator.R
import com.aquosr9.homeindicator.overlay.LandscapeOverlayController
import com.aquosr9.homeindicator.ui.MainActivity

/**
 * 超輕量純淨前景服務（相容 Android 14 / 15 / 16，無任何分享螢幕或錄影權限）：
 * - 僅使用 specialUse 型別，不顯示系統螢幕投放／錄影圖示
 * - 僅於橫向時掛載霧面模糊懸浮條，直向時 0 繪圖記憶體
 */
class HomeIndicatorService : Service() {

    private lateinit var controller: LandscapeOverlayController

    override fun onCreate() {
        super.onCreate()
        controller = LandscapeOverlayController(this)
        ensureNotificationChannel()
        startForeground(
            NOTIFICATION_ID,
            buildNotification(),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP || !Settings.canDrawOverlays(this)) {
            controller.stopMonitoring()
            stopSelf()
            return START_NOT_STICKY
        }

        controller.startMonitoring()
        return START_STICKY
    }

    override fun onDestroy() {
        controller.stopMonitoring()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun ensureNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return

        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_MIN
        ).apply {
            setShowBadge(false)
            enableLights(false)
            enableVibration(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            100,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_pill)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(getString(R.string.notification_text))
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setCategory(Notification.CATEGORY_SERVICE)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "aquos_r9_home_indicator_channel"
        private const val NOTIFICATION_ID = 9001

        private const val ACTION_START = "com.aquosr9.homeindicator.action.START"
        private const val ACTION_STOP = "com.aquosr9.homeindicator.action.STOP"

        fun start(context: Context) {
            val appCtx = context.applicationContext
            if (!Settings.canDrawOverlays(appCtx)) return
            val intent = Intent(appCtx, HomeIndicatorService::class.java).setAction(ACTION_START)
            try {
                appCtx.startForegroundService(intent)
            } catch (_: Exception) {
            }
        }

        fun stop(context: Context) {
            val appCtx = context.applicationContext
            appCtx.stopService(Intent(appCtx, HomeIndicatorService::class.java))
        }
    }
}
