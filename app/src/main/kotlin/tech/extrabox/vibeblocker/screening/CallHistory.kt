package tech.extrabox.vibeblocker.screening

import java.time.Duration
import java.time.Instant

internal enum class CallKind {
    ANSWERED,
    MISSED,
    DECLINED,
    BLOCKED,
    OUTGOING,
}

/**
 * One call on the main screen. [number] is in `+27…` form where it can be, or null when withheld.
 * [screening] is what VibeBlocker did with the call, or null when it let it through.
 */
internal data class HistoryCall(
    val time: Instant,
    val number: String?,
    val name: String?,
    val kind: CallKind,
    val screening: LogEntry? = null,
) {
    val verdict: Verdict
        get() = screening?.verdict ?: Verdict.LET_THROUGH
}

/**
 * The phone's own [calls] with VibeBlocker's verdicts from [screened] filled in, newest first.
 * Android notes a call and VibeBlocker screens it moments apart, so each verdict goes to the
 * nearest call in time from the same caller. Verdicts without a call are listed too, so no block
 * ever goes missing.
 */
internal fun callHistory(calls: List<HistoryCall>, screened: List<LogEntry>): List<HistoryCall> {
    val incoming = calls.indices
        .filter { calls[it].kind != CallKind.OUTGOING }
        .groupBy { callerKey(calls[it].number) }
    val verdicts = mutableMapOf<Int, LogEntry>()
    val withoutCall = mutableListOf<HistoryCall>()
    for (entry in screened) {
        val nearest = incoming[callerKey(entry.number)].orEmpty()
            .filter { it !in verdicts && gap(entry, calls[it]) <= MAX_GAP }
            .minByOrNull { gap(entry, calls[it]) }
        when (nearest) {
            null -> withoutCall += HistoryCall(
                time = entry.time,
                number = entry.number,
                name = null,
                kind = CallKind.BLOCKED,
                screening = entry,
            )
            else -> verdicts[nearest] = entry
        }
    }
    val withVerdicts = calls.mapIndexed { index, call -> call.copy(screening = verdicts[index]) }
    return (withVerdicts + withoutCall).sortedByDescending { it.time }
}

private val MAX_GAP = Duration.ofSeconds(30)
private const val KEY_DIGITS = 7

// The last digits are the same however the number was written: 082… or +2782….
private fun callerKey(number: String?): String? {
    return number?.filter { it.isDigit() }?.takeLast(KEY_DIGITS)
}

private fun gap(entry: LogEntry, call: HistoryCall): Duration {
    return Duration.between(entry.time, call.time).abs()
}
