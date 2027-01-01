package com.amiri.keyboard

/**
 * Keeps clipboard history bounded and deterministic before it is persisted or displayed.
 * Entries remain local to the device; this policy performs no I/O.
 */
internal object ClipboardHistoryPolicy {
    const val MAX_ENTRIES = 20
    const val MAX_ENTRY_LENGTH = 10_000

    fun normalize(entries: Iterable<String>): List<String> {
        val unique = LinkedHashSet<String>(MAX_ENTRIES)
        for (entry in entries) {
            if (entry.isBlank() || entry.length > MAX_ENTRY_LENGTH) continue
            unique.add(entry)
            if (unique.size == MAX_ENTRIES) break
        }
        return unique.toList()
    }

    fun add(entries: Iterable<String>, value: String): List<String> {
        if (value.isBlank() || value.length > MAX_ENTRY_LENGTH) return normalize(entries)
        return normalize(sequenceOf(value) + entries.filterNot { it == value })
    }
}
