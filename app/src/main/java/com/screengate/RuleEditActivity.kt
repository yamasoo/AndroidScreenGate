package com.screengate

import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity

class RuleEditActivity : AppCompatActivity() {
    private lateinit var rule: Rule
    private var isNew = false

    private lateinit var name: EditText
    private lateinit var modeGroup: RadioGroup
    private lateinit var intervalBox: LinearLayout
    private lateinit var dailyBox: LinearLayout
    private lateinit var interval: EditText
    private lateinit var winStart: EditText
    private lateinit var winEnd: EditText
    private lateinit var times: EditText
    private val dayChecks = mutableListOf<CheckBox>()
    private lateinit var duration: EditText

    private lateinit var area: Spinner
    private lateinit var customBox: LinearLayout
    private val custom = mutableListOf<() -> Int>()

    private lateinit var color: Spinner
    private lateinit var dim: () -> Int
    private lateinit var imgAlpha: () -> Int
    private lateinit var fit: Spinner
    private lateinit var imagesInfo: TextView
    private var images = mutableListOf<String>()
    private lateinit var pick: Spinner
    private lateinit var content: Spinner
    private lateinit var contentParamRow: LinearLayout
    private lateinit var contentParamLabel: TextView
    private lateinit var contentParam: EditText
    private lateinit var motion: Spinner
    private lateinit var motionPeriod: EditText
    private lateinit var message: EditText
    private lateinit var countdown: CheckBox

    private lateinit var dismiss: Spinner
    private lateinit var longPress: EditText
    private lateinit var pass: CheckBox

