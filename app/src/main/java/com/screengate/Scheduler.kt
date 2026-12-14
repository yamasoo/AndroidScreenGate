package com.screengate

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import java.util.Calendar

/** 用 AlarmManager 幫每條規則排下一次觸發時間。 */
object Scheduler {
    private const val ACTION_FIRE = "com.screengate.FIRE"
    private const val EXTRA_RULE = "rule_id"

    fun scheduleAll(c: Context) {
        Store.loadRules(c).forEach { schedule(c, it) }
        MonitorService.refresh(c)
    }

    fun schedule(c: Context, r: Rule, from: Long = System.currentTimeMillis()) {
        val am = c.getSystemService(AlarmManager::class.java)
        val pi = pending(c, r.id)
        am.cancel(pi)
        // 間隔模式改用使用時間計時，由 MonitorService 處理
        if (r.mode == Rule.MODE_INTERVAL) {
            MonitorService.refresh(c)
            return
        }
        if (!Store.isGlobalEnabled(c) || !r.enabled) return
        val t = nextTrigger(r, from) ?: return
        if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi)   // 沒有精準鬧鐘權限時退而求其次
        } else {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi)
        }
    }

    fun cancel(c: Context, id: String) {
        c.getSystemService(AlarmManager::class.java).cancel(pending(c, id))
        MonitorService.refresh(c)
    }

    private fun pending(c: Context, id: String): PendingIntent = PendingIntent.getBroadcast(
        c, id.hashCode(),
        Intent(c, AlarmReceiver::class.java).setAction(ACTION_FIRE).putExtra(EXTRA_RULE, id),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    fun ruleIdFrom(i: Intent): String? = i.getStringExtra(EXTRA_RULE)

    fun nextTrigger(r: Rule, from: Long): Long? = when (r.mode) {
        Rule.MODE_INTERVAL -> {
            val step = r.intervalMin.coerceAtLeast(1) * 60_000L
            val t = from + step
            if (r.activeStart == r.activeEnd || inWindow(minuteOfDay(t), r.activeStart, r.activeEnd)) t
            else nextAt(t, r.activeStart) + step   // 不在時段內 → 等時段開始後再過一個間隔
        }
        else -> nextDaily(r, from)
    }

    private fun minuteOfDay(t: Long): Int {
        val c = Calendar.getInstance().apply { timeInMillis = t }
        return c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE)
    }

    private fun inWindow(m: Int, s: Int, e: Int) = if (s < e) m in s until e else (m >= s || m < e)

    /** t 之後第一個「minute 分」的時間點 */
    private fun nextAt(t: Long, minute: Int): Long {
        val c = Calendar.getInstance().apply {
            timeInMillis = t
            set(Calendar.HOUR_OF_DAY, minute / 60); set(Calendar.MINUTE, minute % 60)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        if (c.timeInMillis <= t) c.add(Calendar.DAY_OF_YEAR, 1)
        return c.timeInMillis
    }

    private fun nextDaily(r: Rule, from: Long): Long? {
        if (r.times.isEmpty() || r.days == 0) return null
        val sorted = r.times.sorted()
        for (d in 0..7) for (m in sorted) {
            val c = Calendar.getInstance().apply {
                timeInMillis = from
                add(Calendar.DAY_OF_YEAR, d)
                set(Calendar.HOUR_OF_DAY, m / 60); set(Calendar.MINUTE, m % 60)
                set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }
            if (c.timeInMillis <= from + 1000) continue
            val bit = (c.get(Calendar.DAY_OF_WEEK) + 5) % 7   // 週一=0 … 週日=6
            if ((r.days and (1 shl bit)) != 0) return c.timeInMillis
        }
        return null
    }
}

/** 鬧鐘響了 → 先排好下一次，再顯示遮擋畫面 */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val id = Scheduler.ruleIdFrom(i) ?: return
        val rule = Store.getRule(c, id) ?: return
        if (rule.mode == Rule.MODE_INTERVAL) return   // 間隔模式改由 MonitorService 計時
        val now = System.currentTimeMillis()
        // 間隔模式從「這次休息結束」開始算下一次
        val from = if (rule.mode == Rule.MODE_INTERVAL) now + rule.durationSec * 1000L else now
        Scheduler.schedule(c, rule, from)
        if (!Store.isGlobalEnabled(c) || !rule.enabled) return
        OverlayService.start(c, rule)
    }
}

/** 開機、更新 App、改時間或時區後重新排程 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        try {
            Scheduler.scheduleAll(c)
        } catch (_: Exception) {
            // 排程失敗就等下次開 App 再排
        }
    }
}
