package com.amiri.keyboard

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.Switch
import android.widget.TextView

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("keyboard_settings", Context.MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(30), dp(22), dp(24))
            setBackgroundColor(0xFF20201D.toInt())
        }
        val title = TextView(this).apply {
            text = "Amiri Keyboard"
            textSize = 28f
            setTextColor(0xFFF5F0E6.toInt())
        }
        val desc = TextView(this).apply {
            text = "لوحة مفاتيح عربية وإنجليزية — خصّص مظهر الكتابة كما تحب"
            textSize = 16f
            setTextColor(0xFFD4D0C5.toInt())
            setPadding(0, dp(10), 0, dp(18))
        }
        pad.addView(title)
        pad.addView(desc)
        addSection(pad, "الخط")
        addSpinner(pad, listOf(
            "Amiri", "Noto Naskh Arabic", "Noto Sans Arabic",
            "Cairo", "Tajawal", "IBM Plex Sans Arabic", "Alexandria",
            "Readex Pro", "Almarai", "Rubik", "Changa", "El Messiri", "Mada", "Scheherazade New", "Aref Ruqaa", "Playfair Display", "Lora Italic", "Lato"
        ), "font")
        addSection(pad, "المظهر")
        addSpinner(pad, listOf("Vintage", "Olive", "Midnight", "Ocean", "Rose"), "theme")
        addPreferenceSwitch(pad, "إظهار زر ورموز الإيموجي", "hide_emoji", false, invert = true)
        val emojiHistoryNote = TextView(this).apply {
            text = "يُحفظ سجل آخر 20 رمزاً مستخدماً على هذا الجهاز فقط، ولا يُسجّل في الحقول الحساسة."
            textSize = 13f
            setTextColor(0xFFD4D0C5.toInt())
            setPadding(0, dp(4), 0, dp(6))
        }
        pad.addView(emojiHistoryNote)
        val clearEmojiHistory = Button(this).apply {
            text = "مسح الرموز المستخدمة مؤخراً"
            contentDescription = "حذف سجل الرموز التعبيرية المستخدمة مؤخراً من هذا الجهاز"
            isFocusable = true
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
            setOnClickListener {
                AlertDialog.Builder(this@MainActivity)
                    .setTitle("مسح سجل الإيموجي؟")
                    .setMessage("سيتم حذف الرموز التعبيرية المستخدمة مؤخراً من هذا الجهاز. لا يمكن التراجع عن ذلك.")
                    .setNegativeButton("إلغاء", null)
                    .setPositiveButton("مسح") { _, _ ->
                        prefs.edit().remove("recent_emojis_v1").apply()
                    }
                    .show()
            }
        }
        pad.addView(clearEmojiHistory)
        addSection(pad, "ارتفاع المفاتيح")
        val heightLabel = TextView(this).apply {
            setTextColor(0xFFF5F0E6.toInt())
            textSize = 14f
        }
        val seek = SeekBar(this).apply {
            contentDescription = "ارتفاع المفاتيح"
            max = 24
            progress = (prefs.getInt("key_height", 51) - 40).coerceIn(0, 24)
            contentDescription = "ارتفاع المفاتيح: ${progress + 40} نقطة"
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    val value = progress + 40
                    heightLabel.text = "$value dp"
                    seekBar?.contentDescription = "ارتفاع المفاتيح: $value نقطة"
                    prefs.edit().putInt("key_height", value).apply()
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }
        heightLabel.text = "${prefs.getInt("key_height", 51)} dp"
        pad.addView(heightLabel)
        pad.addView(seek)
        val vibrationSwitch = Switch(this).apply {
            text = "اهتزاز خفيف عند الضغط"
            contentDescription = "تفعيل أو إيقاف الاهتزاز عند الضغط على المفاتيح"
            textSize = 16f
            setTextColor(0xFFF5F0E6.toInt())
            isChecked = prefs.getBoolean("vibration", true)
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean("vibration", checked).apply()
            }
        }
        pad.addView(vibrationSwitch)
        addSection(pad, "الاقتراحات والتصحيح")
        addPreferenceSwitch(pad, "إظهار اقتراحات الكلمات", "suggestions_enabled", true)
        addPreferenceSwitch(pad, "التصحيح الإملائي التلقائي", "autocorrect_enabled", true)
        addPreferenceSwitch(pad, "التعلّم المحلي للكلمات", "learning_enabled", true)
        val learningNote = TextView(this).apply {
            text = "تُخزّن الكلمات وانتقالات الكلمات على هذا الجهاز فقط، ويمكنك مسحها في أي وقت."
            textSize = 13f
            setTextColor(0xFFD4D0C5.toInt())
            setPadding(0, dp(4), 0, dp(6))
        }
        pad.addView(learningNote)
        val clearLearning = Button(this).apply {
            text = "مسح الكلمات المتعلّمة"
            contentDescription = "مسح قاموس الكلمات وانتقالات الكلمات المتعلّمة محلياً"
            isFocusable = true
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
            setOnClickListener {
                AlertDialog.Builder(this@MainActivity)
                    .setTitle("مسح التعلّم المحلي؟")
                    .setMessage("سيتم حذف الكلمات التي تعلّمتها اللوحة وانتقالات الكلمات المحفوظة على هذا الجهاز. لا يمكن التراجع عن ذلك.")
                    .setNegativeButton("إلغاء", null)
                    .setPositiveButton("مسح") { _, _ ->
                        val editor = prefs.edit()
                        prefs.all.keys.filter {
                            it == "learned_arabic_words" || it == "learned_english_words" ||
                                it.startsWith("next_ar_") || it.startsWith("next_en_") ||
                                it.startsWith("next3_ar_") || it.startsWith("next3_en_")
                        }.forEach { editor.remove(it) }
                        editor.apply()
                    }
                    .show()
            }
        }
        pad.addView(clearLearning)
        addSection(pad, "تنسيق النص اللاتيني")
        val unicodeStyleSwitch = Switch(this).apply {
            text = "زخرفة Unicode للحروف اللاتينية"
            contentDescription = "تفعيل أو إيقاف زخرفة الحروف اللاتينية بنمط Unicode"
            textSize = 16f
            setTextColor(0xFFF5F0E6.toInt())
            isChecked = prefs.getBoolean("unicode_latin_style", false)
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean("unicode_latin_style", checked).apply()
            }
        }
        pad.addView(unicodeStyleSwitch)
        val unicodeNote = TextView(this).apply {
            text = "عند التفعيل تتحول الحروف الإنجليزية إلى نمط Unicode عريض عند إنهاء الكلمة. الحروف العربية لا تتغير، وقد لا يدعم بعض التطبيقات أو الأجهزة عرض هذا النمط."
            textSize = 13f
            setTextColor(0xFFD4D0C5.toInt())
            setPadding(0, dp(4), 0, dp(8))
        }
        pad.addView(unicodeNote)
        addSection(pad, "تفعيل لوحة المفاتيح")
        val enable = Button(this).apply {
            text = "فتح إعدادات لوحات المفاتيح"
            contentDescription = "فتح إعدادات النظام لتفعيل لوحة مفاتيح Amiri"
            isFocusable = true
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
            setOnClickListener { startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) }
        }
        val choose = Button(this).apply {
            text = "اختيار Amiri Keyboard الآن"
            contentDescription = "فتح قائمة اختيار لوحة المفاتيح وتحديد Amiri Keyboard"
            isFocusable = true
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
            setOnClickListener {
                (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
            }
        }
        pad.addView(enable)
        pad.addView(choose)
        val note = TextView(this).apply {
            text = "تُحفظ التفضيلات على الجهاز وتُطبّق عند فتح لوحة المفاتيح التالية."
            textSize = 13f
            setTextColor(0xFFD4D0C5.toInt())
            setPadding(0, dp(14), 0, 0)
        }
        pad.addView(note)
        val scroll = android.widget.ScrollView(this).apply { addView(pad) }
        // Android 15 enforces edge-to-edge for apps targeting API 35. Keep settings
        // controls clear of the status and navigation bars on both gesture and 3-button navigation.
        scroll.setOnApplyWindowInsetsListener { view, insets ->
            view.setPadding(
                view.paddingLeft,
                insets.systemWindowInsetTop,
                view.paddingRight,
                insets.systemWindowInsetBottom
            )
            insets
        }
        setContentView(scroll)
    }

    private fun addSection(parent: LinearLayout, label: String) {
        parent.addView(TextView(this).apply {
            text = label
            textSize = 18f
            setTextColor(0xFFE8B577.toInt())
            setPadding(0, dp(16), 0, dp(6))
        })
    }

    private fun addPreferenceSwitch(parent: LinearLayout, label: String, key: String, defaultValue: Boolean, invert: Boolean = false) {
        val toggle = Switch(this).apply {
            text = label
            contentDescription = label
            textSize = 16f
            setTextColor(0xFFF5F0E6.toInt())
            isChecked = if (invert) !prefs.getBoolean(key, defaultValue) else prefs.getBoolean(key, defaultValue)
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean(key, if (invert) !checked else checked).apply()
            }
        }
        parent.addView(toggle)
    }

    private fun addSpinner(parent: LinearLayout, options: List<String>, key: String) {
        val spinnerLabel = if (key == "font") "خط لوحة المفاتيح" else "مظهر لوحة المفاتيح"
        val spinner = Spinner(this).apply {
            contentDescription = "اختيار $spinnerLabel"
        }
        spinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, options)
        val selected = options.indexOf(prefs.getString(key, options.first())).coerceAtLeast(0)
        spinner.setSelection(selected)
        spinner.contentDescription = "$spinnerLabel الحالي: ${options[selected]}"
        spinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parentView: android.widget.AdapterView<*>?, view: android.view.View?, position: Int, id: Long) {
                prefs.edit().putString(key, options[position]).apply()
                spinner.contentDescription = "$spinnerLabel الحالي: ${options[position]}"
            }
            override fun onNothingSelected(parentView: android.widget.AdapterView<*>?) {}
        }
        parent.addView(spinner)
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
