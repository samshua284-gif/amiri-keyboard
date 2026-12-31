package com.amiri.keyboard

import android.inputmethodservice.InputMethodService
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.content.res.Configuration

class AmiriInputMethodService : InputMethodService() {
    private var english = false
    private var keyboard: LinearLayout? = null
    private val ink = Color.rgb(35, 33, 29)
    private val keyText = Color.rgb(250, 247, 239)
    private val panel = Color.rgb(160, 163, 143)
    private val accent = Color.rgb(232, 181, 119)
    private var amiri: Typeface? = null

    override fun onCreate() {
        super.onCreate()
        amiri = try { Typeface.createFromAsset(assets, "fonts/Amiri-Regular.ttf") } catch (_: Exception) { Typeface.SERIF }
    }

    override fun onCreateInputView(): View {
        return buildKeyboard()
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        keyboard?.let { refreshKeyboard(it) }
    }

    private fun buildKeyboard(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(5), dp(5), dp(5), dp(7))
            setBackgroundColor(panel)
        }
        keyboard = root
        refreshKeyboard(root)
        return root
    }

    private fun refreshKeyboard(root: LinearLayout) {
        root.removeAllViews()
        val toolbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        addTool(toolbar, "⋯") { }
        addTool(toolbar, "⚙") { }
        addTool(toolbar, "▣") { }
        addTool(toolbar, "🌐") { english = !english; refreshKeyboard(root) }
        root.addView(toolbar, LinearLayout.LayoutParams(-1, dp(39)))
        val rows = if (english) listOf(
            "1234567890".map { it.toString() },
            "qwertyuiop".map { it.toString() },
            "asdfghjkl".map { it.toString() },
            listOf("⇧") + "zxcvbnm".map { it.toString() } + listOf("⌫")
        ) else listOf(
            "١٢٣٤٥٦٧٨٩٠".map { it.toString() },
            "ضصثقفلغعهخحج".map { it.toString() },
            "شسيبلاتنمكط".map { it.toString() },
            listOf("ذ","ء","ؤ","ر","ى","ة","و","ز","ظ","د","⌫")
        )
        rows.forEachIndexed { index, chars ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }
            chars.forEach { label ->
                val special = label in listOf("⌫", "⇧")
                val button = keyButton(label, special)
                button.setOnClickListener { press(label) }
                val lp = LinearLayout.LayoutParams(0, dp(if (index == 0) 48 else 52), 1f)
                lp.setMargins(dp(2), dp(3), dp(2), dp(3))
                row.addView(button, lp)
            }
            root.addView(row, LinearLayout.LayoutParams(-1, dp(if (index == 0) 54 else 58)))
        }
        val bottom = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        addBottom(bottom, "!#1", 1f) { }
        addBottom(bottom, "🌐", 0.8f) { english = !english; refreshKeyboard(root) }
        addBottom(bottom, if (english) "," else "،", 0.7f) { currentInputConnection?.commitText(if (english) "," else "،", 1) }
        addBottom(bottom, if (english) "English" else "العربية", 3.5f) { currentInputConnection?.commitText(" ", 1) }
        addBottom(bottom, ".", 0.7f) { currentInputConnection?.commitText(".", 1) }
        addBottom(bottom, "↵", 0.9f) { press("↵") }
        root.addView(bottom, LinearLayout.LayoutParams(-1, dp(55)))
    }

    private fun keyButton(label: String, special: Boolean): Button = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = if (label.length > 1) 15f else 23f
        typeface = amiri
        setTextColor(if (special) accent else keyText)
        background = rounded(if (special) 0xFFB1B3A4.toInt() else ink, 9)
        stateListAnimator = null
        minWidth = 0; minimumWidth = 0; minHeight = 0; minimumHeight = 0
        setPadding(0, 0, 0, 0)
    }

    private fun addTool(row: LinearLayout, label: String, action: () -> Unit) {
        val v = TextView(this).apply {
            text = label; textSize = 23f; gravity = Gravity.CENTER
            setTextColor(Color.rgb(37, 211, 207)); setOnClickListener { action() }
        }
        row.addView(v, LinearLayout.LayoutParams(0, -1, 1f))
    }

    private fun addBottom(row: LinearLayout, label: String, weight: Float, action: () -> Unit) {
        val b = keyButton(label, label in listOf("!#1", "↵", "🌐"))
        b.textSize = if (label.length > 3) 14f else 20f
        b.setOnClickListener { action() }
        val lp = LinearLayout.LayoutParams(0, dp(49), weight)
        lp.setMargins(dp(2), 0, dp(2), 0)
        row.addView(b, lp)
    }

    private fun press(label: String) {
        val ic = currentInputConnection ?: return
        when (label) {
            "⌫" -> ic.deleteSurroundingText(1, 0)
            "↵" -> ic.performEditorAction(currentInputEditorInfo?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: EditorInfo.IME_ACTION_DONE)
            "⇧" -> { }
            else -> ic.commitText(label, 1)
        }
    }

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(radius).toFloat()
    }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
