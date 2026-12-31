package com.amiri.keyboard

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class AmiriInputMethodService : InputMethodService() {
    private var english = false
    private var shifted = false
    private var symbols = false
    private var keyboard: LinearLayout? = null
    private var amiri: Typeface? = null

    private val ink = Color.rgb(35, 33, 29)
    private val keyText = Color.rgb(250, 247, 239)
    private val panel = Color.rgb(160, 163, 143)
    private val accent = Color.rgb(232, 181, 119)
    private val special = Color.rgb(76, 76, 68)

    override fun onCreate() {
        super.onCreate()
        amiri = try {
            Typeface.createFromAsset(assets, "fonts/Amiri-Regular.ttf")
        } catch (_: Exception) {
            Typeface.SERIF
        }
    }

    override fun onCreateInputView(): View = buildKeyboard()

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
        addTool(toolbar, "⋯") { symbols = !symbols; refreshKeyboard(root) }
        addTool(toolbar, "⚙") {
            val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
        }
        addTool(toolbar, "▣") { pasteClipboard() }
        addTool(toolbar, "←") { sendArrow(KeyEvent.KEYCODE_DPAD_LEFT) }
        addTool(toolbar, "→") { sendArrow(KeyEvent.KEYCODE_DPAD_RIGHT) }
        addTool(toolbar, "🌐") { english = !english; symbols = false; shifted = false; refreshKeyboard(root) }
        root.addView(toolbar, LinearLayout.LayoutParams(-1, dp(38)))

        val rows = when {
            symbols -> symbolRows()
            english -> englishRows()
            shifted -> arabicMarksRows()
            else -> arabicRows()
        }
        rows.forEachIndexed { index, chars ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }
            chars.forEach { label ->
                val isSpecial = label in listOf("⌫", "⇧", "ABC", "?123")
                val button = keyButton(label, isSpecial)
                button.setOnClickListener { press(label, root) }
                if (label == "⌫") {
                    button.setOnLongClickListener {
                        deleteWord()
                        true
                    }
                }
                val weight = when (label) {
                    "⇧", "⌫", "ABC", "?123" -> 1.35f
                    else -> 1f
                }
                val lp = LinearLayout.LayoutParams(0, dp(if (index == 0) 47 else 51), weight)
                lp.setMargins(dp(2), dp(3), dp(2), dp(3))
                row.addView(button, lp)
            }
            root.addView(row, LinearLayout.LayoutParams(-1, dp(if (index == 0) 53 else 57)))
        }

        val bottom = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        addBottom(bottom, if (symbols) "ABC" else "?123", 1.15f) {
            symbols = !symbols
            shifted = false
            refreshKeyboard(root)
        }
        addBottom(bottom, "🌐", 0.85f) {
            english = !english
            symbols = false
            shifted = false
            refreshKeyboard(root)
        }
        addBottom(bottom, if (english) "," else "،", 0.7f) {
            currentInputConnection?.commitText(if (english) "," else "،", 1)
        }
        addBottom(bottom, "مسافة", 3.4f) { currentInputConnection?.commitText(" ", 1) }
        addBottom(bottom, ".", 0.7f) { currentInputConnection?.commitText(".", 1) }
        addBottom(bottom, "↵", 0.9f) { press("↵", root) }
        root.addView(bottom, LinearLayout.LayoutParams(-1, dp(54)))
    }

    private fun arabicRows() = listOf(
        "ضصثقفغعهخح".map { it.toString() },
        "شسيبلاتنمك".map { it.toString() },
        listOf("⇧") + "ئءؤرلاىةوزظ".map { it.toString() } + listOf("⌫")
    )

    private fun arabicMarksRows() = listOf(
        listOf("َ", "ً", "ُ", "ٌ", "ِ", "ٍ", "ْ", "ّ", "ٰ", "ٓ"),
        listOf("آ", "أ", "إ", "ٱ", "ة", "ى", "ؤ", "ئ", "ء"),
        listOf("⇧", "ذ", "د", "ر", "ز", "و", "لا", "⌫")
    )

    private fun englishRows() = listOf(
        "qwertyuiop".map { it.toString() },
        "asdfghjkl".map { it.toString() },
        listOf("⇧") + "zxcvbnm".map { it.toString() } + listOf("⌫")
    ).map { row ->
        row.map { if (shifted && it.length == 1 && it[0].isLetter()) it.uppercase() else it }
    }

    private fun symbolRows() = listOf(
        "1234567890".map { it.toString() },
        listOf("@", "#", "$", "%", "&", "-", "+", "(", ")", "/"),
        listOf("=", "*", "\"", "'", ":", ";", "!", "?", "⌫")
    )

    private fun keyButton(label: String, isSpecial: Boolean): Button = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = if (label.length > 1) 15f else 22f
        typeface = amiri
        setTextColor(if (isSpecial) accent else keyText)
        background = rounded(if (isSpecial) special else ink, 9)
        stateListAnimator = null
        minWidth = 0
        minimumWidth = 0
        minHeight = 0
        minimumHeight = 0
        setPadding(0, 0, 0, 0)
    }

    private fun addTool(row: LinearLayout, label: String, action: () -> Unit) {
        val view = TextView(this).apply {
            text = label
            textSize = 21f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(37, 48, 43))
            setOnClickListener { action() }
        }
        row.addView(view, LinearLayout.LayoutParams(0, -1, 1f))
    }

    private fun addBottom(row: LinearLayout, label: String, weight: Float, action: () -> Unit) {
        val button = keyButton(label, label in listOf("?123", "ABC", "↵", "🌐"))
        button.textSize = if (label.length > 3) 13f else 19f
        button.setOnClickListener { action() }
        val lp = LinearLayout.LayoutParams(0, dp(48), weight)
        lp.setMargins(dp(2), 0, dp(2), 0)
        row.addView(button, lp)
    }

    private fun press(label: String, root: LinearLayout) {
        val ic = currentInputConnection ?: return
        when (label) {
            "⌫" -> ic.deleteSurroundingText(1, 0)
            "⇧" -> {
                shifted = !shifted
                refreshKeyboard(root)
            }
            "↵" -> {
                val action = currentInputEditorInfo?.imeOptions?.and(EditorInfo.IME_MASK_ACTION)
                    ?: EditorInfo.IME_ACTION_DONE
                if (!ic.performEditorAction(action)) {
                    ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
                    ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER))
                }
            }
            else -> {
                ic.commitText(label, 1)
                if (english && shifted) {
                    shifted = false
                    refreshKeyboard(root)
                }
            }
        }
    }

    private fun pasteClipboard() {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip: ClipData? = clipboard.primaryClip
        if (clip != null && clip.itemCount > 0) {
            val text = clip.getItemAt(0).coerceToText(this)
            if (!text.isNullOrEmpty()) currentInputConnection?.commitText(text, 1)
        }
    }

    private fun deleteWord() {
        val ic = currentInputConnection ?: return
        val before = ic.getTextBeforeCursor(100, 0)?.toString().orEmpty()
        val count = before.takeLastWhile { !it.isWhitespace() }.length
        ic.deleteSurroundingText(if (count > 0) count else 1, 0)
    }

    private fun sendArrow(keyCode: Int) {
        currentInputConnection?.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        currentInputConnection?.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
    }

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
