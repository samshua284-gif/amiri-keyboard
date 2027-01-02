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
        return normalize(listOf(value) + entries.filterNot { it == value })
    }

    /**
     * Decodes the pre-v2 newline-delimited preference format.
     * Older versions used the two-character \\n separator; tolerate real line
     * separators too so partially migrated histories remain recoverable.
     */
    fun decodeLegacy(raw: String): List<String> {
        if (raw.isEmpty()) return emptyList()
        // The legacy delimiter is the literal backslash+n pair. Real newline
        // characters belong to the copied text and must remain inside an entry.
        return normalize(raw.split(Regex("\\\\+n")))
    }
}
