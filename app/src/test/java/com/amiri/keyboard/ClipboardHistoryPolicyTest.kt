package com.amiri.keyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ClipboardHistoryPolicyTest {
    @Test
    fun addsNewestEntryFirstAndMovesDuplicatesToTheFront() {
        assertEquals(
            listOf("second", "first"),
            ClipboardHistoryPolicy.add(listOf("first", "second"), "second")
        )
    }

    @Test
    fun rejectsBlankAndOversizedEntries() {
        assertEquals(listOf("kept"), ClipboardHistoryPolicy.add(listOf("kept"), "   "))
        assertEquals(
            listOf("kept"),
            ClipboardHistoryPolicy.add(listOf("kept"), "x".repeat(ClipboardHistoryPolicy.MAX_ENTRY_LENGTH + 1))
        )
    }

    @Test
    fun normalizationRemovesDuplicatesAndInvalidLegacyEntries() {
        val entries = ClipboardHistoryPolicy.normalize(
            listOf("alpha", "", "alpha", "x".repeat(ClipboardHistoryPolicy.MAX_ENTRY_LENGTH + 1), "beta")
        )
        assertEquals(listOf("alpha", "beta"), entries)
    }

    @Test
    fun historyNeverExceedsTwentyEntries() {
        val entries = ClipboardHistoryPolicy.normalize((1..25).map { "entry-$it" })
        assertEquals(ClipboardHistoryPolicy.MAX_ENTRIES, entries.size)
        assertEquals("entry-1", entries.first())
        assertEquals("entry-20", entries.last())
        assertTrue(entries.distinct().size == entries.size)
    }

    @Test
    fun preservesEntriesAtTheMaximumSupportedLength() {
        val entry = "x".repeat(ClipboardHistoryPolicy.MAX_ENTRY_LENGTH)
        assertEquals(listOf(entry), ClipboardHistoryPolicy.add(emptyList(), entry))
    }
}
