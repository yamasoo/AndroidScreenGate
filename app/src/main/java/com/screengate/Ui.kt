package com.screengate

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView

/** 不用 XML，直接用程式碼組版面的小工具。 */

fun Context.dp(v: Int) = (v * resources.displayMetrics.density).toInt()

fun Context.vbox(padding: Int = 0) = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    setPadding(dp(padding), dp(padding), dp(padding), dp(padding))
}

fun Context.hbox() = LinearLayout(this).apply {
    orientation = LinearLayout.HORIZONTAL
    gravity = android.view.Gravity.CENTER_VERTICAL
}

fun Context.text(s: String, size: Float = 15f, bold: Boolean = false, dim: Boolean = false) = TextView(this).apply {
    text = s
    textSize = size
    if (bold) setTypeface(typeface, Typeface.BOLD)
    if (dim) alpha = 0.65f
}

fun Context.section(s: String) = text(s, 13f, bold = true).apply {
    setTextColor(Color.parseColor("#5B6CFF"))
    setPadding(0, dp(18), 0, dp(6))
}

fun Context.button(s: String, onClick: () -> Unit) = Button(this).apply {
    text = s
    isAllCaps = false
    setOnClickListener { onClick() }
}

fun Context.card() = vbox(12).apply {
    background = GradientDrawable().apply {
        cornerRadius = dp(12).toFloat()
        setStroke(dp(1), Color.parseColor("#335B6CFF"))
        setColor(Color.parseColor("#0F5B6CFF"))
    }
}

fun Context.input(value: String, hint: String = "", number: Boolean = false) = EditText(this).apply {
    setText(value)
    this.hint = hint
    inputType = if (number) InputType.TYPE_CLASS_NUMBER else InputType.TYPE_CLASS_TEXT
    isSingleLine = true
}

fun Context.spinner(items: List<String>, selected: Int, onSelect: (Int) -> Unit = {}) = Spinner(this).apply {
    adapter = ArrayAdapter(this@spinner, android.R.layout.simple_spinner_dropdown_item, items)
    setSelection(selected.coerceIn(0, items.size - 1))
    onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
        override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) = onSelect(pos)
        override fun onNothingSelected(p: AdapterView<*>?) {}
    }
}

/** 標籤 + 滑桿 + 目前數值 */
fun Context.slider(label: String, value: Int, min: Int, max: Int, suffix: String = "%"): Pair<View, () -> Int> {
    val box = vbox()
    val t = text("$label：$value$suffix", 14f)
    val sb = SeekBar(this).apply {
        this.min = min
        this.max = max
        progress = value
        setOnTouchListener { v, _ -> v.parent.requestDisallowInterceptTouchEvent(true); false }
        setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) { t.text = "$label：$p$suffix" }
            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })
    }
    box.addView(t)
    box.addView(sb)
    return box to { sb.progress }
}

fun LinearLayout.add(v: View, w: Int = ViewGroup.LayoutParams.MATCH_PARENT, h: Int = ViewGroup.LayoutParams.WRAP_CONTENT, weight: Float = 0f, top: Int = 0): View {
    addView(v, LinearLayout.LayoutParams(w, h, weight).apply { topMargin = top })
    return v
}

/** 一列：左邊標籤、右邊元件 */
fun Context.row(label: String, v: View): LinearLayout = hbox().apply {
    add(text(label, 14f), 0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.38f)
    add(v, 0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.62f)
}
