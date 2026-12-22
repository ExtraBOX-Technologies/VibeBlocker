package tech.extrabox.vibeblocker.screening

import tech.extrabox.vibeblocker.list.Action
import tech.extrabox.vibeblocker.list.ListEntry
import tech.extrabox.vibeblocker.list.Rules

internal enum class Verdict {
    LET_THROUGH,
    SILENCE,
    REJECT,
}

internal enum class Reason {
    SCREENING_OFF,
    LISTED,
    UNKNOWN_CALLER,
    NOT_LISTED,
    EMERGENCY,
    NOT_INCOMING,
    FAILED,
}

internal data class Decision(
    val verdict: Verdict,
    val reason: Reason,
    val entry: ListEntry? = null,
)

/**
 * [number] is the caller in `+27…` form, or null when withheld or not readable as a phone number
 * (a short code, say), which [isWithheld] tells apart. [isContact] is asked only when the answer
 * matters, since it costs a contacts lookup. While [screeningOn] is false, every call rings.
 */
internal fun decide(
    screeningOn: Boolean,
    number: String?,
    isWithheld: Boolean,
    isEmergency: Boolean,
    rules: Rules,
    silenceUnknownCallers: Boolean,
    isContact: () -> Boolean,
): Decision {
    val entry = number?.let(rules::match)
    return when {
        !screeningOn -> Decision(verdict = Verdict.LET_THROUGH, reason = Reason.SCREENING_OFF)
        isEmergency -> Decision(verdict = Verdict.LET_THROUGH, reason = Reason.EMERGENCY)
        entry != null -> Decision(
            verdict = verdictFor(entry.action),
            reason = Reason.LISTED,
            entry = entry,
        )
        silenceUnknownCallers && (isWithheld || !isContact()) -> Decision(
            verdict = Verdict.SILENCE,
            reason = Reason.UNKNOWN_CALLER,
        )
        else -> Decision(verdict = Verdict.LET_THROUGH, reason = Reason.NOT_LISTED)
    }
}

internal fun verdictFor(action: Action): Verdict {
    return when (action) {
        Action.REJECT -> Verdict.REJECT
        Action.SILENCE -> Verdict.SILENCE
        Action.ALLOW -> Verdict.LET_THROUGH
    }
}
