package tech.extrabox.vibeblocker.ui

import android.content.Context
import tech.extrabox.vibeblocker.R
import tech.extrabox.vibeblocker.screening.LogEntry
import tech.extrabox.vibeblocker.screening.Reason
import tech.extrabox.vibeblocker.screening.Verdict

// A blocked call reads the same in the log and in its notification.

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
