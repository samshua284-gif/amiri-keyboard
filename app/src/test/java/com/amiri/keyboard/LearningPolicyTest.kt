package com.amiri.keyboard

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LearningPolicyTest {
    @Test
    fun allowsLearnedSuggestionsWhenAllFeaturesAreEnabledInOrdinaryText() {
        assertTrue(LearningPolicy.canUseLearnedData(true, true, false))
    }

    @Test
    fun hidesPreviouslyLearnedSuggestionsWhenLearningIsDisabled() {
        assertFalse(LearningPolicy.canUseLearnedData(false, true, false))
    }

    @Test
    fun hidesLearnedSuggestionsWhenSuggestionsAreDisabled() {
        assertFalse(LearningPolicy.canUseLearnedData(true, false, false))
    }

    @Test
    fun neverUsesLearnedSuggestionsInSensitiveFields() {
        assertFalse(LearningPolicy.canUseLearnedData(true, true, true))
    }
}
