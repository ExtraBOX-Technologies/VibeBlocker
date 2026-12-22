package tech.extrabox.vibeblocker.screening

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Test

class CallHistoryTest {

    private val noon = Instant.parse("2026-12-11T12:00:00Z")

    @Test
    fun marksOnlyTheCallThatWasBlocked() {
        val blocked = call(time = noon, kind = CallKind.BLOCKED)
        val earlier = call(time = noon.minusSeconds(3600), kind = CallKind.MISSED)
        val entry = entry(time = noon.plusSeconds(2))

        val history = callHistory(calls = listOf(blocked, earlier), screened = listOf(entry))

        assertEquals(listOf(blocked.copy(screening = entry), earlier), history)
    }

    @Test
    fun pairsEachOfTwoQuickCallsWithItsOwnVerdict() {
        val second = call(time = noon.plusSeconds(12), kind = CallKind.BLOCKED)
        val first = call(time = noon, kind = CallKind.BLOCKED)
        val firstEntry = entry(time = noon.plusSeconds(1))
        val secondEntry = entry(time = noon.plusSeconds(13))

        val history = callHistory(
            calls = listOf(second, first),
            screened = listOf(secondEntry, firstEntry),
        )

        assertEquals(listOf(secondEntry, firstEntry), history.map { it.screening })
    }

    @Test
    fun leavesACallThatRangSoonAfterABlockUnmarked() {
        val rang = call(time = noon.plusSeconds(20), kind = CallKind.MISSED)
        val blocked = call(time = noon, kind = CallKind.BLOCKED)
        val entry = entry(time = noon.plusSeconds(1))

        val history = callHistory(calls = listOf(rang, blocked), screened = listOf(entry))

        assertEquals(listOf(rang, blocked.copy(screening = entry)), history)
    }

    @Test
    fun pairsANumberWrittenTheLocalWay() {
        val missed = call(time = noon, kind = CallKind.MISSED, number = "0000000001")
        val entry = entry(time = noon, verdict = Verdict.SILENCE)

        val history = callHistory(calls = listOf(missed), screened = listOf(entry))

        assertEquals(listOf(missed.copy(screening = entry)), history)
    }

    @Test
    fun pairsWithheldCallersByTime() {
        val missed = call(time = noon, kind = CallKind.MISSED, number = null)
        val entry = entry(time = noon, number = null, verdict = Verdict.SILENCE)

        val history = callHistory(calls = listOf(missed), screened = listOf(entry))

        assertEquals(listOf(missed.copy(screening = entry)), history)
    }

    @Test
    fun neverMarksAnOutgoingCall() {
        val outgoing = call(time = noon.plusSeconds(10), kind = CallKind.OUTGOING)
        val entry = entry(time = noon)

        val history = callHistory(calls = listOf(outgoing), screened = listOf(entry))

        assertEquals(listOf(null, entry), history.map { it.screening })
    }

    @Test
    fun listsBlockedCallsThePhoneNoLongerRemembers() {
        val answered = call(time = noon, kind = CallKind.ANSWERED, number = "+27000000002")
        val old = entry(time = noon.minusSeconds(86_400))

        val history = callHistory(calls = listOf(answered), screened = listOf(old))

        assertEquals(listOf(Verdict.LET_THROUGH, Verdict.REJECT), history.map { it.verdict })
        assertEquals(old.number, history.last().number)
    }

    private fun call(
        time: Instant,
        kind: CallKind,
        number: String? = "+27000000001",
    ): HistoryCall {
        return HistoryCall(time = time, number = number, name = null, kind = kind)
    }

    private fun entry(
        time: Instant,
        number: String? = "+27000000001",
        verdict: Verdict = Verdict.REJECT,
    ): LogEntry {
        return LogEntry(
            time = time,
            verdict = verdict,
            reason = Reason.LISTED,
            number = number,
            matchedTarget = number,
            description = "",
        )
    }
}
