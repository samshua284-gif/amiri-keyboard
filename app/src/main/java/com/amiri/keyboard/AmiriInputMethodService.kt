package com.amiri.keyboard

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.text.InputType
import android.util.Base64
import android.widget.Button
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.ScrollView
import android.widget.TextView

class AmiriInputMethodService : InputMethodService(), ClipboardManager.OnPrimaryClipChangedListener {
    private var english = false
    private var shifted = false
    private var symbols = false
    private var emojiMode = false
    private var emojiCategory = 0
    private var keyboard: LinearLayout? = null
    private var keyTypeface: Typeface = Typeface.SERIF
    private var ink = Color.rgb(35, 33, 29)
    private var keyText = Color.rgb(250, 247, 239)
    private var panel = Color.rgb(160, 163, 143)
    private var accent = Color.rgb(232, 181, 119)
    private var special = Color.rgb(76, 76, 68)
    private var keyHeight = 51
    private var vibration = true
    private var unicodeLatinStyle = false
    private var sensitiveInput = false
    private var clipboardPopup: PopupWindow? = null
    private var alternatesPopup: PopupWindow? = null

    private fun dismissClipboardPopup() {
        clipboardPopup?.dismiss()
        clipboardPopup = null
    }

    private fun dismissAlternatesPopup() {
        alternatesPopup?.dismiss()
        alternatesPopup = null
    }

    private fun suggestionsEnabled() = getSharedPreferences("keyboard_settings", Context.MODE_PRIVATE)
        .getBoolean("suggestions_enabled", true)

    private fun autoCorrectionEnabled() = getSharedPreferences("keyboard_settings", Context.MODE_PRIVATE)
        .getBoolean("autocorrect_enabled", true)

    private fun learningEnabled() = getSharedPreferences("keyboard_settings", Context.MODE_PRIVATE)
        .getBoolean("learning_enabled", true)

    private fun learnedWords(): Set<String> {
        // Apply the same privacy/feature gate at the data-read boundary, not only
        // in the UI caller, so stale or future call paths cannot expose learned text.
        if (!LearningPolicy.canUseLearnedData(learningEnabled(), suggestionsEnabled(), sensitiveInput)) {
            return emptySet()
        }
        val key = if (english) "learned_english_words" else "learned_arabic_words"
        return getSharedPreferences("keyboard_settings", Context.MODE_PRIVATE)
            .getStringSet(key, emptySet())?.toSet() ?: emptySet()
    }

    private fun previousContextWord(context: String): String =
        context.trimEnd().takeLastWhile { !it.isWhitespace() }
            .trim('.', ',', '،', '!', '?', '؟', ';', ':', '"', '\'', '(', ')', '[', ']')

    private fun learnedNextWords(previousWord: String): List<String> {
        if (!LearningPolicy.canUseLearnedData(learningEnabled(), suggestionsEnabled(), sensitiveInput) || previousWord.isBlank()) return emptyList()
        val normalizedPrevious = LocalSuggestionEngine.normalizeForLearning(previousWord, english)
        if (normalizedPrevious.isBlank()) return emptyList()
        val prefix = "next_${if (english) "en" else "ar"}_"
        return getSharedPreferences("keyboard_settings", Context.MODE_PRIVATE)
            .all.entries.asSequence()
            .filter { entry ->
                if (!entry.key.startsWith(prefix) || (entry.value as? Int ?: 0) <= 0) return@filter false
                val pair = entry.key.removePrefix(prefix)
                val separator = pair.lastIndexOf('_')
                separator > 0 && LocalSuggestionEngine.normalizeForLearning(pair.substring(0, separator), english) == normalizedPrevious
            }
            .sortedByDescending { it.value as Int }
            .map { entry -> entry.key.removePrefix(prefix).substringAfterLast('_') }
            .distinctBy { LocalSuggestionEngine.normalizeForLearning(it, english) }
            .take(3)
            .toList()
    }

    private fun learnedContextNextWords(context: String): List<String> {
        if (!LearningPolicy.canUseLearnedData(learningEnabled(), suggestionsEnabled(), sensitiveInput)) return emptyList()
        val tokens = context.trimEnd().split(Regex("\\s+"))
            .map { it.trim { ch -> ch in ".,،!?؟;:\"'()[]" } }
            .filter { it.isNotBlank() }
            .takeLast(2)
            .map { LocalSuggestionEngine.normalizeForLearning(it, english) }
        if (tokens.size != 2 || tokens.any { it.isBlank() }) return emptyList()
        val prefix = "next3_${if (english) "en" else "ar"}_"
        val contextKey = tokens.joinToString("__")
        return getSharedPreferences("keyboard_settings", Context.MODE_PRIVATE).all.entries.asSequence()
            .filter { it.key.startsWith(prefix) && (it.value as? Int ?: 0) > 0 }
            .filter { it.key.removePrefix(prefix).substringBeforeLast("__", "") == contextKey }
            .sortedByDescending { it.value as Int }
            .map { it.key.removePrefix(prefix).substringAfterLast("__") }
            .distinctBy { LocalSuggestionEngine.normalizeForLearning(it, english) }
            .take(3)
            .toList()
    }

