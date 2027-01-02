package com.amiri.keyboard

/**
 * Finds the UTF-16 length of the extended grapheme cluster immediately before the cursor.
 *
 * This deliberately handles the sequences most commonly split by keyboard backspace:
 * combining marks, variation selectors, emoji modifiers, keycaps, regional-indicator
 * flags, emoji tag sequences, and emoji joined with ZERO WIDTH JOINER.
 */
internal object UnicodeBackspacePolicy {
    fun utf16UnitsToDelete(beforeCursor: String): Int {
        if (beforeCursor.isEmpty()) return 0

        var start = beforeCursor.length

        fun codePointBefore(index: Int): Pair<Int, Int> {
            val cp = Character.codePointBefore(beforeCursor, index)
            return cp to (index - Character.charCount(cp))
        }

        fun isExtend(codePoint: Int): Boolean {
            val type = Character.getType(codePoint)
            return type == Character.NON_SPACING_MARK.toInt() ||
                type == Character.COMBINING_SPACING_MARK.toInt() ||
                type == Character.ENCLOSING_MARK.toInt() ||
                codePoint in 0xFE00..0xFE0F ||
                codePoint in 0xE0100..0xE01EF ||
                codePoint in 0x1F3FB..0x1F3FF ||
                codePoint == 0x20E3 ||
                codePoint in 0xE0020..0xE007F
        }

        fun consumeExtenders() {
            while (start > 0) {
                val (cp, cpStart) = codePointBefore(start)
                if (!isExtend(cp)) break
                start = cpStart
            }
        }

        consumeExtenders()

        // A flag is a pair of regional indicators. For an odd-length run, the
        // final indicator is a standalone cluster under the Unicode pairing rule.
        if (start > 0) {
            val (last, lastStart) = codePointBefore(start)
            if (last in 0x1F1E6..0x1F1FF) {
                var count = 0
                var cursor = start
                while (cursor > 0) {
                    val (cp, cpStart) = codePointBefore(cursor)
                    if (cp !in 0x1F1E6..0x1F1FF) break
                    count++
                    cursor = cpStart
                }
                start = if (count % 2 == 0) lastStart.let {
                    val (_, pairStart) = codePointBefore(it)
                    pairStart
                } else lastStart
                return beforeCursor.length - start
            }
        }

        // Include each preceding base and its extenders across ZWJ boundaries.
        while (start > 0) {
            val (preceding, precedingStart) = codePointBefore(start)
            if (preceding != 0x200D) break
            start = precedingStart
            if (start == 0) break
            val (_, baseStart) = codePointBefore(start)
            start = baseStart
            consumeExtenders()
        }

        // Treat CRLF as one grapheme cluster.
        if (start > 0) {
            val (last, lastStart) = codePointBefore(start)
            if (last == 0x000A && lastStart > 0 && beforeCursor[lastStart - 1] == '\r') {
                start = lastStart - 1
            }
        }

        return beforeCursor.length - start
    }
}
