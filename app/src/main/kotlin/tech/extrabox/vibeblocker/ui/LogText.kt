package tech.extrabox.vibeblocker.ui

import android.content.Context
import tech.extrabox.vibeblocker.R
import tech.extrabox.vibeblocker.list.Action
import tech.extrabox.vibeblocker.screening.CallKind
import tech.extrabox.vibeblocker.screening.HistoryCall
import tech.extrabox.vibeblocker.screening.LogEntry
import tech.extrabox.vibeblocker.screening.Reason
import tech.extrabox.vibeblocker.screening.Verdict
import tech.extrabox.vibeblocker.screening.verdictFor

/** What happened and to whom, such as "Rejected · +27…". */
internal fun logHeadline(context: Context, entry: LogEntry): String {
    val verdict = when (entry.verdict) {
        Verdict.REJECT -> context.getString(R.string.log_rejected)
        else -> context.getString(R.string.log_silenced)
    }
    val number = entry.number ?: context.getString(R.string.log_withheld)
    return context.getString(R.string.list_line, verdict, number)
}

/** Why: the list line's description and the range it matched, or that it isn't a contact. */
internal fun logReason(context: Context, entry: LogEntry): String {
    val why = when {
        entry.reason == Reason.UNKNOWN_CALLER -> context.getString(R.string.log_unknown_caller)
        entry.matchedTarget != null && entry.matchedTarget != entry.number -> {
            context.getString(R.string.log_matched, entry.matchedTarget)
        }
        else -> ""
    }
    return listOf(entry.description, why)
        .filter { it.isNotEmpty() }
        .joinToString(separator = " · ")
}

/** A call in the history, such as "Auto-blocked · +27…" or "Missed · Mum". */
internal fun callHeadline(context: Context, call: HistoryCall): String {
    val label = when (call.verdict) {
        Verdict.REJECT -> R.string.call_auto_blocked
        Verdict.SILENCE -> R.string.call_auto_silenced
        Verdict.LET_THROUGH -> when (call.kind) {
            CallKind.ANSWERED -> R.string.call_answered
            CallKind.MISSED -> R.string.call_missed
            CallKind.DECLINED -> R.string.call_declined
            CallKind.BLOCKED -> R.string.call_blocked
            CallKind.OUTGOING -> R.string.call_outgoing
        }
    }
    val caller = call.name ?: call.number ?: context.getString(R.string.log_withheld)
    return context.getString(R.string.list_line, context.getString(label), caller)
}

/**
 * When the call came and why it was blocked, and what [action] the list now holds for the number
 * if that differs from what happened then.
 */
internal fun callDetails(context: Context, call: HistoryCall, action: Action?): String {
    val blockedElsewhere = call.kind == CallKind.BLOCKED && call.screening == null
    val now = when (action?.takeIf { verdictFor(it) != call.verdict }) {
        Action.REJECT -> context.getString(R.string.now_blocked)
        Action.SILENCE -> context.getString(R.string.now_silenced)
        Action.ALLOW -> context.getString(R.string.now_allowed)
        null -> ""
    }
    val parts = listOf(
        formatTime(call.time),
        call.number?.takeIf { call.name != null }.orEmpty(),
        call.screening?.let { logReason(context, it) }.orEmpty(),
        if (blockedElsewhere) context.getString(R.string.call_blocked_elsewhere) else "",
        now,
    )
    return parts.filter { it.isNotEmpty() }.joinToString(separator = " · ")
}