    private fun rememberTransition(word: String) {
        if (sensitiveInput || !learningEnabled() || word.isBlank()) return
        val before = currentInputConnection?.getTextBeforeCursor(120, 0)?.toString().orEmpty()
        val completed = before.dropLast(word.length).trimEnd()
        val tokens = completed.split(Regex("\\s+"))
            .map { it.trim { ch -> ch in ".,،!?؟;:\"'()[]" } }
            .filter { it.isNotBlank() }
        val previous = tokens.lastOrNull().orEmpty()
        if (previous.isBlank() || previous.length > 32 || word.length > 32) return
        val prefs = getSharedPreferences("keyboard_settings", Context.MODE_PRIVATE)
        val previousKey = LocalSuggestionEngine.normalizeForLearning(previous, english)
        val wordKey = LocalSuggestionEngine.normalizeForLearning(word, english)
        if (previousKey.isBlank() || wordKey.isBlank()) return
        val language = if (english) "en" else "ar"
        val pairPrefix = "next_${language}_"
        val pairKey = "${pairPrefix}${previousKey}_${wordKey}"
        val editor = prefs.edit()
            .putInt(pairKey, (prefs.getInt(pairKey, 0) + 1).coerceAtMost(1000))
        // Learn a two-word context as well as the legacy one-word transition.
        val prior = tokens.dropLast(1).lastOrNull().orEmpty()
        if (prior.isNotBlank() && prior.length <= 32) {
            val priorKey = LocalSuggestionEngine.normalizeForLearning(prior, english)
            if (priorKey.isNotBlank()) {
                val contextPrefix = "next3_${language}_"
                val contextKey = "${contextPrefix}${priorKey}__${previousKey}__${wordKey}"
                editor.putInt(contextKey, (prefs.getInt(contextKey, 0) + 1).coerceAtMost(1000))
            }
        }
        // Bound both learned transition stores together to 800 entries.
        val learned = prefs.all.entries.filter {
            it.key.startsWith("next_${language}_") || it.key.startsWith("next3_${language}_")
        }
        val newKeys = listOf(pairKey) + if (prior.isNotBlank()) {
            listOf("next3_${language}_${LocalSuggestionEngine.normalizeForLearning(prior, english)}__${previousKey}__${wordKey}")
        } else emptyList()
        val overflow = learned.size + newKeys.count { it !in prefs.all } - 800
        if (overflow > 0) {
            learned.asSequence().filter { it.key !in newKeys }
                .sortedBy { it.value as? Int ?: 0 }
                .take(overflow).forEach { editor.remove(it.key) }
        }
        editor.apply()
    }

    private fun rememberWord(word: String) {
        if (sensitiveInput || !learningEnabled() || word.length !in 2..32) return
        if (word.any { it.isDigit() || it.isWhitespace() }) return
        val key = if (english) "learned_english_words" else "learned_arabic_words"
        val prefs = getSharedPreferences("keyboard_settings", Context.MODE_PRIVATE)
        val words = prefs.getStringSet(key, emptySet())?.toMutableSet() ?: mutableSetOf()
        words.add(word)
        if (words.size > 500) words.remove(words.first())
        prefs.edit().putStringSet(key, words).apply()
    }

    override fun onCreate() {
        super.onCreate()
        loadPreferences()
    }

    /**
     * Apply the new editor's privacy policy as soon as its input session starts.
     * onStartInputView can happen later (or be skipped during some view transitions),
     * so waiting for it could leave clipboard capture active for the previous editor.
     */
    private fun updateInputPrivacy(info: EditorInfo?) {
        sensitiveInput = InputFieldPolicy.isSensitive(info?.inputType ?: 0, info?.imeOptions ?: 0)
        dismissClipboardPopup()
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.removePrimaryClipChangedListener(this)
        if (!sensitiveInput) clipboard.addPrimaryClipChangedListener(this)
    }

    override fun onStartInput(attribute: EditorInfo?, restarting: Boolean) {
        // Set the guard before calling framework code so any queued callback is harmless.
        sensitiveInput = InputFieldPolicy.isSensitive(
            attribute?.inputType ?: 0,
            attribute?.imeOptions ?: 0
        )
        dismissClipboardPopup()
        dismissAlternatesPopup()
        super.onStartInput(attribute, restarting)
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.removePrimaryClipChangedListener(this)
        if (!sensitiveInput) clipboard.addPrimaryClipChangedListener(this)
    }

    override fun onFinishInput() {
        sensitiveInput = true
        dismissClipboardPopup()
        dismissAlternatesPopup()
        (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).removePrimaryClipChangedListener(this)
        super.onFinishInput()
    }

    override fun onDestroy() {
        // Close the capture window before unregistering so a queued clipboard callback cannot
        // persist text after the keyboard has left the active input view.
        sensitiveInput = true
        dismissClipboardPopup()
        dismissAlternatesPopup()
        (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).removePrimaryClipChangedListener(this)
        super.onDestroy()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        // A listener callback may already be queued when the input view is dismissed.
        sensitiveInput = true
        dismissClipboardPopup()
        dismissAlternatesPopup()
        (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).removePrimaryClipChangedListener(this)
        super.onFinishInputView(finishingInput)
    }

    override fun onPrimaryClipChanged() {
        if (sensitiveInput) return
        val manager = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = manager.primaryClip ?: return
        if (clip.itemCount == 0) return
        // Preserve the clipboard payload exactly, including intentional trailing spaces/newlines.
        val value = clip.getItemAt(0).coerceToText(this)?.toString().orEmpty()
        if (value.isNotBlank() && !sensitiveInput) saveClipboardEntry(value)
    }

    private fun clipboardEntries(): List<String> {
        val raw = getSharedPreferences("keyboard_settings", Context.MODE_PRIVATE)
            .getString("clipboard_history", "").orEmpty()
        if (raw.isBlank()) return emptyList()
        if (raw.startsWith("v2\n")) {
            val decodedEntries = raw.removePrefix("v2\n").split('\n').mapNotNull { encoded ->
                try {
                    String(Base64.decode(encoded, Base64.NO_WRAP), Charsets.UTF_8)
                } catch (_: IllegalArgumentException) {
                    null
                }
            }
            return ClipboardHistoryPolicy.normalize(decodedEntries)
        }
        // Read older escaped-newline history and migrate it on the next save.
        return ClipboardHistoryPolicy.decodeLegacy(raw)
    }

