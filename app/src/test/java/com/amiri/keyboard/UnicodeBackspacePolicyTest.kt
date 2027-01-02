package com.amiri.keyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UnicodeBackspacePolicyTest {

    @Test
    fun detectsSelectedTextBeforeDeletingPreviousGrapheme() {
        assertTrue(UnicodeBackspacePolicy.hasSelection("selected"))
        assertFalse(UnicodeBackspacePolicy.hasSelection(""))
        assertFalse(UnicodeBackspacePolicy.hasSelection(null))
    }

    @Test
    fun deletesOnlyTheFinalFlagClusterFromRegionalIndicatorRuns() {
        assertEquals("🇸".length, UnicodeBackspacePolicy.utf16UnitsToDelete("🇴🇲🇸"))
        assertEquals("🇸🇦".length, UnicodeBackspacePolicy.utf16UnitsToDelete("🇴🇲🇸🇦"))
    }
    @Test
    fun deletesBothUtf16UnitsForSupplementaryEmoji() {
        assertEquals(2, UnicodeBackspacePolicy.utf16UnitsToDelete("A😀"))
    }

    @Test
    fun deletesOneUnitForArabicAndLatinCharacters() {
        assertEquals(1, UnicodeBackspacePolicy.utf16UnitsToDelete("مرحبا"))
        assertEquals(1, UnicodeBackspacePolicy.utf16UnitsToDelete("word"))
    }

    @Test
    fun returnsZeroWhenCursorHasNoPrecedingText() {
        assertEquals(0, UnicodeBackspacePolicy.utf16UnitsToDelete(""))
    }

    @Test
    fun deletesArabicLetterTogetherWithItsCombiningDiacritics() {
        assertEquals("بَ".length, UnicodeBackspacePolicy.utf16UnitsToDelete("ا بَ"))
        assertEquals("بّ".length, UnicodeBackspacePolicy.utf16UnitsToDelete("بّ"))
    }

    @Test
    fun deletesEmojiWithSkinToneAndVariationSelectorAsOneCluster() {
        assertEquals("👍🏽".length, UnicodeBackspacePolicy.utf16UnitsToDelete("x👍🏽"))
        assertEquals("✈️".length, UnicodeBackspacePolicy.utf16UnitsToDelete("x✈️"))
    }

    @Test
    fun deletesJoinedFamilyEmojiAsOneCluster() {
        val family = "👨‍👩‍👧‍👦"
        assertEquals(family.length, UnicodeBackspacePolicy.utf16UnitsToDelete("x$family"))
    }

    @Test
    fun deletesZwjEmojiWithSkinToneModifiersAsOneCluster() {
        val astronaut = "👩🏽‍🚀"
        val family = "👨🏽‍👩🏻‍👧🏾‍👦"
        assertEquals(astronaut.length, UnicodeBackspacePolicy.utf16UnitsToDelete("x$astronaut"))
        assertEquals(family.length, UnicodeBackspacePolicy.utf16UnitsToDelete("x$family"))
    }

    @Test
    fun deletesFlagPairAndKeycapAsSingleClusters() {
        assertEquals("🇴🇲".length, UnicodeBackspacePolicy.utf16UnitsToDelete("x🇴🇲"))
        assertEquals("1️⃣".length, UnicodeBackspacePolicy.utf16UnitsToDelete("x1️⃣"))
    }

    @Test
    fun deletesCarriageReturnAndLineFeedTogether() {
        assertEquals(2, UnicodeBackspacePolicy.utf16UnitsToDelete("x\r\n"))
    }
}
