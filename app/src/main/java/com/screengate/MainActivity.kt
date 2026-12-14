package com.screengate

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.content.Intent
import android.app.AlertDialog
import android.content.pm.PackageManager
import android.text.InputType
import android.widget.EditText
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {
    private lateinit var body: LinearLayout
    private val notifPerm = registerForActivityResult(ActivityResultContracts.RequestPermission()) { refresh() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.ensureSamples(this)
        body = vbox(16)
        setContentView(ScrollView(this).apply { addView(body) })
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    @SuppressLint("UseSwitchCompatOrMaterialCode", "BatteryLife")
    private fun refresh() {
        body.removeAllViews()

        // ── 權限 ──
        body.add(section("需要的權限"))
        val overlayOk = Settings.canDrawOverlays(this)
        permRow("顯示在其他應用程式上層", overlayOk) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        }
        if (Build.VERSION.SDK_INT >= 33) {
            val ok = checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            permRow("通知（顯示「提前結束」按鈕）", ok) { notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS) }
        }
        val am = getSystemService(AlarmManager::class.java)
        if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
            permRow("精準鬧鐘（準時觸發）", false) {
                startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$packageName")))
            }
        }
        val pm = getSystemService(PowerManager::class.java)
        permRow("不受電池最佳化限制（建議）", pm.isIgnoringBatteryOptimizations(packageName)) {
            startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
        }

        // ── 總開關 ──
        body.add(section("總開關"))
        body.add(Switch(this).apply {
            text = "啟用所有排程"
            textSize = 16f
            isChecked = Store.isGlobalEnabled(this@MainActivity)
            setOnCheckedChangeListener { _, v ->
                Store.setGlobalEnabled(this@MainActivity, v)
                Scheduler.scheduleAll(this@MainActivity)
                refresh()
            }
        })

        // ── 計時 ──
        body.add(section("使用時間計時"))
        body.add(text("間隔模式只計算螢幕亮著的時間。螢幕關閉超過下面設定的分鐘數，就會歸零。", 13f, dim = true))
        body.add(button("閒置歸零：${Store.idleResetMin(this)} 分鐘（點擊修改）") {
            val input = EditText(this@MainActivity).apply {
                setText(Store.idleResetMin(this@MainActivity).toString())
                inputType = InputType.TYPE_CLASS_NUMBER
            }
            AlertDialog.Builder(this@MainActivity)
                .setTitle("螢幕關閉多久後歸零（分鐘，1–120）")
                .setView(input)
                .setPositiveButton("儲存") { _, _ ->
                    input.text.toString().toIntOrNull()?.let { Store.setIdleResetMin(this@MainActivity, it) }
                    refresh()
                }
                .setNegativeButton("取消", null)
                .show()
        }, top = dp(6))

        // ── 規則 ──
        body.add(section("規則"))
        val rules = Store.loadRules(this)
        val fmt = SimpleDateFormat("M/d (E) HH:mm", Locale.TAIWAN)
        val global = Store.isGlobalEnabled(this)
        for (r in rules) {
            val c = card()
            val top = hbox()
            top.add(text(r.name, 16f, bold = true), 0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            top.add(Switch(this).apply {
                isChecked = r.enabled
                setOnCheckedChangeListener { _, v ->
                    r.enabled = v
                    Store.upsert(this@MainActivity, r)
                    Scheduler.schedule(this@MainActivity, r)
                    refresh()
                }
            }, ViewGroup.LayoutParams.WRAP_CONTENT)
            c.add(top)
            c.add(text(r.describe(), 13f, dim = true), top = dp(4))
            val next = if (r.enabled && global && r.mode == Rule.MODE_DAILY) Scheduler.nextTrigger(r, System.currentTimeMillis()) else null
            val nextText = when {
                !global -> "總開關關閉中"
                !r.enabled -> "未啟用"
                r.mode == Rule.MODE_DAILY && next == null -> "沒有可排的時間"
                r.mode == Rule.MODE_INTERVAL -> "使用時間 ${Usage.acc(this, r.id) / 60_000} / ${r.intervalMin} 分鐘"
                else -> "下次：${fmt.format(Date(next))}"
            }
            c.add(text(nextText, 13f, dim = true))
            val btns = hbox()
            btns.add(button("編輯") {
                startActivity(Intent(this, RuleEditActivity::class.java).putExtra("rule_id", r.id))
            }, 0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            btns.add(button("預覽 10 秒") { preview(r) }, 0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            c.add(btns, top = dp(6))
            body.add(c, top = dp(10))
        }
        body.add(button("＋ 新增規則") {
            startActivity(Intent(this, RuleEditActivity::class.java))
        }, top = dp(12))

        body.add(section("圖片"))
        body.add(text("圖片庫目前有 ${Store.listImages(this).size} 張。可以放 PNG、JPG、WebP、GIF、動態 WebP。", 13f, dim = true))
        body.add(button("打開圖片庫") { startActivity(Intent(this, GalleryActivity::class.java)) })

        body.add(section("小提醒"))
        body.add(text(
            "• 間隔模式計的是螢幕亮著的時間，所以會有一個常駐的計時通知。\n" +
            "• 部分手機（小米、OPPO、vivo、三星）要另外允許「自動啟動」或把本 App 設成「不限制」，不然背景排程可能被系統砍掉。\n" +
            "• 遮擋畫面期間通知列仍可下拉；「不能提前關閉」模式下也一樣，萬一卡住可從系統設定強制停止。",
            13f, dim = true
        ))
    }

    private fun permRow(label: String, ok: Boolean, onFix: () -> Unit) {
        val row = hbox()
        row.add(text((if (ok) "✅ " else "⚠️ ") + label, 14f), 0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        if (!ok) row.add(button("去設定", onFix), ViewGroup.LayoutParams.WRAP_CONTENT)
        body.add(row, top = dp(4))
    }

    private fun preview(r: Rule) {
        if (!Settings.canDrawOverlays(this)) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            return
        }
        OverlayService.start(this, r, preview = true)
    }
}