    private fun persistClipboardEntries(entries: List<String>) {
        val encoded = ClipboardHistoryPolicy.normalize(entries).map {
            Base64.encodeToString(it.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        }
        getSharedPreferences("keyboard_settings", Context.MODE_PRIVATE).edit()
            .putString("clipboard_history", "v2\n" + encoded.joinToString("\n")).apply()
    }

    private fun saveClipboardEntry(value: String) {
        persistClipboardEntries(ClipboardHistoryPolicy.add(clipboardEntries(), value))
    }

    private fun recentEmojis(): List<String> {
        if (sensitiveInput) return emptyList()
        val encoded = getSharedPreferences("keyboard_settings", Context.MODE_PRIVATE)
            .getString("recent_emojis_v1", "").orEmpty()
        val decoded = encoded.split('\n').mapNotNull { value ->
            if (value.isBlank()) null else try {
                String(Base64.decode(value, Base64.NO_WRAP), Charsets.UTF_8)
            } catch (_: IllegalArgumentException) {
                null
            }
        }
        return RecentEmojiHistoryPolicy.normalize(decoded)
    }

    private fun rememberEmoji(emoji: String) {
        if (sensitiveInput || emoji.isBlank()) return
        val updated = RecentEmojiHistoryPolicy.add(recentEmojis(), emoji)
        val encoded = updated.map {
            Base64.encodeToString(it.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        }.joinToString("\n")
        getSharedPreferences("keyboard_settings", Context.MODE_PRIVATE).edit()
            .putString("recent_emojis_v1", encoded).apply()
    }

    private fun insertEmoji(emoji: String) {
        val connection = currentInputConnection ?: return
        if (connection.commitText(emoji, 1) && !sensitiveInput) rememberEmoji(emoji)
        keyboard?.let { refreshKeyboard(it) }
    }

    override fun onCreateInputView(): View = buildKeyboard()

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        dismissClipboardPopup()
        dismissAlternatesPopup()
        loadPreferences()
        if (getSharedPreferences("keyboard_settings", Context.MODE_PRIVATE).getBoolean("hide_emoji", false)) {
            emojiMode = false
        }
        updateInputPrivacy(info)
        updateAutoCapitalization()
        keyboard?.let { refreshKeyboard(it) }
    }

    private fun updateAutoCapitalization() {
        if (!english || symbols || sensitiveInput) return
        val caps = currentInputConnection?.getCursorCapsMode(InputType.TYPE_TEXT_FLAG_CAP_SENTENCES) ?: 0
        shifted = caps != 0
    }

    private fun loadPreferences() {
        val prefs = getSharedPreferences("keyboard_settings", Context.MODE_PRIVATE)
        keyHeight = prefs.getInt("key_height", 51).coerceIn(40, 64)
        vibration = prefs.getBoolean("vibration", true)
        unicodeLatinStyle = prefs.getBoolean("unicode_latin_style", false)
        val fontFile = when (prefs.getString("font", "Amiri")) {
            "Noto Naskh Arabic" -> "fonts/NotoNaskhArabic.ttf"
            "Noto Sans Arabic" -> "fonts/NotoSansArabic.ttf"
            "Cairo" -> "fonts/Cairo.ttf"
            "Tajawal" -> "fonts/Tajawal.ttf"
            "IBM Plex Sans Arabic" -> "fonts/IBMPlexSansArabic.ttf"
            "Alexandria" -> "fonts/Alexandria.ttf"
            "Readex Pro" -> "fonts/ReadexPro.ttf"
            "Almarai" -> "fonts/Almarai.ttf"
            "Rubik" -> "fonts/Rubik.ttf"
            "Changa" -> "fonts/Changa.ttf"
            "El Messiri" -> "fonts/ElMessiri.ttf"
            "Mada" -> "fonts/Mada.ttf"
            "Scheherazade New" -> "fonts/ScheherazadeNew-Regular.ttf"
            "Aref Ruqaa" -> "fonts/ArefRuqaa-Regular.ttf"
            "Playfair Display" -> "fonts/PlayfairDisplay.ttf"
            "Lora Italic" -> "fonts/Lora-Italic.ttf"
            "Lato" -> "fonts/Lato.ttf"
            else -> "fonts/Amiri-Regular.ttf"
        }
        keyTypeface = try {
            Typeface.createFromAsset(assets, fontFile)
        } catch (_: Exception) {
            Typeface.SERIF
        }
        when (prefs.getString("theme", "Vintage")) {
            "Olive" -> {
                ink = Color.rgb(39, 54, 42); keyText = Color.rgb(247, 245, 229)
                panel = Color.rgb(151, 163, 132); accent = Color.rgb(222, 190, 112)
                special = Color.rgb(65, 82, 59)
            }
            "Vintage" -> {
                ink = Color.rgb(238, 229, 207); keyText = Color.rgb(53, 42, 31)
                panel = Color.rgb(66, 48, 34); accent = Color.rgb(190, 139, 76)
                special = Color.rgb(91, 61, 39)
            }
            "Midnight" -> {
                ink = Color.rgb(29, 34, 43); keyText = Color.rgb(244, 246, 250)
                panel = Color.rgb(49, 57, 70); accent = Color.rgb(132, 180, 231)
                special = Color.rgb(68, 79, 96)
            }
            "Ocean" -> {
                ink = Color.rgb(24, 48, 59); keyText = Color.rgb(240, 249, 250)
                panel = Color.rgb(119, 157, 164); accent = Color.rgb(177, 225, 219)
                special = Color.rgb(47, 83, 92)
            }
            "Rose" -> {
                ink = Color.rgb(61, 39, 47); keyText = Color.rgb(255, 245, 247)
                panel = Color.rgb(190, 157, 164); accent = Color.rgb(255, 208, 190)
                special = Color.rgb(105, 70, 81)
            }
            else -> {
                ink = Color.rgb(35, 33, 29); keyText = Color.rgb(250, 247, 239)
                panel = Color.rgb(160, 163, 143); accent = Color.rgb(232, 181, 119)
                special = Color.rgb(76, 76, 68)
            }
        }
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
        root.setBackgroundColor(panel)
        val toolbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        addTool(toolbar, "⋯") { symbols = !symbols; emojiMode = false; refreshKeyboard(root) }
        if (!getSharedPreferences("keyboard_settings", Context.MODE_PRIVATE).getBoolean("hide_emoji", false)) {
            addTool(toolbar, "☺") { emojiMode = !emojiMode; refreshKeyboard(root) }
        }
        addTool(toolbar, "⚙") {
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        if (!sensitiveInput) addTool(toolbar, "▣") { showClipboardManager(toolbar) }
        addTool(toolbar, "←") { sendArrow(KeyEvent.KEYCODE_DPAD_LEFT) }
        addTool(toolbar, "→") { sendArrow(KeyEvent.KEYCODE_DPAD_RIGHT) }
        addTool(toolbar, "🌐") { english = !english; symbols = false; shifted = false; updateAutoCapitalization(); refreshKeyboard(root) }
        root.addView(toolbar, LinearLayout.LayoutParams(-1, dp(38)))
        if (!emojiMode) addSuggestionRow(root)
        if (emojiMode && !getSharedPreferences("keyboard_settings", Context.MODE_PRIVATE).getBoolean("hide_emoji", false)) {
            val categories = listOf(
                "😀" to "😀 😃 😄 😁 😆 😅 😂 🤣 🥲 😊 😇 🙂 🙃 😉 😍 🥰 😘 😋 😛 😜 🤪 🤗 🤔 😴 😭 😢 😤 😡 🥳 😎 🤓 🤯 🥺 😷 🤢 🤮 👻 💀 🤖".split(" "),
                "👋" to "👋 🤚 ✋ 🖖 👌 🤌 🤏 ✌️ 🤞 🫰 🤟 🤘 🤙 👈 👉 👆 👇 ☝️ 👍 👎 ✊ 👊 👏 🙌 👐 🤲 🙏 💪 🦾 🦿 🦵 🦶 👂 👃 🧠 👀 👁️ 👅 👄 💅".split(" "),
                "🐻" to "🐶 🐱 🐭 🐹 🐰 🦊 🐻 🐼 🐨 🐯 🦁 🐮 🐷 🐸 🐵 🐔 🐧 🐦 🦆 🦅 🦉 🐺 🦄 🐝 🦋 🐌 🐞 🐢 🐍 🦎 🐙 🦑 🦀 🐠 🐟 🐬 🐳 🦈 🐘 🦒 🐕 🐈 🦜 🌵 🌲 🌴 🌱 🌿 🍀 🌹 🌻 🌈 ☀️ 🌙 ⭐ 🔥 💧".split(" "),
                "🍔" to "🍏 🍎 🍐 🍊 🍋 🍌 🍉 🍇 🍓 🫐 🍒 🍑 🥭 🍍 🥝 🍅 🍆 🥑 🥦 🥒 🌶️ 🌽 🥕 🥔 🍞 🥐 🧀 🥚 🍳 🥞 🥓 🍗 🌭 🍔 🍟 🍕 🥪 🌮 🌯 🥗 🍝 🍜 🍣 🍱 🍤 🍚 🍰 🎂 🍩 🍪 ☕ 🫖 🍵 🧃 🥤 🧋 🍺 🍷".split(" "),
                "🚗" to "🚗 🚕 🚙 🚌 🚎 🏎️ 🚓 🚑 🚒 🚐 🚚 🚛 🚜 🛵 🏍️ 🚲 🛴 🚏 🛣️ ⛽ 🚨 🚦 ⚓ ⛵ 🚢 ✈️ 🛫 🛬 🚁 🚀 🛸 🌍 🗺️ 🏖️ 🏝️ 🌋 ⛰️ 🏕️ 🏠 🏢 🏥 🏨 🏫 🏰 🕌 🕋 ⛲ 🌆 🌉".split(" "),
                "⚽" to "⚽ 🏀 🏈 ⚾ 🥎 🎾 🏐 🏉 🎱 🏓 🏸 🏒 🥍 🏏 🥅 ⛳ 🎣 🤿 🥊 🥋 🎿 ⛷️ 🏂 🏋️ 🤼 🤸 ⛹️ 🤺 🏇 🏄 🏊 🚴 🏆 🥇 🥈 🥉 🎯 🎳 🎮 🧩 🎨 🎤 🎧 🎹 🥁 🎸 🎻 🎲".split(" "),
                "💡" to "❤️ 🧡 💛 💚 💙 💜 🤎 🖤 🤍 💔 💕 💞 💖 💗 💘 💝 💯 💢 💥 💫 💦 💨 💬 💭 💤 🔔 🎵 🎶 🔍 🔒 🔑 🔨 🛠️ ⚙️ 🧪 🔬 💉 💊 📱 💻 ⌨️ 📷 📺 ⏰ 📚 ✏️ 📝 📌 📦 🎁 🎈 🎉 ✨ ⚡ ♻️ ✅ ❌ ❓ ❗".split(" ")
            )
            val categoryBar = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }
            val categoryScroll = HorizontalScrollView(this).apply {
                isHorizontalScrollBarEnabled = false
                isFillViewport = true
                addView(categoryBar)
            }
            categories.forEachIndexed { index, category ->
                val tab = TextView(this).apply {
                    text = category.first
                    textSize = 22f
                    gravity = Gravity.CENTER
                    contentDescription = "فئة الرموز التعبيرية: " + listOf(
                        "الوجوه والمشاعر", "الأشخاص والإشارات", "الحيوانات والطبيعة",
                        "الطعام والشراب", "السفر والأماكن", "الرياضة والأنشطة", "الرموز والأشياء"
                    )[index]
                    isSelected = index == emojiCategory
                    isFocusable = true
                    isClickable = true
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
                    setTextColor(keyText)
                    background = rounded(if (index == emojiCategory) special else Color.TRANSPARENT, 8)
                    setOnClickListener {
                        emojiCategory = index
                        refreshKeyboard(root)
                    }
                }
                categoryBar.addView(tab, LinearLayout.LayoutParams(dp(46), dp(38)))
            }
            root.addView(categoryScroll, LinearLayout.LayoutParams(-1, dp(38)))
            val recent = recentEmojis()
            if (recent.isNotEmpty()) {
                val recentRow = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
                val recentTitle = TextView(this).apply {
                    text = "الأخيرة"
                    textSize = 12f
                    gravity = Gravity.CENTER
                    setTextColor(keyText)
                    contentDescription = "الرموز التعبيرية المستخدمة مؤخراً"
                }
                recentRow.addView(recentTitle, LinearLayout.LayoutParams(dp(48), dp(42)))
                val recentItems = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
                recent.forEach { emoji ->
                    val item = TextView(this).apply {
                        text = emoji
                        textSize = 23f
                        gravity = Gravity.CENTER
                        contentDescription = "إدراج رمز مستخدم مؤخراً " + emoji
                        isFocusable = true
                        isClickable = true
                        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
                        setOnClickListener { insertEmoji(emoji) }
                    }
                    recentItems.addView(item, LinearLayout.LayoutParams(dp(40), dp(42)))
                }
                val recentScroll = HorizontalScrollView(this).apply {
                    isHorizontalScrollBarEnabled = false
                    addView(recentItems)
                }
                recentRow.addView(recentScroll, LinearLayout.LayoutParams(0, dp(42), 1f))
                root.addView(recentRow, LinearLayout.LayoutParams(-1, dp(42)))
            }
            val emojiList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            categories.getOrNull(emojiCategory)?.second.orEmpty().chunked(8).forEach { group ->
                val emojiRow = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER
                }
                group.forEach { emoji ->
                    val item = TextView(this).apply {
                        text = emoji
                        textSize = 25f
                        gravity = Gravity.CENTER
                        contentDescription = "إدراج رمز تعبيري " + emoji
                        isFocusable = true
                        isClickable = true
                        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
                        setOnClickListener { insertEmoji(emoji) }
                    }
                    emojiRow.addView(item, LinearLayout.LayoutParams(0, dp(44), 1f))
                }
                emojiList.addView(emojiRow, LinearLayout.LayoutParams(-1, dp(44)))
            }
            val emojiScroll = ScrollView(this).apply {
                isFillViewport = true
                addView(emojiList)
            }
            root.addView(emojiScroll, LinearLayout.LayoutParams(-1, dp(190)))
        }
        if (!symbols && !emojiMode) {
            val numberRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }
            "1234567890".forEach { digit ->
                val button = keyButton(digit.toString(), false).apply {
                    textSize = 19f
                    setOnClickListener {
                        if (vibration) it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        currentInputConnection?.commitText(digit.toString(), 1)
                        refreshSuggestions(root)
                    }
                }
                val lp = LinearLayout.LayoutParams(0, dp(keyHeight - 7), 1f)
                lp.setMargins(dp(2), dp(2), dp(2), dp(2))
                numberRow.addView(button, lp)
            }
            root.addView(numberRow, LinearLayout.LayoutParams(-1, dp(keyHeight - 3)))
        }

