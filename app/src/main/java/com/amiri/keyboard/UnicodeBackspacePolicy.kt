package com.amiri.keyboard

/**
 * UTF-16 length of the extended grapheme cluster immediately before the cursor.
 * Covers combining marks, variation selectors, emoji modifiers, keycaps, flags,
 * emoji tag characters, and ZWJ-linked emoji sequences.
 */
internal object UnicodeBackspacePolicy {
    fun hasSelection(selectedText: CharSequence?): Boolean = !selectedText.isNullOrEmpty()

    fun utf16UnitsToDelete(beforeCursor: String): Int {
        if (beforeCursor.isEmpty()) return 0

        fun codePointBefore(index: Int): Pair<Int, Int> {
            val cp = Character.codePointBefore(beforeCursor, index)
            return cp to (index - Character.charCount(cp))
        }

        fun isExtend(cp: Int): Boolean {
            val type = Character.getType(cp)
            return type == Character.NON_SPACING_MARK.toInt() ||
                type == Character.COMBINING_SPACING_MARK.toInt() ||
                type == Character.ENCLOSING_MARK.toInt() ||
                cp in 0xFE00..0xFE0F || cp in 0xE0100..0xE01EF ||
                cp in 0x1F3FB..0x1F3FF || cp == 0x20E3 ||
                cp in 0xE0020..0xE007F
        }

        var start = beforeCursor.length

        fun consumeExtenders() {
            while (start > 0) {
                val (cp, cpStart) = codePointBefore(start)
                if (!isExtend(cp)) break
                start = cpStart
            }
        }

        consumeExtenders()
        if (start == 0) return beforeCursor.length

        val (last, lastStart) = codePointBefore(start)
        start = lastStart

        // Regional indicators pair from the beginning of each consecutive run.
        if (last in 0x1F1E6..0x1F1FF && start > 0) {
            val (previous, previousStart) = codePointBefore(start)
            if (previous in 0x1F1E6..0x1F1FF) start = previousStart
        }

        // A ZWJ joins the preceding base (and its extenders) to this cluster.
        while (start > 0) {
            val (joiner, joinerStart) = codePointBefore(start)
            if (joiner != 0x200D) break
            start = joinerStart
            if (start == 0) break
            val (_, baseStart) = codePointBefore(start)
            start = baseStart
            consumeExtenders()
        }

        // CRLF is one grapheme cluster.
        if (last == 0x000A && start > 0) {
            val (previous, previousStart) = codePointBefore(start)
            if (previous == 0x000D) start = previousStart
        }

        return beforeCursor.length - start
    }
}
