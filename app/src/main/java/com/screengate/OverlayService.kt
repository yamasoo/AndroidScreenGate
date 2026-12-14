package com.screengate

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
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import org.json.JSONObject

/** 前景服務：顯示遮擋畫面期間保持 App 存活，並提供「提前結束」通知按鈕。 */
class OverlayService : Service() {
    private var controller: OverlayController? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            controller?.dismiss() ?: finish()
            return START_NOT_STICKY
        }
        val rule = intent?.getStringExtra(EXTRA_JSON)?.let {
            try { Rule.fromJson(JSONObject(it)) } catch (_: Exception) { null }
        }
        val preview = intent?.getBooleanExtra(EXTRA_PREVIEW, false) ?: false

        // startForegroundService 之後一定要在 5 秒內呼叫 startForeground
        goForeground(rule, preview)

        if (controller?.isShowing == true) return START_NOT_STICKY   // 已經在顯示，忽略這次
        if (rule == null) { finish(); return START_NOT_STICKY }

        controller = OverlayController(this, rule, preview) { finish() }.also { it.show() }
        active = controller?.isShowing == true
        return START_NOT_STICKY
    }

    private fun finish() {
        active = false
        controller = null
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        active = false
        controller?.removeNow()
        controller = null
        super.onDestroy()
    }

    private fun goForeground(rule: Rule?, preview: Boolean) {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "遮擋畫面", NotificationManager.IMPORTANCE_LOW)
        )
        val b = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle(rule?.name ?: "畫面守門員")
            .setContentText(if (preview) "預覽中" else "休息時間")
            .setOngoing(true)
            .setSilent(true)
        if (rule != null && (rule.dismiss != Rule.DISMISS_NONE || preview)) {
            val stop = PendingIntent.getService(
                this, 1, Intent(this, OverlayService::class.java).setAction(ACTION_STOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            b.addAction(0, "提前結束", stop)
        }
        val type = if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        ServiceCompat.startForeground(this, NOTIF_ID, b.build(), type)
    }

    companion object {
        @Volatile var active = false
        private const val CHANNEL = "overlay"
        private const val NOTIF_ID = 42
        private const val ACTION_STOP = "com.screengate.STOP"
        private const val EXTRA_JSON = "rule_json"
        private const val EXTRA_PREVIEW = "preview"

        fun start(c: Context, rule: Rule, preview: Boolean = false) {
            val i = Intent(c, OverlayService::class.java)
                .putExtra(EXTRA_JSON, rule.toJson().toString())
                .putExtra(EXTRA_PREVIEW, preview)
            try {
                ContextCompat.startForegroundService(c, i)
            } catch (e: Exception) {
                // 少數機型在背景不准開前景服務 → 直接顯示（沒有通知列按鈕，但功能照常）
                OverlayController(c.applicationContext, rule, preview) {}.show()
            }
        }
    }
}
