package tech.extrabox.vibeblocker.screening

import org.junit.Assert.assertEquals
import org.junit.Test
import tech.extrabox.vibeblocker.list.Rules

class DecisionTest {

    private val rules = Rules.fromLines(
        listOf(
            "2026-12-01T08:00:00Z\treject\t+27000000001\tme\tSpam",
            "2026-12-01T08:00:00Z\tsilence\t+270009*\tme\tRange",
            "2026-12-01T08:00:00Z\tallow\t+27000900001\tme\tThe dentist",
            "2026-12-01T08:00:00Z\treject\t+27112\tme\tShould never apply",
        ),
    )
    private val contacts = setOf("+27000000077")

    private fun verdictFor(
        number: String?,
        silenceUnknownCallers: Boolean = false,
        isEmergency: Boolean = false,
        screeningOn: Boolean = true,
    ): Verdict {
        return decide(
            screeningOn = screeningOn,
            number = number,
            isWithheld = number == null,
            isEmergency = isEmergency,
            rules = rules,
            silenceUnknownCallers = silenceUnknownCallers,
            isContact = { number in contacts },
        ).verdict
    }

    @Test
    fun rejectsAListedNumber() {
        assertEquals(Verdict.REJECT, verdictFor("+27000000001"))
    }

    @Test
    fun silencesANumberInAListedRange() {
        assertEquals(Verdict.SILENCE, verdictFor("+27000912345"))
    }

    @Test
    fun letsThroughAnAllowedNumberInsideARange() {
        assertEquals(Verdict.LET_THROUGH, verdictFor("+27000900001"))
        assertEquals(Verdict.LET_THROUGH, verdictFor("+27000900001", silenceUnknownCallers = true))
    }

    @Test
    fun letsUnknownCallersThroughWhileTheSwitchIsOff() {
        assertEquals(Verdict.LET_THROUGH, verdictFor("+27000000099"))
        assertEquals(Verdict.LET_THROUGH, verdictFor(null))
    }

    @Test
    fun silencesUnknownAndWithheldCallersWhileTheSwitchIsOn() {
        assertEquals(Verdict.SILENCE, verdictFor("+27000000099", silenceUnknownCallers = true))
        assertEquals(Verdict.SILENCE, verdictFor(null, silenceUnknownCallers = true))
    }

    @Test
    fun letsEveryCallThroughWhileScreeningIsOff() {
        assertEquals(Verdict.LET_THROUGH, verdictFor("+27000000001", screeningOn = false))
        assertEquals(Verdict.LET_THROUGH, verdictFor("+27000912345", screeningOn = false))
        assertEquals(
            Verdict.LET_THROUGH,
            verdictFor("+27000000099", silenceUnknownCallers = true, screeningOn = false),
        )
        assertEquals(
            Verdict.LET_THROUGH,
            verdictFor(null, silenceUnknownCallers = true, screeningOn = false),
        )
    }

    @Test
    fun neverSilencesAContactForBeingUnknown() {
        assertEquals(Verdict.LET_THROUGH, verdictFor("+27000000077", silenceUnknownCallers = true))
    }

    @Test
    fun asksContactsAboutACallerWhoseNumberCannotBeRead() {
        fun verdict(isContact: Boolean): Verdict {
            return decide(
                screeningOn = true,
                number = null,
                isWithheld = false,
                isEmergency = false,
                rules = rules,
                silenceUnknownCallers = true,
                isContact = { isContact },
            ).verdict
        }

        assertEquals(Verdict.LET_THROUGH, verdict(isContact = true))
        assertEquals(Verdict.SILENCE, verdict(isContact = false))
    }

    @Test
    fun neverTouchesAnEmergencyNumberEvenIfListed() {
        assertEquals(Verdict.LET_THROUGH, verdictFor("+27112", isEmergency = true))
        assertEquals(
            Verdict.LET_THROUGH,
            verdictFor("+27000000001", silenceUnknownCallers = true, isEmergency = true),
        )
    }

    @Test
    fun saysWhichLineDecided() {
        val decision = decide(
            screeningOn = true,
            number = "+27000912345",
            isWithheld = false,
            isEmergency = false,
            rules = rules,
            silenceUnknownCallers = false,
            isContact = { false },
        )

        assertEquals(Reason.LISTED, decision.reason)
        assertEquals("+270009*", decision.entry?.target)
    }
}
