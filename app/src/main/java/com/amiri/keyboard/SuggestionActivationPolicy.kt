package com.amiri.keyboard

/** Guards suggestion clicks against views retained across input-context changes. */
object SuggestionActivationPolicy {
    fun matches(expectedContext: String, actualContext: String): Boolean =
        expectedContext == actualContext
}
