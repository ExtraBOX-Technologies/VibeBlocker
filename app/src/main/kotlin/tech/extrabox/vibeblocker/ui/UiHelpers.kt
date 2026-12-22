package tech.extrabox.vibeblocker.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import tech.extrabox.vibeblocker.R
import tech.extrabox.vibeblocker.list.Action

internal fun copyNumber(context: Context, number: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java)
    clipboard.setPrimaryClip(ClipData.newPlainText(number, number))
    Toast.makeText(context, R.string.copied, Toast.LENGTH_SHORT).show()
}

internal fun formatTime(instant: Instant): String {
    return DateTimeFormatter
        .ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
        .withZone(ZoneId.systemDefault())
        .format(instant)
}

internal fun formatDay(instant: Instant): String {
    return DateTimeFormatter
        .ofLocalizedDate(FormatStyle.MEDIUM)
        .withZone(ZoneId.systemDefault())
        .format(instant)
}

internal fun formatClock(instant: Instant): String {
    return DateTimeFormatter
        .ofLocalizedTime(FormatStyle.SHORT)
        .withZone(ZoneId.systemDefault())
        .format(instant)
}

internal fun actionLabel(context: Context, action: Action): String {
    val label = when (action) {
        Action.REJECT -> R.string.action_reject
        Action.SILENCE -> R.string.action_silence
        Action.ALLOW -> R.string.action_allow
    }
    return context.getString(label)
}
