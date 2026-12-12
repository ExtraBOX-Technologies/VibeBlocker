package tech.extrabox.vibeblocker.list

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Test

class ImportListTest {

    private val now = Instant.parse("2026-12-11T10:00:00Z")

    // Stands in for Android's number formatting: local 0… numbers become +27…
    private fun fakeNormalize(raw: String): String? {
        val digits = raw.filter { it.isDigit() }
        return when {
            raw.startsWith("+") && digits.length >= 9 -> "+$digits"
            raw.startsWith("0") && digits.length == 10 -> "+27" + digits.drop(1)
            else -> null
        }
    }

    private fun import(lines: List<String>, rules: Rules = Rules(emptyList())): ImportResult {
        return importNumbers(
            lines = lines,
            rules = rules,
            now = now,
            description = "Imported",
            normalize = ::fakeNormalize,
            isEmergency = { it in setOf("112", "10111") },
        )
    }

    @Test
    fun turnsEachNumberIntoARejectLine() {
        val result = import(listOf("\uFEFF+27000000001", "+27 00 000 0002", ""))

        assertEquals(
            listOf(
                "2026-12-11T10:00:00Z\treject\t+27000000001\tme\tImported",
                "2026-12-11T10:00:00Z\treject\t+27000000002\tme\tImported",
            ),
            result.entries.map { it.toLine() },
        )
    }

    @Test
    fun countsANumberOnceEvenInTwoForms() {
        val result = import(listOf("+27000000001", "0000000001"))

        assertEquals(1, result.entries.size)
    }

    @Test
    fun skipsNumbersThatAlreadyHaveALineSoAnAllowedNumberStaysAllowed() {
        val rules = Rules.fromLines(
            listOf(
                "2026-12-01T08:00:00Z\treject\t+27000000001\tme\tSpam",
                "2026-12-01T08:00:00Z\tallow\t+27000000002\tme\tWas allowed",
            ),
        )

        val result = import(listOf("+27000000001", "+27000000002"), rules = rules)

        assertEquals(emptyList<ListEntry>(), result.entries)
        assertEquals(2, result.alreadyListed)
        assertEquals(Action.ALLOW, rules.match("+27000000002")?.action)
    }

    @Test
    fun refusesEmergencyNumbersAndReportsWhatItCouldNotRead() {
        val result = import(listOf("112", "10111", "not a number", "# comment", "+27000000001"))

        assertEquals(listOf("+27000000001"), result.entries.map { it.target })
        assertEquals(listOf("112", "10111"), result.emergencyNumbers)
        assertEquals(listOf("not a number"), result.notNumbers)
    }
}
