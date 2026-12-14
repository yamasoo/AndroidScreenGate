package com.screengate

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** 一條「什麼時候、用什麼方式遮擋畫面」的規則。 */
class Rule {
    var id: String = UUID.randomUUID().toString().take(8)
    var name = "新規則"
    var enabled = true

    // ── 時間 ──
    var mode = MODE_INTERVAL
    var intervalMin = 25          // 間隔模式：每隔幾分鐘
    var activeStart = 0           // 間隔模式的生效時段（一天中的第幾分鐘）；start == end 表示全天
    var activeEnd = 0
    var times = mutableListOf(23 * 60 + 30)   // 每日模式：幾點幾分（分鐘數）
    var days = 0b1111111          // bit0 = 週一 … bit6 = 週日
    var durationSec = 60          // 遮擋多久

    // ── 範圍 ──
    var area = AREA_FULL
    var cx = 10; var cy = 30; var cw = 80; var ch = 40   // 自訂範圍（百分比）

    // ── 外觀 ──
    var bgColor = 0xFF101018.toInt()
    var dimAlpha = 85             // 背景不透明度 0–100
    var imageAlpha = 100          // 圖片不透明度 10–100
    var fit = FIT_CONTAIN
    var images = mutableListOf<String>()   // 空的 = 圖片庫全部
    var pickMode = PICK_RANDOM
    var content = CONTENT_SINGLE
    var slideSec = 5              // 輪播：每張幾秒
    var fps = 8                   // 逐格動畫：每秒幾格
    var motion = MOTION_BREATHE
    var motionPeriod = 3          // 動態效果週期（秒）
    var message = "休息一下吧"
    var showCountdown = true

