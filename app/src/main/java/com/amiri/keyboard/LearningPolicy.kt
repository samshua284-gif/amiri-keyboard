package com.amiri.keyboard

/**
 * Centralizes the gates for reading personalized learning data.
 * Disabling learning must hide previously learned words and transitions as well as stop new writes.
 */
internal object LearningPolicy {
    fun canUseLearnedData(
        learningEnabled: Boolean,
        suggestionsEnabled: Boolean,
        sensitiveInput: Boolean
    ): Boolean = learningEnabled && suggestionsEnabled && !sensitiveInput
}
