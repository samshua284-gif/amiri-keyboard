package com.amiri.keyboard

import org.junit.Assert.assertEquals
import org.junit.Test

class RecentEmojiHistoryPolicyTest {
    @Test
    fun addsNewestEmojiFirstAndMovesDuplicatesToTheFront() {
        assertEquals(
            listOf("🎉", "😀"),
            RecentEmojiHistoryPolicy.add(listOf("😀", "🎉"), "🎉")
        )
    }

    @Test
    fun ignoresBlankEntries() {
        assertEquals(
            listOf("😀", "❤️"),
            RecentEmojiHistoryPolicy.normalize(listOf("😀", "", " ", "❤️"))
        )
    }

    @Test
    fun keepsAtMostTwentyUniqueEntries() {
        val entries = RecentEmojiHistoryPolicy.normalize((1..25).map { "emoji-$it" })
        assertEquals(RecentEmojiHistoryPolicy.MAX_ENTRIES, entries.size)
        assertEquals("emoji-1", entries.first())
        assertEquals("emoji-20", entries.last())
    }

    @Test
    fun addingAnEmojiToFullHistoryKeepsNewestTwenty() {
        val existing = (1..20).map { "emoji-$it" }
        val updated = RecentEmojiHistoryPolicy.add(existing, "new")
        assertEquals(20, updated.size)
        assertEquals("new", updated.first())
        assertEquals("emoji-19", updated.last())
    }
}
