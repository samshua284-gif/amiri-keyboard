package com.amiri.keyboard

import org.junit.Assert.assertEquals
import org.junit.Test

class UnicodeBackspacePolicyTest {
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
}
