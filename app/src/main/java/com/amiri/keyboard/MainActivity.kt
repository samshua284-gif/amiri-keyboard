package com.amiri.keyboard

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import android.content.Context
import android.widget.*

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 36, 24, 24)
            setBackgroundColor(0xFF20201D.toInt())
        }
        val title = TextView(this).apply {
            text = "Amiri Keyboard"
            textSize = 28f
            setTextColor(0xFFF5F0E6.toInt())
        }
        val desc = TextView(this).apply {
            text = "لوحة مفاتيح عربية وإنجليزية بخطوط أنيقة"
            textSize = 17f
            setTextColor(0xFFD4D0C5.toInt())
            setPadding(0, 12, 0, 28)
        }
        val enable = Button(this).apply {
            text = "تفعيل لوحة المفاتيح"
            setOnClickListener { startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) }
        }
        val choose = Button(this).apply {
            text = "اختيار Amiri Keyboard"
            setOnClickListener {
                (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
            }
        }
        val hint = TextView(this).apply {
            text = "بعد التفعيل، اختر Amiri Keyboard من قائمة لوحات المفاتيح. يمكنك التبديل بين العربية والإنجليزية من زر 🌐."
            textSize = 15f
            setTextColor(0xFFD4D0C5.toInt())
            setPadding(0, 24, 0, 0)
        }
        pad.addView(title); pad.addView(desc); pad.addView(enable); pad.addView(choose); pad.addView(hint)
        setContentView(pad)
    }
}
