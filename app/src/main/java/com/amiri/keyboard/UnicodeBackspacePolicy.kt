package com.amiri.keyboard

/** UTF-16 fallback sizing for deleting one Unicode code point before the cursor. */
internal object UnicodeBackspacePolicy {
    fun utf16UnitsToDelete(beforeCursor: String): Int {
        if (beforeCursor.isEmpty()) return 0
        val lastIndex = beforeCursor.lastIndex
        return if (
            lastIndex > 0 &&
            Character.isLowSurrogate(beforeCursor[lastIndex]) &&
            Character.isHighSurrogate(beforeCursor[lastIndex - 1])
        ) 2 else 1
    }
}
