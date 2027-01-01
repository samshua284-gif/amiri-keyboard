package com.amiri.keyboard

import android.text.InputType
import android.view.inputmethod.EditorInfo

internal object InputFieldPolicy {
    fun isSensitive(inputType: Int, imeOptions: Int): Boolean {
        val inputClass = inputType and InputType.TYPE_MASK_CLASS
        val variation = inputType and InputType.TYPE_MASK_VARIATION
        val sensitiveVariation = when (variation) {
            InputType.TYPE_TEXT_VARIATION_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
            InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS,
            InputType.TYPE_TEXT_VARIATION_URI -> true
            else -> false
        }
        return inputClass != InputType.TYPE_CLASS_TEXT ||
            (inputType and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS) != 0 ||
            (imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) != 0 ||
            sensitiveVariation
    }
}
