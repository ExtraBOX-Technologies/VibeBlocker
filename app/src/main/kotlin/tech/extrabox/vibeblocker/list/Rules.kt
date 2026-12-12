package tech.extrabox.vibeblocker.list

/**
 * The list as it stands: for each number or range, only its latest line counts.
 */
internal class Rules(entries: Iterable<ListEntry>) {

    private val latestByTarget: Map<String, ListEntry> = entries
        .groupBy { it.target }
        .mapValues { (_, sameTarget) -> sameTarget.maxWith(NEWER_LAST) }

    val size: Int
        get() = latestByTarget.size

    fun latest(): List<ListEntry> {
        return latestByTarget.values.sortedWith(NEWER_LAST).reversed()
    }

    fun exact(number: String): ListEntry? {
        return latestByTarget[number]
    }

    /**
     * The entry that decides a call from [number] (in `+27…` form): its own line if it has one,
     * otherwise the longest range it falls in. An exact line wins even when it is `allow`, which
     * is how one genuine caller is let through inside a silenced range.
     */
    fun match(number: String): ListEntry? {
        return latestByTarget[number] ?: longestRange(number)
    }

    private fun longestRange(number: String): ListEntry? {
        return (number.length downTo 1)
            .asSequence()
            .mapNotNull { length -> latestByTarget[number.take(length) + ListEntry.RANGE_MARK] }
            .firstOrNull()
    }

    companion object {
        // On equal dates the gentler action wins, so a tie can never block a call that was
        // allowed; the whole line settles the rest, so every copy of the list picks the same one.
        private val GENTLER_LAST = listOf(Action.REJECT, Action.SILENCE, Action.ALLOW)
        private val NEWER_LAST = compareBy<ListEntry>(
            { it.date },
            { GENTLER_LAST.indexOf(it.action) },
            { it.toLine() },
        )

        fun fromLines(lines: Iterable<String>): Rules {
            return Rules(entries = lines.mapNotNull(ListEntry::parse))
        }
    }
}