    // ── 互動 ──
    var dismiss = DISMISS_LONG
    var longPressSec = 3
    var passThrough = false       // 觸控穿透：只擋視線不擋操作

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id); put("name", name); put("enabled", enabled)
        put("mode", mode); put("intervalMin", intervalMin)
        put("activeStart", activeStart); put("activeEnd", activeEnd)
        put("times", JSONArray(times)); put("days", days); put("durationSec", durationSec)
        put("area", area); put("cx", cx); put("cy", cy); put("cw", cw); put("ch", ch)
        put("bgColor", bgColor); put("dimAlpha", dimAlpha); put("imageAlpha", imageAlpha)
        put("fit", fit); put("images", JSONArray(images)); put("pickMode", pickMode)
        put("content", content); put("slideSec", slideSec); put("fps", fps)
        put("motion", motion); put("motionPeriod", motionPeriod)
        put("message", message); put("showCountdown", showCountdown)
        put("dismiss", dismiss); put("longPressSec", longPressSec); put("passThrough", passThrough)
    }

    fun describe(): String {
        val time = if (mode == MODE_INTERVAL) {
            val win = if (activeStart == activeEnd) "全天" else "${hm(activeStart)}–${hm(activeEnd)}"
            "累計亮屏 $intervalMin 分鐘（$win）"
        } else {
            "每日 " + times.sorted().joinToString(", ") { hm(it) } + "（${daysText()}）"
        }
        return "$time，遮 ${durText(durationSec)}，${AREA_NAMES[area]}"
    }

    fun daysText(): String {
        if (days == 0b1111111) return "每天"
        if (days == 0b0011111) return "平日"
        if (days == 0b1100000) return "週末"
        return (0..6).filter { (days and (1 shl it)) != 0 }.joinToString("") { DAY_NAMES[it] }
    }

    companion object {
        const val MODE_INTERVAL = 0
        const val MODE_DAILY = 1

        const val AREA_FULL = 0
        const val AREA_TOP = 1
        const val AREA_BOTTOM = 2
        const val AREA_LEFT = 3
        const val AREA_RIGHT = 4
        const val AREA_CENTER = 5
        const val AREA_CORNER = 6
        const val AREA_CUSTOM = 7
        val AREA_NAMES = listOf("全螢幕", "上半部", "下半部", "左半部", "右半部", "中間橫條", "右下角", "自訂範圍")

        const val FIT_CONTAIN = 0
        const val FIT_COVER = 1

        const val PICK_RANDOM = 0
        const val PICK_SEQUENCE = 1

        const val CONTENT_SINGLE = 0
        const val CONTENT_SLIDESHOW = 1
        const val CONTENT_FRAMES = 2
        val CONTENT_NAMES = listOf("單張圖片（GIF / 動態 WebP 也會動）", "多張輪播（淡入淡出）", "逐格動畫（照檔名順序播放）")

        const val MOTION_NONE = 0
        const val MOTION_BREATHE = 1
        const val MOTION_FLOAT = 2
        const val MOTION_SWAY = 3
        const val MOTION_BOUNCE = 4
        const val MOTION_SPIN = 5
        const val MOTION_KENBURNS = 6
        val MOTION_NAMES = listOf("不動", "呼吸縮放", "上下漂浮", "左右搖擺", "彈跳", "旋轉", "緩慢推近（Ken Burns）")

        const val DISMISS_LONG = 0
        const val DISMISS_DOUBLE = 1
        const val DISMISS_TAP = 2
        const val DISMISS_NONE = 3
        val DISMISS_NAMES = listOf("長按數秒關閉", "點兩下關閉", "點一下關閉", "不能提前關閉（硬派）")

        val DAY_NAMES = listOf("一", "二", "三", "四", "五", "六", "日")

        val COLORS = listOf(
            "深夜黑" to 0xFF101018.toInt(),
            "純白" to 0xFFFFFFFF.toInt(),
            "米色" to 0xFFF5EBDC.toInt(),
            "深藍" to 0xFF14213D.toInt(),
            "森林綠" to 0xFF1B3A2B.toInt(),
            "櫻花粉" to 0xFFFFD6E0.toInt(),
        )

        fun hm(min: Int) = "%02d:%02d".format(min / 60, min % 60)

        fun durText(sec: Int) = if (sec >= 60 && sec % 60 == 0) "${sec / 60} 分鐘"
        else if (sec >= 60) "${sec / 60} 分 ${sec % 60} 秒" else "$sec 秒"

        /** "23:30" → 1410；失敗回傳 null */
        fun parseHm(s: String): Int? {
            val p = s.trim().split(":", "：")
            if (p.size != 2) return null
            val h = p[0].trim().toIntOrNull() ?: return null
            val m = p[1].trim().toIntOrNull() ?: return null
            if (h !in 0..23 || m !in 0..59) return null
            return h * 60 + m
        }

        fun fromJson(o: JSONObject): Rule = Rule().apply {
            id = o.optString("id", id); name = o.optString("name", name); enabled = o.optBoolean("enabled", enabled)
            mode = o.optInt("mode", mode); intervalMin = o.optInt("intervalMin", intervalMin)
            activeStart = o.optInt("activeStart", activeStart); activeEnd = o.optInt("activeEnd", activeEnd)
            o.optJSONArray("times")?.let { a -> times = MutableList(a.length()) { a.getInt(it) } }
            days = o.optInt("days", days); durationSec = o.optInt("durationSec", durationSec)
            area = o.optInt("area", area); cx = o.optInt("cx", cx); cy = o.optInt("cy", cy)
            cw = o.optInt("cw", cw); ch = o.optInt("ch", ch)
            bgColor = o.optInt("bgColor", bgColor); dimAlpha = o.optInt("dimAlpha", dimAlpha)
            imageAlpha = o.optInt("imageAlpha", imageAlpha); fit = o.optInt("fit", fit)
            o.optJSONArray("images")?.let { a -> images = MutableList(a.length()) { a.getString(it) } }
            pickMode = o.optInt("pickMode", pickMode); content = o.optInt("content", content)
            slideSec = o.optInt("slideSec", slideSec); fps = o.optInt("fps", fps)
            motion = o.optInt("motion", motion); motionPeriod = o.optInt("motionPeriod", motionPeriod)
            message = o.optString("message", message); showCountdown = o.optBoolean("showCountdown", showCountdown)
            dismiss = o.optInt("dismiss", dismiss); longPressSec = o.optInt("longPressSec", longPressSec)
            passThrough = o.optBoolean("passThrough", passThrough)
        }
    }
}

/** 規則與圖片庫的存取（SharedPreferences + 內部儲存空間）。 */
object Store {
    private fun prefs(c: Context) = c.getSharedPreferences("screengate", Context.MODE_PRIVATE)

    fun isGlobalEnabled(c: Context) = prefs(c).getBoolean("global", true)
    fun setGlobalEnabled(c: Context, v: Boolean) = prefs(c).edit().putBoolean("global", v).apply()

    /** 螢幕關閉超過幾分鐘就把使用時間歸零 */
    fun idleResetMin(c: Context) = prefs(c).getInt("idle_reset_min", 10)
    fun setIdleResetMin(c: Context, v: Int) = prefs(c).edit().putInt("idle_reset_min", v.coerceIn(1, 120)).apply()