    private val galleryPick = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        res.data?.getStringArrayListExtra("selected")?.let {
            images = it.toMutableList()
            updateImagesInfo()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val ruleId = intent.getStringExtra("rule_id")
        rule = ruleId?.let { Store.getRule(this, it) } ?: Rule().also { isNew = true }
        title = if (isNew) "新增規則" else "編輯規則"
        images = rule.images.toMutableList()

        val body = vbox(16)
        setContentView(ScrollView(this).apply { addView(body) })

        // ── 基本 ──
        name = input(rule.name, "規則名稱")
        body.add(row("名稱", name))

        // ── 時間 ──
        body.add(section("什麼時候"))
        modeGroup = RadioGroup(this).apply {
            orientation = RadioGroup.HORIZONTAL
            addView(RadioButton(this@RuleEditActivity).apply { text = "每隔一段時間"; id = 1001 })
            addView(RadioButton(this@RuleEditActivity).apply { text = "每天固定時間"; id = 1002 })
            check(if (rule.mode == Rule.MODE_INTERVAL) 1001 else 1002)
            setOnCheckedChangeListener { _, _ -> updateVisibility() }
        }
        body.add(modeGroup)

        intervalBox = vbox()
        interval = input(rule.intervalMin.toString(), number = true)
        intervalBox.add(row("每隔（分鐘）", interval))
        winStart = input(if (rule.activeStart == rule.activeEnd) "" else Rule.hm(rule.activeStart), "例 09:00")
        winEnd = input(if (rule.activeStart == rule.activeEnd) "" else Rule.hm(rule.activeEnd), "例 23:00")
        intervalBox.add(row("時段開始", winStart))
        intervalBox.add(row("時段結束", winEnd))
        intervalBox.add(text("時段留空 = 全天。可跨午夜，例如 22:00 到 02:00。", 12f, dim = true))
        body.add(intervalBox)

        dailyBox = vbox()
        times = input(rule.times.sorted().joinToString(", ") { Rule.hm(it) }, "例 12:30, 23:00")
        dailyBox.add(row("時間（逗號分隔）", times))
        val days = hbox()
        for (i in 0..6) {
            val cb = CheckBox(this).apply {
                text = Rule.DAY_NAMES[i]
                isChecked = (rule.days and (1 shl i)) != 0
            }
            dayChecks.add(cb)
            days.add(cb, 0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        dailyBox.add(days)
        body.add(dailyBox)

        duration = input(durInput(rule.durationSec), "秒數，或 分:秒")
        body.add(row("遮擋多久", duration))
        body.add(text("例：90 = 90 秒；5:00 = 5 分鐘", 12f, dim = true))

        // ── 範圍 ──
        body.add(section("遮哪裡"))
        area = spinner(Rule.AREA_NAMES, rule.area) { updateVisibility() }
        body.add(row("範圍", area))
        customBox = vbox()
        listOf("左邊位置" to rule.cx, "上方位置" to rule.cy, "寬度" to rule.cw, "高度" to rule.ch).forEach { (label, v) ->
            val (view, getter) = slider(label, v, if (label == "寬度" || label == "高度") 5 else 0, if (label == "寬度" || label == "高度") 100 else 95)
            customBox.add(view)
            custom.add(getter)
        }
        body.add(customBox)

        // ── 外觀 ──
        body.add(section("顯示什麼"))
        imagesInfo = text("", 14f)
        body.add(imagesInfo)
        body.add(button("從圖片庫挑圖") {
            galleryPick.launch(Intent(this, GalleryActivity::class.java)
                .putExtra("pick", true)
                .putStringArrayListExtra("selected", ArrayList(images)))
        })
        updateImagesInfo()
        pick = spinner(listOf("隨機", "依序輪流"), rule.pickMode)
        body.add(row("挑圖方式", pick))

        content = spinner(Rule.CONTENT_NAMES, rule.content) { updateVisibility() }
        body.add(row("內容", content))
        contentParamLabel = text("", 14f)
        contentParam = input("", number = true)
        contentParamRow = hbox().apply {
            add(contentParamLabel, 0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.38f)
            add(contentParam, 0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.62f)
        }
        body.add(contentParamRow)

        motion = spinner(Rule.MOTION_NAMES, rule.motion)
        body.add(row("動態效果", motion))
        motionPeriod = input(rule.motionPeriod.toString(), number = true)
        body.add(row("效果週期（秒）", motionPeriod))

        fit = spinner(listOf("完整顯示（留邊）", "填滿（裁切）"), rule.fit)
        body.add(row("縮放", fit))
        color = spinner(Rule.COLORS.map { it.first }, Rule.COLORS.indexOfFirst { it.second == rule.bgColor }.coerceAtLeast(0))
        body.add(row("背景色", color))
        slider("背景不透明度", rule.dimAlpha, 0, 100).let { (v, g) -> body.add(v); dim = g }
        slider("圖片不透明度", rule.imageAlpha, 10, 100).let { (v, g) -> body.add(v); imgAlpha = g }

        message = input(rule.message, "留空就不顯示文字")
        body.add(row("文字", message))
        countdown = CheckBox(this).apply { text = "顯示倒數計時"; isChecked = rule.showCountdown }
        body.add(countdown)

        // ── 互動 ──
        body.add(section("怎麼關掉"))
        dismiss = spinner(Rule.DISMISS_NAMES, rule.dismiss)
        body.add(row("關閉方式", dismiss))
        longPress = input(rule.longPressSec.toString(), number = true)
        body.add(row("長按秒數", longPress))
        pass = CheckBox(this).apply {
            text = "觸控穿透：只遮視線、不擋操作（透明度會被系統限制在 80%）"
            isChecked = rule.passThrough
        }
        body.add(pass)

        // ── 按鈕 ──
        val btns = hbox()
        btns.add(button("預覽 10 秒") { collect()?.let { preview(it) } }, 0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        btns.add(button("儲存") { save() }, 0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        body.add(btns, top = dp(20))
        if (!isNew) {
            body.add(button("刪除這條規則") {
                AlertDialog.Builder(this)
                    .setMessage("確定刪除「${rule.name}」？")
                    .setPositiveButton("刪除") { _, _ ->
                        Scheduler.cancel(this, rule.id)
                        Store.delete(this, rule.id)
                        finish()
                    }
                    .setNegativeButton("取消", null)
                    .show()
            }.apply { setTextColor(0xFFE53935.toInt()) })
        }

        updateVisibility()
    }

    private var lastContent = -1

    private fun updateVisibility() {
        val interval = modeGroup.checkedRadioButtonId == 1001
        intervalBox.visibility = if (interval) View.VISIBLE else View.GONE
        dailyBox.visibility = if (interval) View.GONE else View.VISIBLE
        customBox.visibility = if (area.selectedItemPosition == Rule.AREA_CUSTOM) View.VISIBLE else View.GONE

        val c = content.selectedItemPosition
        if (c != lastContent) {
            when (c) {
                Rule.CONTENT_SLIDESHOW -> { contentParamLabel.text = "每張幾秒"; contentParam.setText(rule.slideSec.toString()) }
                Rule.CONTENT_FRAMES -> { contentParamLabel.text = "每秒幾格 (fps)"; contentParam.setText(rule.fps.toString()) }
            }
            lastContent = c
        }
        contentParamRow.visibility = if (c == Rule.CONTENT_SINGLE) View.GONE else View.VISIBLE
    }

    private fun updateImagesInfo() {
        val total = Store.listImages(this).size
        imagesInfo.text = if (images.isEmpty()) "使用圖片：整個圖片庫（$total 張）"
        else "使用圖片：已選 ${images.size} 張"
    }

    private fun durInput(sec: Int) = if (sec % 60 == 0 && sec >= 60) "${sec / 60}:00" else sec.toString()

    private fun parseDuration(s: String): Int? {
        val t = s.trim()
        if (t.contains(":") || t.contains("：")) {
            val p = t.split(":", "：")
            val m = p.getOrNull(0)?.trim()?.toIntOrNull() ?: return null
            val sec = p.getOrNull(1)?.trim()?.toIntOrNull() ?: return null
            return m * 60 + sec
        }
        return t.toIntOrNull()
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    /** 把表單讀成 Rule；有錯回傳 null */
    private fun collect(): Rule? {
        val r = Rule.fromJson(rule.toJson())   // 複製一份
        r.name = name.text.toString().ifBlank { "未命名規則" }
        r.mode = if (modeGroup.checkedRadioButtonId == 1001) Rule.MODE_INTERVAL else Rule.MODE_DAILY

        if (r.mode == Rule.MODE_INTERVAL) {
            r.intervalMin = interval.text.toString().toIntOrNull()?.takeIf { it >= 1 }
                ?: return null.also { toast("間隔分鐘數要 ≥ 1") }
            val s = winStart.text.toString(); val e = winEnd.text.toString()
            if (s.isBlank() && e.isBlank()) {
                r.activeStart = 0; r.activeEnd = 0
            } else {
                r.activeStart = Rule.parseHm(s) ?: return null.also { toast("時段開始格式要像 09:00") }
                r.activeEnd = Rule.parseHm(e) ?: return null.also { toast("時段結束格式要像 23:00") }
            }
        } else {
            val list = times.text.toString().split(",", "，", " ").filter { it.isNotBlank() }.map {
                Rule.parseHm(it) ?: return null.also { _ -> toast("時間格式錯誤：$it") }
            }
            if (list.isEmpty()) return null.also { toast("至少要填一個時間") }
            r.times = list.distinct().sorted().toMutableList()
            r.days = dayChecks.foldIndexed(0) { i, acc, cb -> if (cb.isChecked) acc or (1 shl i) else acc }
            if (r.days == 0) return null.also { toast("至少勾一天") }
        }

        r.durationSec = parseDuration(duration.text.toString())?.takeIf { it in 1..86400 }
            ?: return null.also { toast("遮擋時間格式錯誤") }

        r.area = area.selectedItemPosition
        r.cx = custom[0](); r.cy = custom[1](); r.cw = custom[2](); r.ch = custom[3]()

        r.images = images.toMutableList()
        r.pickMode = pick.selectedItemPosition
        r.content = content.selectedItemPosition
        val cp = contentParam.text.toString().toIntOrNull()
        when (r.content) {
            Rule.CONTENT_SLIDESHOW -> r.slideSec = (cp ?: r.slideSec).coerceIn(1, 3600)
            Rule.CONTENT_FRAMES -> r.fps = (cp ?: r.fps).coerceIn(1, 60)
        }
        r.motion = motion.selectedItemPosition
        r.motionPeriod = (motionPeriod.text.toString().toIntOrNull() ?: 3).coerceIn(1, 60)
        r.fit = fit.selectedItemPosition
        r.bgColor = Rule.COLORS[color.selectedItemPosition].second
        r.dimAlpha = dim()
        r.imageAlpha = imgAlpha()
        r.message = message.text.toString()
        r.showCountdown = countdown.isChecked

        r.dismiss = dismiss.selectedItemPosition
        r.longPressSec = (longPress.text.toString().toIntOrNull() ?: 3).coerceIn(1, 30)
        r.passThrough = pass.isChecked
        return r
    }

    private fun save() {
        val r = collect() ?: return
        if (r.dismiss == Rule.DISMISS_NONE && r.area == Rule.AREA_FULL && !r.passThrough && r.durationSec > 600) {
            AlertDialog.Builder(this)
                .setTitle("確定嗎？")
                .setMessage("全螢幕、不能提前關閉、而且超過 10 分鐘。期間手機幾乎不能用（通知列仍可下拉）。")
                .setPositiveButton("我確定") { _, _ -> commit(r) }
                .setNegativeButton("再想想", null)
                .show()
        } else commit(r)
    }

    private fun commit(r: Rule) {
        Store.upsert(this, r)
        Scheduler.schedule(this, r)
        toast("已儲存")
        finish()
    }

    private fun preview(r: Rule) {
        if (!Settings.canDrawOverlays(this)) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            return
        }
        OverlayService.start(this, r, preview = true)
    }
}
