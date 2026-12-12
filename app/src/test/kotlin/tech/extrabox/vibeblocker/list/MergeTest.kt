package tech.extrabox.vibeblocker.list

import org.junit.Assert.assertEquals
import org.junit.Test

class MergeTest {

    private val profileA = listOf(
        LIST_HEADER,
        "2026-12-01T08:00:00Z\treject\t+27000000001\tme\tFirst",
        "2026-12-03T08:00:00Z\tsilence\t+270000*\tme\tRange",
    )
    private val profileB = listOf(
        LIST_HEADER,
        "2026-12-01T08:00:00Z\treject\t+27000000001\tme\tFirst",
        "2026-12-02T08:00:00Z\treject\t+27000000002\tme\tSecond",
        "2026-12-04T08:00:00Z\tallow\t+27000000001\tme\tWrong block",
    )

    @Test
    fun keepsEveryLineOnceInTimeOrder() {
        assertEquals(
            listOf(
                LIST_HEADER,
                "2026-12-01T08:00:00Z\treject\t+27000000001\tme\tFirst",
                "2026-12-02T08:00:00Z\treject\t+27000000002\tme\tSecond",
                "2026-12-03T08:00:00Z\tsilence\t+270000*\tme\tRange",
                "2026-12-04T08:00:00Z\tallow\t+27000000001\tme\tWrong block",
            ),
            mergeLines(profileA, profileB),
        )
    }

    @Test
    fun givesTheSameFileWhicheverSideMergesFirst() {
        assertEquals(mergeLines(profileA, profileB), mergeLines(profileB, profileA))
    }

    @Test
    fun mergingAgainChangesNothing() {
        val merged = mergeLines(profileA, profileB)

        assertEquals(merged, mergeLines(merged, profileA))
    }

    @Test
    fun theLatestLineStillWinsAfterAMerge() {
        val rules = Rules.fromLines(mergeLines(profileA, profileB))

        assertEquals(Action.ALLOW, rules.match("+27000000001")?.action)
    }

    @Test
    fun dropsBlankLinesCommentsAndWindowsLineEnds() {
        val merged = mergeLines(
            listOf("# hand-written note", "", "2026-12-01T08:00:00Z\treject\t+27000000001\tme\tFirst\r"),
            profileA,
        )

        assertEquals(profileA, merged)
    }

    @Test
    fun ignoresAByteOrderMarkAtTheStartOfAFile() {
        val line = "2026-12-01T08:00:00Z\treject\t+27000000001\tme\tFirst"

        assertEquals(listOf(LIST_HEADER, line), mergeLines(listOf("\uFEFF$LIST_HEADER", line)))
        assertEquals(listOf(LIST_HEADER, line), mergeLines(listOf("\uFEFF$line")))
        assertEquals(Action.REJECT, ListEntry.parse("\uFEFF$line")?.action)
    }

    @Test
    fun appendingToAFileWithoutAFinalLineBreakStartsANewLine() {
        assertEquals("\nline\n", textToAppend(existingText = "earlier", lines = listOf("line")))
        assertEquals("line\n", textToAppend(existingText = "earlier\n", lines = listOf("line")))
        assertEquals("$LIST_HEADER\nline\n", textToAppend(existingText = "", lines = listOf("line")))
    }
}