        if (emojiMode) return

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
                button.setOnClickListener {
                    if (vibration) it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    press(label, root)
                }
                if (label == "⌫") {
                    button.setOnLongClickListener {
                        if (vibration) it.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        deleteWord()
                        true
                    }
                }
                if (!english && !symbols && label.length == 1 && label[0] in '\u0600'..'\u06FF') {
                    button.setOnLongClickListener {
                        if (vibration) it.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        showArabicAlternates(button, label)
                        true
                    }
                }
                val weight = if (label in listOf("⇧", "⌫", "ABC", "?123")) 1.35f else 1f
                val height = if (index == 0) keyHeight - 4 else keyHeight
                val lp = LinearLayout.LayoutParams(0, dp(height), weight)
                lp.setMargins(dp(2), dp(3), dp(2), dp(3))
                row.addView(button, lp)
            }
            root.addView(row, LinearLayout.LayoutParams(-1, dp(keyHeight + 6)))
        }

        val bottom = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        addBottom(bottom, if (symbols) "ABC" else "?123", 1.15f) {
            symbols = !symbols; shifted = false; refreshKeyboard(root)
        }
        addBottom(bottom, "🌐", 0.85f) {
            english = !english; symbols = false; shifted = false; updateAutoCapitalization(); refreshKeyboard(root)
        }
        addBottom(bottom, if (english) "," else "،", 0.7f) {
            commitWordAndSuffix(if (english) "," else "،", root)
        }
        addBottom(bottom, "مسافة", 3.4f) { commitSpace(root) }
        addBottom(bottom, ".", 0.7f) { commitWordAndSuffix(".", root) }
        addBottom(bottom, "↵", 0.9f) { press("↵", root) }
        root.addView(bottom, LinearLayout.LayoutParams(-1, dp(keyHeight + 3)))
    }

    private fun arabicAlternates(letter: String): List<String> = when (letter) {
        "ا" -> listOf("أ", "إ", "آ", "ٱ")
        "ي" -> listOf("ى", "ئ")
        "ه" -> listOf("ة")
        "و" -> listOf("ؤ")
        "ك" -> listOf("ک")
        "س" -> listOf("ص", "ث")
        "د" -> listOf("ذ")
        "ر" -> listOf("ز")
        "ح" -> listOf("ج", "خ")
        "ع" -> listOf("غ")
        "ت" -> listOf("ة", "ث")
        "ء" -> listOf("ئ", "ؤ", "أ", "إ")
        else -> emptyList()
    }

    private fun arabicDiacritics(): List<String> =
        listOf("َ", "ً", "ُ", "ٌ", "ِ", "ٍ", "ْ", "ّ", "ٰ", "ٓ")

    private fun showArabicAlternates(anchor: View, base: String) {
        dismissAlternatesPopup()
        // Long-press offers letter variants and common Arabic marks, including all tanween forms.
        val choices = (listOf(base) + arabicAlternates(base) + arabicDiacritics()).distinct()
        val strip = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(5), dp(4), dp(5), dp(4))
            background = rounded(special, 9)
        }
        // Keep every alternate reachable on narrow screens and when the key is near an edge.
        val scrollStrip = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            isFillViewport = true
            clipToPadding = false
            setBackgroundColor(Color.TRANSPARENT)
            addView(strip)
        }
        val popupWidth = (resources.displayMetrics.widthPixels - dp(24)).coerceAtLeast(dp(180))
        val popup = PopupWindow(scrollStrip, popupWidth, dp(54), true).apply {
            elevation = dp(8).toFloat()
            setBackgroundDrawable(rounded(special, 9))
        }
        choices.forEach { character ->
            val choice = TextView(this).apply {
                text = character
                contentDescription = "إدراج $character"
                isFocusable = true
                isClickable = true
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
                textSize = 23f
                gravity = Gravity.CENTER
                typeface = keyTypeface
                setTextColor(keyText)
                // Keep Arabic marks in the same ivory/white ink as the letters.
                // A very soft neutral shadow improves contrast without adding color.
                setShadowLayer(1.2f, 0f, dp(1).toFloat(), Color.argb(72, 0, 0, 0))
                setPadding(dp(9), 0, dp(9), 0)
                setOnClickListener {
                    // Alternate characters are direct keyboard input, not learned or clipboard data.
                    // Keep them available in password and other sensitive fields as well.
                    currentInputConnection?.commitText(character, 1)
                    popup.dismiss()
                    keyboard?.let { refreshSuggestions(it) }
                }
            }
            strip.addView(choice, LinearLayout.LayoutParams(-2, -1))
        }
        alternatesPopup = popup
        popup.setOnDismissListener { if (alternatesPopup === popup) alternatesPopup = null }
        popup.showAsDropDown(anchor, 0, -dp(58), Gravity.CENTER_HORIZONTAL)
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
        contentDescription = when (label) {
            "⌫" -> "حذف النص المحدد أو الحرف"
            "⇧" -> "تبديل الأحرف الكبيرة"
            "↵" -> "إدخال أو تنفيذ"
            "?123" -> "لوحة الأرقام والرموز"
            "ABC" -> "لوحة الحروف"
            "مسافة" -> "مسافة"
            "🌐" -> "تبديل اللغة"
            else -> when {
                label.length == 1 && label[0].isDigit() -> "إدراج الرقم $label"
                label.length == 1 && label[0].isLetter() -> "إدراج الحرف $label"
                label.length == 1 -> "إدراج الرمز $label"
                else -> label
            }
        }
        isAllCaps = false
        textSize = if (label.length > 1) 15f else 22f
        typeface = keyTypeface
        val isArabicMark = label.isNotEmpty() && label.all { it in "ًٌٍَُِّْٰٓ" }
        setTextColor(if (isSpecial) accent else keyText)
        if (isArabicMark) {
            // Match the normal key lettering; use only a subtle transparent shadow.
            setShadowLayer(1.2f, 0f, dp(1).toFloat(), Color.argb(72, 0, 0, 0))
        }
        background = keycap(if (isSpecial) special else ink, isSpecial)
        elevation = dp(if (isSpecial) 1 else 3).toFloat()
        stateListAnimator = null
        minWidth = 0; minimumWidth = 0; minHeight = 0; minimumHeight = 0
        setPadding(0, 0, 0, 0)
        isFocusable = true
        isClickable = true
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
    }

    private fun addTool(row: LinearLayout, label: String, action: () -> Unit) {
        val view = TextView(this).apply {
            text = label; textSize = 21f; gravity = Gravity.CENTER
            contentDescription = when (label) {
                "⋯" -> "المزيد من خيارات لوحة المفاتيح"
                "☺" -> "فتح لوحة الإيموجي"
                "⚙" -> "إعدادات لوحة المفاتيح"
                "▣" -> "الحافظة"
                "←" -> "تحريك المؤشر لليسار"
                "→" -> "تحريك المؤشر لليمين"
                "🌐" -> "تبديل اللغة"
                else -> label
            }
            typeface = keyTypeface
            isFocusable = true
            isClickable = true
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
            setTextColor(ink); setOnClickListener { action() }
        }
        row.addView(view, LinearLayout.LayoutParams(0, -1, 1f))
    }

    private fun addBottom(row: LinearLayout, label: String, weight: Float, action: () -> Unit) {
        val button = keyButton(label, label in listOf("?123", "ABC", "↵", "🌐"))
        button.textSize = if (label.length > 3) 13f else 19f
        button.setOnClickListener {
            if (vibration) it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            action()
        }
        val lp = LinearLayout.LayoutParams(0, dp(keyHeight), weight)
        lp.setMargins(dp(2), 0, dp(2), 0)
        row.addView(button, lp)
    }

    private fun deletePreviousCharacter(ic: InputConnection) {
        // A selected range takes precedence over deleting text before the cursor.
        if (UnicodeBackspacePolicy.hasSelection(ic.getSelectedText(0))) {
            ic.commitText("", 1)
            return
        }
        // Delete the complete grapheme cluster so emoji sequences and Arabic marks
        // are not left partially visible. Use UTF-16 units consistently on all APIs.
        val before = ic.getTextBeforeCursor(64, 0)?.toString().orEmpty()
        val units = UnicodeBackspacePolicy.utf16UnitsToDelete(before)
        if (units > 0) ic.deleteSurroundingText(units, 0)
    }

    private fun press(label: String, root: LinearLayout) {
        val ic = currentInputConnection ?: return
        when (label) {
            "⌫" -> { deletePreviousCharacter(ic); refreshSuggestions(root) }
            "⇧" -> { shifted = !shifted; refreshKeyboard(root) }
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
                if (english && shifted) { shifted = false; refreshKeyboard(root) } else refreshSuggestions(root)
            }
        }
    }


    private fun addSuggestionRow(root: LinearLayout) {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        val word = currentWord()
        val contextSnapshot = currentInputConnection?.getTextBeforeCursor(100, 0)?.toString().orEmpty()
        val suggestions = if (sensitiveInput || !suggestionsEnabled()) emptyList() else if (word.isEmpty())
            run {
                val context = currentInputConnection?.getTextBeforeCursor(100, 0)?.toString().orEmpty()
                val previous = previousContextWord(context)
                (learnedContextNextWords(context) + learnedNextWords(previous) + LocalSuggestionEngine.nextWords(context, english)).distinct()
            }
        else LocalSuggestionEngine.suggest(word, english, learnedWords())
        suggestions.take(3).forEach { word ->
            val item = TextView(this).apply {
                text = word; textSize = 16f; gravity = Gravity.CENTER; typeface = keyTypeface; setTextColor(ink)
                contentDescription = "اقتراح كلمة: $word"
                isFocusable = true
                isClickable = true
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
                setOnClickListener { chooseSuggestion(word, root, contextSnapshot) }
            }
            row.addView(item, LinearLayout.LayoutParams(0, dp(34), 1f))
        }
        root.addView(row, LinearLayout.LayoutParams(-1, dp(34)))
    }

    private fun refreshSuggestions(root: LinearLayout) {
        if (root.childCount <= 1) return
        val row = root.getChildAt(1) as? LinearLayout ?: return
        row.removeAllViews()
        val word = currentWord()
        val contextSnapshot = currentInputConnection?.getTextBeforeCursor(100, 0)?.toString().orEmpty()
        val suggestions = if (sensitiveInput || !suggestionsEnabled()) emptyList() else if (word.isEmpty())
            run {
                val context = currentInputConnection?.getTextBeforeCursor(100, 0)?.toString().orEmpty()
                val previous = previousContextWord(context)
                (learnedContextNextWords(context) + learnedNextWords(previous) + LocalSuggestionEngine.nextWords(context, english)).distinct()
            }
        else LocalSuggestionEngine.suggest(word, english, learnedWords())
        suggestions.take(3).forEach { word ->
            val item = TextView(this).apply {
                text = word; textSize = 16f; gravity = Gravity.CENTER; typeface = keyTypeface; setTextColor(ink)
                contentDescription = "اقتراح كلمة: $word"
                isFocusable = true
                isClickable = true
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
                setOnClickListener { chooseSuggestion(word, root, contextSnapshot) }
            }
            row.addView(item, LinearLayout.LayoutParams(0, dp(34), 1f))
        }
    }

    private fun chooseSuggestion(word: String, root: LinearLayout, expectedContext: String) {
        // A rendered suggestion is valid only for the exact editor text snapshot that produced it.
        // This prevents a delayed/stale view from replacing a word in a newer input context.
        if (sensitiveInput || !suggestionsEnabled()) return
        val ic = currentInputConnection ?: return
        val actualContext = ic.getTextBeforeCursor(100, 0)?.toString().orEmpty()
        if (!SuggestionActivationPolicy.matches(expectedContext, actualContext)) return
        val old = currentWord()
        if (old.isNotEmpty()) ic.deleteSurroundingText(old.length, 0)
        ic.commitText(formatLatin(word) + " ", 1)
        rememberWord(word)
        updateAutoCapitalization()
        if (english) refreshKeyboard(root) else refreshSuggestions(root)
    }

    private fun currentWord(): String {
        val before = currentInputConnection?.getTextBeforeCursor(60, 0)?.toString().orEmpty()
        return before.takeLastWhile { !it.isWhitespace() && it !in ".,،!?؟;:" }
    }

    private fun commitSpace(root: LinearLayout) {
        val ic = currentInputConnection ?: return
        // Double-space inserts a sentence-ending period in ordinary text fields.
        // Sensitive fields are excluded, and punctuation/blank runs are left untouched.
        val beforeCursor = ic.getTextBeforeCursor(2, 0)?.toString().orEmpty()
        if (!sensitiveInput && beforeCursor.length == 2 &&
            beforeCursor[1] == ' ' && !beforeCursor[0].isWhitespace() &&
            beforeCursor[0] !in ".!?؟،,;:" ) {
            ic.deleteSurroundingText(1, 0)
            ic.commitText(". ", 1)
            updateAutoCapitalization()
            if (english) refreshKeyboard(root) else refreshSuggestions(root)
            return
        }
        val word = currentWord()
        if (word.isNotEmpty()) rememberTransition(word)
        val corrected = if (sensitiveInput || !autoCorrectionEnabled()) null else LocalSuggestionEngine.correct(word, english)
        if (word.isNotEmpty() && corrected != null) {
            ic.deleteSurroundingText(word.length, 0)
            ic.commitText(formatLatin(corrected), 1)
            rememberWord(corrected)
        } else if (word.isNotEmpty()) {
            if (unicodeLatinStyle) {
                ic.deleteSurroundingText(word.length, 0)
                ic.commitText(formatLatin(word), 1)
            }
            rememberWord(word)
        }
        ic.commitText(" ", 1)
        updateAutoCapitalization()
        if (english) refreshKeyboard(root) else refreshSuggestions(root)
    }


    private fun commitWordAndSuffix(suffix: String, root: LinearLayout) {
        val ic = currentInputConnection ?: return
        val word = currentWord()
        var output = word
        if (word.isNotEmpty()) {
            if (!sensitiveInput) {
                rememberTransition(word)
                val corrected = if (autoCorrectionEnabled()) LocalSuggestionEngine.correct(word, english) else null
                if (corrected != null) output = corrected
                rememberWord(output)
            }
            output = formatLatin(output)
            if (output != word) {
                ic.deleteSurroundingText(word.length, 0)
                ic.commitText(output, 1)
            }
        }
        ic.commitText(suffix, 1)
        updateAutoCapitalization()
        if (english) refreshKeyboard(root) else refreshSuggestions(root)
    }

    // Mathematical Sans-Serif Bold Unicode alphabet; Arabic and non-Latin characters pass through unchanged.
    private fun formatLatin(value: String): String {
        if (!unicodeLatinStyle || sensitiveInput) return value
        return buildString {
            value.forEach { ch ->
                when (ch) {
                    in 'A'..'Z' -> appendCodePoint(0x1D5D4 + (ch - 'A'))
                    in 'a'..'z' -> appendCodePoint(0x1D5EE + (ch - 'a'))
                    else -> append(ch)
                }
            }
        }
    }

    private fun pasteClipboard() {
        if (sensitiveInput) return
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip: ClipData? = clipboard.primaryClip
        if (clip != null && clip.itemCount > 0) {
            val text = clip.getItemAt(0).coerceToText(this)
            if (!text.isNullOrEmpty()) currentInputConnection?.commitText(formatLatin(text.toString()), 1)
        }
    }

    private fun showClipboardManager(anchor: View) {
        if (sensitiveInput) return
        dismissClipboardPopup()
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(8), dp(10), dp(8))
            background = rounded(special, 12)
        }
        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        fun action(label: String, id: Int) {
            val button = TextView(this).apply {
                text = label; textSize = 14f; gravity = Gravity.CENTER
                contentDescription = if (label == "نسخ") "نسخ النص المحدد" else "قص النص المحدد"
                isFocusable = true
                isClickable = true
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
                setTextColor(ink); setPadding(dp(12), dp(8), dp(12), dp(8))
                setOnClickListener {
                    // Clipboard popups can remain visible after the editor changes; never act in a sensitive field.
                    if (sensitiveInput) return@setOnClickListener
                    val selected = if (id == android.R.id.cut || id == android.R.id.copy)
                        currentInputConnection?.getSelectedText(0)?.toString().orEmpty() else ""
                    currentInputConnection?.performContextMenuAction(id)
                    if (selected.isNotBlank()) saveClipboardEntry(selected)
                }
            }
            actions.addView(button, LinearLayout.LayoutParams(0, dp(42), 1f))
        }
        action("نسخ", android.R.id.copy)
        action("قص", android.R.id.cut)
        val paste = TextView(this).apply {
            text = "لصق"; textSize = 14f; gravity = Gravity.CENTER
            contentDescription = "لصق محتوى الحافظة"; isFocusable = true
            isClickable = true
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
            setTextColor(ink); setPadding(dp(12), dp(8), dp(12), dp(8))
            setOnClickListener {
                if (sensitiveInput) return@setOnClickListener
                pasteClipboard()
            }
        }
        actions.addView(paste, LinearLayout.LayoutParams(0, dp(42), 1f))
        val clear = TextView(this).apply {
            text = "مسح السجل"; textSize = 13f; gravity = Gravity.CENTER
            contentDescription = "مسح سجل الحافظة المحفوظ"; isFocusable = true
            isClickable = true
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
            setTextColor(ink); setPadding(dp(8), dp(8), dp(8), dp(8))
            setOnClickListener {
                if (sensitiveInput) return@setOnClickListener
                getSharedPreferences("keyboard_settings", Context.MODE_PRIVATE).edit().remove("clipboard_history").apply()
                showClipboardManager(anchor)
            }
        }
        actions.addView(clear, LinearLayout.LayoutParams(-2, dp(42)))
        content.addView(actions)
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        clipboardEntries().forEach { entry ->
            val item = TextView(this).apply {
                text = entry.replace("\\n", " "); maxLines = 2; textSize = 15f
                contentDescription = "عنصر من الحافظة؛ اضغط لإدراجه واضغط مطولاً لحذفه"
                isFocusable = true
                isClickable = true
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
                setTextColor(ink); setPadding(dp(10), dp(10), dp(10), dp(10))
                setOnClickListener {
                    // Re-check at activation time because the popup may outlive its original input field.
                    if (sensitiveInput) return@setOnClickListener
                    currentInputConnection?.commitText(formatLatin(entry), 1)
                    saveClipboardEntry(entry)
                    keyboard?.let { refreshSuggestions(it) }
                }
                setOnLongClickListener {
                    if (sensitiveInput) return@setOnLongClickListener true
                    persistClipboardEntries(clipboardEntries().filterNot { it == entry })
                    showClipboardManager(anchor)
                    true
                }
            }
            list.addView(item, LinearLayout.LayoutParams(-1, -2))
        }
        if (clipboardEntries().isEmpty()) {
            list.addView(TextView(this).apply { text = "لا توجد نصوص محفوظة بعد"; setTextColor(ink); gravity = Gravity.CENTER; setPadding(0, dp(16), 0, dp(16)) })
        }
        val scroll = ScrollView(this).apply { addView(list); isFillViewport = true }
        content.addView(scroll, LinearLayout.LayoutParams(dp(300), dp(220)))
        val popup = PopupWindow(content, -2, -2, true).apply {
            elevation = dp(10).toFloat()
            setBackgroundDrawable(rounded(special, 12))
        }
        clipboardPopup = popup
        popup.setOnDismissListener { if (clipboardPopup === popup) clipboardPopup = null }
        popup.showAsDropDown(anchor, 0, -dp(240), Gravity.TOP)
    }

    private fun deleteWord() {
        val ic = currentInputConnection ?: return
        val before = ic.getTextBeforeCursor(100, 0)?.toString().orEmpty()
        val count = before.takeLastWhile { !it.isWhitespace() }.length
        ic.deleteSurroundingText(if (count > 0) count else 1, 0)
        keyboard?.let { refreshSuggestions(it) }
    }

    private fun sendArrow(keyCode: Int) {
        currentInputConnection?.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        currentInputConnection?.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
    }

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(radius).toFloat()
    }

    private fun keycap(color: Int, isSpecial: Boolean) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(5).toFloat()
        setStroke(dp(if (isSpecial) 1 else 2), if (isSpecial) Color.rgb(205, 157, 96) else Color.rgb(255, 249, 231))
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
