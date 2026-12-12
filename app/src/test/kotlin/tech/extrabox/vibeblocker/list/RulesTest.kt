package tech.extrabox.vibeblocker.list

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RulesTest {

    @Test
    fun aListedNumberMatchesExactly() {
        val rules = Rules.fromLines(listOf("2026-12-01T08:00:00Z\treject\t+27000000001\tme\tSpam"))

        assertEquals(Action.REJECT, rules.match("+27000000001")?.action)
        assertNull(rules.match("+27000000002"))
        assertNull(rules.match("+2700000000"))
    }

    @Test
    fun theLatestLineForANumberWinsWhateverOrderTheLinesAreIn() {
        val lines = listOf(
            "2026-12-03T08:00:00Z\tsilence\t+27000000001\tme\tLater",
            "2026-12-01T08:00:00Z\treject\t+27000000001\tme\tEarlier",
        )

        assertEquals("Later", Rules.fromLines(lines).match("+27000000001")?.description)
        assertEquals("Later", Rules.fromLines(lines.reversed()).match("+27000000001")?.description)
    }

    @Test
    fun allowUndoesAnEarlierBlock() {
        val rules = Rules.fromLines(
            listOf(
                "2026-12-01T08:00:00Z\treject\t+27000000001\tme\tSpam",
                "2026-12-02T08:00:00Z\tallow\t+27000000001\tme\tWrong block",
            ),
        )

        assertEquals(Action.ALLOW, rules.match("+27000000001")?.action)
    }

    @Test
    fun aTieOnTheSameSecondIsSettledTheSameWayEveryTime() {
        val lines = listOf(
            "2026-12-01T08:00:00Z\treject\t+27000000001\tme\tA",
            "2026-12-01T08:00:00Z\tsilence\t+27000000001\tme\tB",
        )

        val oneWay = Rules.fromLines(lines).match("+27000000001")
        val otherWay = Rules.fromLines(lines.reversed()).match("+27000000001")

        assertEquals(oneWay, otherWay)
    }

    @Test
    fun onTheSameSecondTheGentlerActionWins() {
        val lines = listOf(
            "2026-12-01T08:00:00Z\treject\t+27000000001\tme\tZ",
            "2026-12-01T08:00:00Z\tsilence\t+27000000001\tme\tY",
            "2026-12-01T08:00:00Z\tallow\t+27000000001\tme\tA",
        )

        assertEquals(Action.ALLOW, Rules.fromLines(lines).match("+27000000001")?.action)
        assertEquals(
            Action.SILENCE,
            Rules.fromLines(lines.take(2)).match("+27000000001")?.action,
        )
    }

    @Test
    fun aRangeMatchesNumbersThatStartWithIt() {
        val rules = Rules.fromLines(listOf("2026-12-01T08:00:00Z\tsilence\t+270000*\tme\tRange"))

        assertEquals(Action.SILENCE, rules.match("+27000012345")?.action)
        assertNull(rules.match("+27000112345"))
    }

    @Test
    fun anExactLineBeatsARangeSoOneCallerCanBeLetThrough() {
        val rules = Rules.fromLines(
            listOf(
                "2026-12-02T08:00:00Z\tsilence\t+270000*\tme\tRange",
                "2026-12-01T08:00:00Z\tallow\t+27000012345\tme\tThe dentist",
            ),
        )

        assertEquals(Action.ALLOW, rules.match("+27000012345")?.action)
        assertEquals(Action.SILENCE, rules.match("+27000012346")?.action)
    }

    @Test
    fun theLongestRangeWins() {
        val rules = Rules.fromLines(
            listOf(
                "2026-12-01T08:00:00Z\tsilence\t+2700*\tme\tWide",
                "2026-12-01T08:00:00Z\treject\t+270000*\tme\tNarrow",
            ),
        )

        assertEquals("Narrow", rules.match("+27000012345")?.description)
        assertEquals("Wide", rules.match("+27001112345")?.description)
    }

    @Test
    fun allowingARangeLiftsIt() {
        val rules = Rules.fromLines(
            listOf(
                "2026-12-01T08:00:00Z\tsilence\t+270000*\tme\tRange",
                "2026-12-02T08:00:00Z\tallow\t+270000*\tme\tToo wide",
            ),
        )

        assertEquals(Action.ALLOW, rules.match("+27000012345")?.action)
    }

    @Test
    fun linesItCannotReadAreIgnored() {
        val rules = Rules.fromLines(
            listOf(
                LIST_HEADER,
                "2027-01-01T00:00:00Z\tfuture-action\t+27000000001\tme\tFrom a newer version",
                "2026-12-01T08:00:00Z\treject\t+27000000001\tme\tSpam",
            ),
        )

        assertEquals(Action.REJECT, rules.match("+27000000001")?.action)
        assertEquals(1, rules.size)
    }

    @Test
    fun latestListsOneEntryPerTargetNewestFirst() {
        val rules = Rules.fromLines(
            listOf(
                "2026-12-01T08:00:00Z\treject\t+27000000001\tme\tOld",
                "2026-12-02T08:00:00Z\treject\t+27000000002\tme\tMiddle",
                "2026-12-03T08:00:00Z\tsilence\t+27000000001\tme\tNew",
            ),
        )

        assertEquals(listOf("New", "Middle"), rules.latest().map { it.description })
    }
}
