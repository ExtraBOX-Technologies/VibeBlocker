package tech.extrabox.vibeblocker.list

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ListEntryTest {

    @Test
    fun readsAFullLine() {
        val entry = ListEntry.parse("2026-12-11T14:03:22Z\treject\t+27000000001\tme\tSolar sales, same script")

        assertEquals(
            ListEntry(
                date = Instant.parse("2026-12-11T14:03:22Z"),
                action = Action.REJECT,
                target = "+27000000001",
                reporter = "me",
                description = "Solar sales, same script",
            ),
            entry,
        )
    }

    @Test
    fun writesTheSameLineItRead() {
        val line = "2026-12-11T14:05:00Z\tsilence\t+270000*\tme\tCall centre range"

        assertEquals(line, ListEntry.parse(line)?.toLine())
    }

    @Test
    fun keepsTabsInADescriptionAsPartOfIt() {
        val entry = ListEntry.parse("2026-12-11T14:03:22Z\treject\t+27000000001\tme\tTwo\tparts")

        assertEquals("Two\tparts", entry?.description)
    }

    @Test
    fun toleratesAMissingReporterAndDescriptionAndWindowsLineEnds() {
        val entry = ListEntry.parse("2026-12-11T14:03:22Z\tallow\t+27000000001\r")

        assertEquals(Action.ALLOW, entry?.action)
        assertEquals("", entry?.reporter)
        assertEquals("", entry?.description)
    }

    @Test
    fun acceptsADateWithoutATime() {
        val entry = ListEntry.parse("2026-12-11\treject\t+27000000001\tme\t")

        assertEquals(Instant.parse("2026-12-11T00:00:00Z"), entry?.date)
    }

    @Test
    fun skipsLinesItCannotRead() {
        val unreadable = listOf(
            "",
            "   ",
            "# a comment",
            "+27000000001",
            "yesterday\treject\t+27000000001\tme\t",
            "2026-12-11T14:03:22Z\tblock\t+27000000001\tme\t",
            "2026-12-11T14:03:22Z\treject\t0000000001\tme\t",
            "2026-12-11T14:03:22Z\treject\t+27*0001\tme\t",
        )

        unreadable.forEach { line -> assertNull(line, ListEntry.parse(line)) }
    }

    @Test
    fun writingFlattensLineBreaksAndTabsSoOneEntryStaysOneLine() {
        val entry = ListEntry(
            date = Instant.parse("2026-12-11T14:03:22.789Z"),
            action = Action.REJECT,
            target = "+27000000001",
            reporter = "me",
            description = "first line\nsecond\tpart",
        )

        assertEquals("2026-12-11T14:03:22Z\treject\t+27000000001\tme\tfirst line second part", entry.toLine())
    }

    @Test
    fun aRangeIsAPrefixEndingInAStar() {
        assertTrue(ListEntry.isValidTarget("+270000*"))
        assertTrue(ListEntry.isValidTarget("+27000000001"))
        assertFalse(ListEntry.isValidTarget("+2*"))
        assertFalse(ListEntry.isValidTarget("*"))
        assertFalse(ListEntry.isValidTarget("270000*"))
    }
}
