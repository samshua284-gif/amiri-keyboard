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
            LocalSuggestionEngine.normalizeForLearning("على", false)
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
    fun prefersTwoWordEnglishContextOverSingleWordFallback() {
        assertEquals(listOf("you"), LocalSuggestionEngine.nextWords("how are ", true))
        assertEquals(listOf("for"), LocalSuggestionEngine.nextWords("thank you ", true))
    }

    @Test
    fun predictsArabicFromTwoWordContextWithPunctuation() {
        assertTrue(LocalSuggestionEngine.nextWords("كيف، حالك ", false).contains("اليوم"))
        assertTrue(LocalSuggestionEngine.nextWords("الحمد لله ", false).contains("دائما"))
    }

    @Test
    fun handlesContextWithoutTrailingSpaceAndIgnoresEmptyTokens() {
        assertEquals(listOf("morning", "day", "evening"), LocalSuggestionEngine.nextWords("good", true))
        assertTrue(LocalSuggestionEngine.nextWords("   ", true).isEmpty())
    }

    @Test
    fun normalizesLearnedContextTokensForArabicAndEnglish() {
        val englishContext = listOf("how", "are").joinToString("__")
        assertEquals("how__are", englishContext)
        val arabicFirst = LocalSuggestionEngine.normalizeForLearning("أَلْف", false)
        val arabicSecond = LocalSuggestionEngine.normalizeForLearning("الف", false)
        assertEquals(arabicFirst, arabicSecond)
    }

    @Test
    fun returnsNoCorrectionForUnknownWords() {
        assertEquals(null, LocalSuggestionEngine.correct("keyboard", true))
        assertEquals(null, LocalSuggestionEngine.correct("", true))
    }

    @Test
    fun ranksLearnedEnglishWordsAndKeepsSuggestionLimit() {
        val suggestions = LocalSuggestionEngine.suggest(
            "hel",
            true,
            setOf("helicopter", "hello", "help")
        )

        assertEquals("hel", suggestions.first())
        assertEquals(listOf("hel", "help", "hello"), suggestions)
        assertTrue(suggestions.size <= 3)
    }

    @Test
    fun collapsesArabicLearnedSpellingsThatNormalizeToTheSameWord() {
        val suggestions = LocalSuggestionEngine.suggest(
            "ال",
            false,
            setOf("أَلْف", "الف")
        )
        val normalizedCandidates = suggestions.drop(1)
            .map { LocalSuggestionEngine.normalizeForLearning(it, false) }

        assertEquals(normalizedCandidates.distinct(), normalizedCandidates)
        assertTrue(suggestions.size <= 3)
    }

    @Test
    fun keepsArabicCorrectionMatchingIndependentOfDiacritics() {
        assertEquals("هذا", LocalSuggestionEngine.correct("هَاذا", false))
        assertEquals("إن شاء الله", LocalSuggestionEngine.correct("انشاءالله", false))
    }
}
