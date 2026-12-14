package com.screengate

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat

/** 使用時間累計：螢幕亮著時才加總，達到門檻就遮罩並歸零。 */
object Usage {
    private fun prefs(c: Context) = c.getSharedPreferences("screengate", Context.MODE_PRIVATE)

    fun acc(c: Context, id: String): Long = prefs(c).getLong("acc_$id", 0L)

    fun resetAll(c: Context) {
        val e = prefs(c).edit()
        Store.loadRules(c).forEach { e.putLong("acc_${it.id}", 0L) }
        e.apply()
    }

    fun add(c: Context, deltaMs: Long) {
        for (r in Store.loadRules(c)) {
            if (!r.enabled || r.mode != Rule.MODE_INTERVAL) continue
            val v = acc(c, r.id) + deltaMs
            if (v >= r.intervalMin * 60_000L) {
                prefs(c).edit().putLong("acc_${r.id}", 0L).apply()
                OverlayService.start(c, r)
            } else {
                prefs(c).edit().putLong("acc_${r.id}", v).apply()
            }
        }
    }
}

/** 常駐的計時服務，只在有間隔規則時執行。 */
class MonitorService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var lastTick = SystemClock.elapsedRealtime()
    private var screenOn = true
    private var offAt = 0L

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            when (i.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    screenOn = false
                    offAt = System.currentTimeMillis()
                }
                Intent.ACTION_SCREEN_ON -> {
                    val idle = System.currentTimeMillis() - offAt
                    if (offAt > 0 && idle >= Store.idleResetMin(c) * 60_000L) Usage.resetAll(c)
                    screenOn = true
                    lastTick = SystemClock.elapsedRealtime()
                }
            }
        }
    }

    private val tick = object : Runnable {
        override fun run() {
            val now = SystemClock.elapsedRealtime()
            val delta = now - lastTick
            lastTick = now
            // 只計螢幕亮著、而且沒有正在遮罩的時間；間隔異常大（例如深度睡眠）就忽略
            if (screenOn && !OverlayService.active && delta in 1L..(TICK_MS * 2)) {
                Usage.add(this@MonitorService, delta)
            }
            handler.postDelayed(this, TICK_MS)
        }
    }

    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "使用時間計時", NotificationManager.IMPORTANCE_MIN)
        )
        val notif = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle("畫面守門員")
            .setContentText("使用時間計時中")
            .setOngoing(true)
            .setSilent(true)
            .build()
        val type = if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        ServiceCompat.startForeground(this, NOTIF_ID, notif, type)

        ContextCompat.registerReceiver(
            this, screenReceiver,
            IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_SCREEN_OFF)
            },
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        screenOn = getSystemService(PowerManager::class.java).isInteractive
        lastTick = SystemClock.elapsedRealtime()
        handler.post(tick)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!hasIntervalRules(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        try { unregisterReceiver(screenReceiver) } catch (_: Exception) {}
        super.onDestroy()
    }

    companion object {
        private const val TICK_MS = 30_000L
        private const val CHANNEL = "monitor"
        private const val NOTIF_ID = 43

        fun hasIntervalRules(c: Context) =
            Store.isGlobalEnabled(c) && Store.loadRules(c).any { it.enabled && it.mode == Rule.MODE_INTERVAL }

        /** 有間隔規則就啟動，沒有就停止 */
        fun refresh(c: Context) {
            if (hasIntervalRules(c)) {
                try {
                    ContextCompat.startForegroundService(c, Intent(c, MonitorService::class.java))
                } catch (_: Exception) {
                    // 背景限制導致啟動失敗時，下次開 App 會再排一次
                }
            } else {
                c.stopService(Intent(c, MonitorService::class.java))
            }
        }
    }
}
