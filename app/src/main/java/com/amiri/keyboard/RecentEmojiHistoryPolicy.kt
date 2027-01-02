package com.amiri.keyboard

/**
 * Bounds and orders recently used emoji without performing persistence or I/O.
 * The service stores the resulting values locally on the device.
 */
internal object RecentEmojiHistoryPolicy {
    const val MAX_ENTRIES = 20

    fun normalize(entries: Iterable<String>): List<String> {
        val unique = LinkedHashSet<String>(MAX_ENTRIES)
        for (entry in entries) {
            if (entry.isBlank()) continue
            unique.add(entry)
            if (unique.size == MAX_ENTRIES) break
        }
        return unique.toList()
    }

    fun add(entries: Iterable<String>, emoji: String): List<String> {
        if (emoji.isBlank()) return normalize(entries)
        return normalize(listOf(emoji) + entries.filterNot { it == emoji })
    }
}
