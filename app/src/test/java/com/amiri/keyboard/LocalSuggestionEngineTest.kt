package com.amiri.keyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalSuggestionEngineTest {
    @Test
    fun correctsEnglishTyposAndPreservesCase() {
        assertEquals("the", LocalSuggestionEngine.correct("teh", true))
        assertEquals("The", LocalSuggestionEngine.correct("Teh", true))
        assertEquals("THE", LocalSuggestionEngine.correct("TEH", true))
        assertEquals("don't", LocalSuggestionEngine.correct("dont", true))
    }

    @Test
    fun normalizesArabicMarksAndLetterVariantsForLearning() {
        assertEquals(
            LocalSuggestionEngine.normalizeForLearning("الف", false),
            LocalSuggestionEngine.normalizeForLearning("أَلِف", false)
        )
        assertEquals(
            LocalSuggestionEngine.normalizeForLearning("علي", false),
            LocalSuggestionEngine.normalizeForLearning("عليى", false)
        )
    }

    @Test
    fun offersPrefixSuggestionsWithoutRepeatingTheTypedPrefix() {
        val suggestions = LocalSuggestionEngine.suggest("hel", true)
        assertEquals("hel", suggestions.first())
        assertTrue(suggestions.contains("hello"))
        assertTrue(suggestions.size <= 3)
    }

    @Test
    fun offersCommonNextWordPhrases() {
        assertTrue(LocalSuggestionEngine.nextWords("good ", true).contains("morning"))
        assertTrue(LocalSuggestionEngine.nextWords("السلام ", false).contains("عليكم"))
    }

    @Test
    fun returnsNoCorrectionForUnknownWords() {
        assertEquals(null, LocalSuggestionEngine.correct("keyboard", true))
        assertEquals(null, LocalSuggestionEngine.correct("", true))
    }
}
