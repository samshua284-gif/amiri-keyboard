package com.amiri.keyboard

import android.text.InputType
import android.view.inputmethod.EditorInfo
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InputFieldPolicyTest {
    @Test
    fun treatsAllPasswordVariationsAsSensitive() {
        val variations = listOf(
            InputType.TYPE_TEXT_VARIATION_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
        )
        variations.forEach { variation ->
            assertTrue(InputFieldPolicy.isSensitive(InputType.TYPE_CLASS_TEXT or variation, 0))
        }
    }

    @Test
    fun treatsContactUriAndNonTextFieldsAsSensitive() {
        val variations = listOf(
            InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
            InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS,
            InputType.TYPE_TEXT_VARIATION_URI
        )
        variations.forEach { variation ->
            assertTrue(InputFieldPolicy.isSensitive(InputType.TYPE_CLASS_TEXT or variation, 0))
        }
        assertTrue(InputFieldPolicy.isSensitive(InputType.TYPE_CLASS_NUMBER, 0))
        assertTrue(InputFieldPolicy.isSensitive(InputType.TYPE_CLASS_PHONE, 0))
        assertTrue(InputFieldPolicy.isSensitive(InputType.TYPE_CLASS_DATETIME, 0))
    }

    @Test
    fun respectsBothPrivacyFlags() {
        assertTrue(InputFieldPolicy.isSensitive(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS, 0))
        assertTrue(InputFieldPolicy.isSensitive(InputType.TYPE_CLASS_TEXT, EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING))
    }

    @Test
    fun allowsOrdinaryTextFields() {
        assertFalse(InputFieldPolicy.isSensitive(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_NORMAL, 0))
        assertFalse(InputFieldPolicy.isSensitive(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, 0))
    }
}
