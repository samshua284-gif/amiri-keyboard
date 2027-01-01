package com.amiri.keyboard

import android.text.InputType
import android.view.inputmethod.EditorInfo
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InputFieldPolicyTest {
    @Test
    fun treatsPasswordAndNonTextFieldsAsSensitive() {
        assertTrue(InputFieldPolicy.isSensitive(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD, 0))
        assertTrue(InputFieldPolicy.isSensitive(InputType.TYPE_CLASS_NUMBER, 0))
    }

    @Test
    fun respectsNoSuggestionsAndNoPersonalizedLearningFlags() {
        assertTrue(InputFieldPolicy.isSensitive(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS, 0))
        assertTrue(InputFieldPolicy.isSensitive(InputType.TYPE_CLASS_TEXT, EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING))
    }

    @Test
    fun allowsOrdinaryTextFields() {
        assertFalse(InputFieldPolicy.isSensitive(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_NORMAL, 0))
    }
}
