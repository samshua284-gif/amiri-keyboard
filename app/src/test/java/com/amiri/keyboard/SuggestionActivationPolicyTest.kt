package com.amiri.keyboard

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SuggestionActivationPolicyTest {
    @Test
    fun acceptsSuggestionOnlyForTheTextSnapshotThatCreatedIt() {
        assertTrue(SuggestionActivationPolicy.matches("hello ", "hello "))
        assertFalse(SuggestionActivationPolicy.matches("hello ", "hello world"))
        assertFalse(SuggestionActivationPolicy.matches("old field text", "new field text"))
        assertFalse(SuggestionActivationPolicy.matches("", "new text"))
    }
}
