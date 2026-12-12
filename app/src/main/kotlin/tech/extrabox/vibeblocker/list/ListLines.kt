package tech.extrabox.vibeblocker.list

internal const val LIST_HEADER =
    "# VibeBlocker list v1: date, action, number, reporter, description"

internal const val BYTE_ORDER_MARK = "\uFEFF"

internal fun isDataLine(line: String): Boolean {
    val text = line.removePrefix(BYTE_ORDER_MARK)
    return text.isNotBlank() && !text.startsWith("#")
}

/**
 * Every data line from every source, once each, sorted. Lines start with a fixed-width UTC date, so
 * sorting puts them in time order, and the result is the same whatever order the sources come in:
 * two copies of the list always merge to the same file. Comments other than the header are dropped.
 */
internal fun mergeLines(vararg sources: List<String>): List<String> {
    val dataLines = sources
        .asSequence()
        .flatten()
        .map { it.removePrefix(BYTE_ORDER_MARK).trimEnd('\r') }
        .filter(::isDataLine)
        .toSortedSet()
    return listOf(LIST_HEADER) + dataLines
}

/**
 * The text to append to a file that already holds [existingText] so that it gains [lines]: a header
 * if the file is new, and a line break first if a hand edit left the last line unterminated.
 */
internal fun textToAppend(existingText: String, lines: List<String>): String {
    val lead = when {
        existingText.isEmpty() -> LIST_HEADER + "\n"
        !existingText.endsWith("\n") -> "\n"
        else -> ""
    }
    return lead + lines.joinToString(separator = "") { "$it\n" }
}
