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

        // Regional indicators pair from the start of each consecutive run.
        // An odd run leaves its final indicator as a standalone cluster.
        if (last in 0x1F1E6..0x1F1FF) {
            var count = 1
            var cursor = start
            while (cursor > 0) {
                val (previous, previousStart) = codePointBefore(cursor)
                if (previous !in 0x1F1E6..0x1F1FF) break
                count++
                cursor = previousStart
            }
            if (count % 2 == 0 && start > 0) {
                val (_, previousStart) = codePointBefore(start)
                start = previousStart
            }
        }

        // A ZWJ joins the preceding base and its trailing extenders to this cluster.
        // Consume extenders before stepping over the base: in sequences such as
        // woman + skin tone + ZWJ + rocket, those extenders sit immediately before
        // the joiner and must not be mistaken for the base character.
        while (start > 0) {
            val (joiner, joinerStart) = codePointBefore(start)
            if (joiner != 0x200D) break
            start = joinerStart
            consumeExtenders()
            if (start == 0) break
            val (_, baseStart) = codePointBefore(start)
            start = baseStart
        }

        // CRLF is one grapheme cluster.
        if (last == 0x000A && start > 0) {
            val (previous, previousStart) = codePointBefore(start)
            if (previous == 0x000D) start = previousStart
        }

        return beforeCursor.length - start
    }
}