    fun loadRules(c: Context): MutableList<Rule> {
        val s = prefs(c).getString("rules", null) ?: return defaultRules(c).also { saveRules(c, it) }
        return try {
            val a = JSONArray(s)
            MutableList(a.length()) { Rule.fromJson(a.getJSONObject(it)) }
        } catch (e: Exception) {
            mutableListOf()
        }
    }

    fun saveRules(c: Context, rules: List<Rule>) {
        prefs(c).edit().putString("rules", JSONArray(rules.map { it.toJson() }).toString()).apply()
    }

    fun getRule(c: Context, id: String) = loadRules(c).firstOrNull { it.id == id }

    fun upsert(c: Context, rule: Rule) {
        val rules = loadRules(c)
        val i = rules.indexOfFirst { it.id == rule.id }
        if (i >= 0) rules[i] = rule else rules.add(rule)
        saveRules(c, rules)
    }

    fun delete(c: Context, id: String) = saveRules(c, loadRules(c).filter { it.id != id })

    /** 依序挑圖用的計數器 */
    fun nextSeq(c: Context, ruleId: String): Int {
        val p = prefs(c)
        val n = p.getInt("seq_$ruleId", 0)
        p.edit().putInt("seq_$ruleId", n + 1).apply()
        return n
    }

    // ── 圖片庫 ──
    fun imagesDir(c: Context) = File(c.filesDir, "images").apply { mkdirs() }

    fun listImages(c: Context): List<String> =
        imagesDir(c).listFiles()?.filter { it.isFile }?.map { it.name }?.sorted() ?: emptyList()

    fun imageFile(c: Context, name: String) = File(imagesDir(c), name)

    /**
     * 把還沒複製過的內建範例圖放進圖片庫。
     * 每張只會自動複製一次，所以使用者刪掉的不會再跑回來；App 更新新增的範例圖會自動補上。
     */
    fun ensureSamples(c: Context) {
        val p = prefs(c)
        val done = p.getStringSet("samples_copied", null)?.toMutableSet() ?: mutableSetOf<String>().also { set ->
            // 1.0 版只有一個 samples_done 旗標：當時內建的範例視為已複製
            if (p.getBoolean("samples_done", false)) {
                set.addAll(c.assets.list("samples")?.filter {
                    it.startsWith("breath_") || it in listOf("pic_moon.png", "pic_tea.png", "pic_cloud.png", "pic_plant.png")
                } ?: emptyList())
            }
        }
        val todo = c.assets.list("samples")?.filter { it !in done } ?: emptyList()
        if (todo.isEmpty() && p.contains("samples_copied")) return
        copySamples(c, todo)
        done.addAll(todo)
        p.edit().putStringSet("samples_copied", done).apply()
    }

    /** 圖片庫的「還原範例圖」：把缺少的內建範例全部補回來 */
    fun restoreSamples(c: Context): Int {
        val existing = listImages(c).toSet()
        val todo = c.assets.list("samples")?.filter { it !in existing } ?: emptyList()
        copySamples(c, todo)
        return todo.size
    }

    private fun copySamples(c: Context, names: List<String>) {
        val dir = imagesDir(c)
        names.forEach { name ->
            c.assets.open("samples/$name").use { input ->
                File(dir, name).outputStream().use { input.copyTo(it) }
            }
        }
    }

    private fun defaultRules(c: Context): MutableList<Rule> {
        val samples = c.assets.list("samples")?.sorted() ?: emptyList()
        val focus = Rule().apply {
            name = "專注 25 分鐘，休息 5 分鐘"
            enabled = false
            mode = Rule.MODE_INTERVAL
            intervalMin = 25
            durationSec = 300
            images = samples.filter { it.startsWith("pic_") }.toMutableList()
            motion = Rule.MOTION_BREATHE
            message = "起來走走、喝口水"
        }
        val night = Rule().apply {
            name = "睡前提醒（下半部呼吸動畫）"
            enabled = false
            mode = Rule.MODE_DAILY
            times = mutableListOf(23 * 60 + 30)
            durationSec = 120
            area = Rule.AREA_BOTTOM
            bgColor = 0xFF14213D.toInt()
            dimAlpha = 92
            content = Rule.CONTENT_FRAMES
            fps = 10
            motion = Rule.MOTION_NONE
            images = samples.filter { it.startsWith("breath_") }.toMutableList()
            message = "跟著圓圈慢慢呼吸"
            dismiss = Rule.DISMISS_DOUBLE
        }
        return mutableListOf(focus, night)
    }
}
