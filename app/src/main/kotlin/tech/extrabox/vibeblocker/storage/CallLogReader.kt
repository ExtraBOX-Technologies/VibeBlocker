package tech.extrabox.vibeblocker.storage

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.provider.CallLog.Calls
import java.time.Instant
import tech.extrabox.vibeblocker.screening.CallKind
import tech.extrabox.vibeblocker.screening.HistoryCall
import tech.extrabox.vibeblocker.screening.PhoneNumbers

/** Reads Android's own call log, which the Phone app shows too. Never writes to it. */
internal class CallLogReader(
    private val context: Context,
    private val phoneNumbers: PhoneNumbers,
) {

    fun isAllowed(): Boolean {
        val permission = context.checkSelfPermission(Manifest.permission.READ_CALL_LOG)
        return permission == PackageManager.PERMISSION_GRANTED
    }

    /** Every call the phone remembers, or none without the permission. */
    fun calls(): List<HistoryCall> {
        val cursor = when {
            isAllowed() -> context.contentResolver.query(
                Calls.CONTENT_URI,
                COLUMNS,
                null,
                null,
                "${Calls.DATE} DESC",
            )
            else -> null
        }
        return cursor?.use { rows ->
            generateSequence { rows.takeIf { it.moveToNext() } }.mapNotNull(::readCall).toList()
        }.orEmpty()
    }

    private fun readCall(row: Cursor): HistoryCall? {
        val kind = when (row.getInt(TYPE)) {
            Calls.INCOMING_TYPE, Calls.ANSWERED_EXTERNALLY_TYPE -> CallKind.ANSWERED
            Calls.MISSED_TYPE -> CallKind.MISSED
            Calls.REJECTED_TYPE -> CallKind.DECLINED
            Calls.BLOCKED_TYPE -> CallKind.BLOCKED
            Calls.OUTGOING_TYPE -> CallKind.OUTGOING
            else -> null
        }
        val number = row.getString(NUMBER)
            ?.takeIf { it.isNotBlank() && row.getInt(PRESENTATION) == Calls.PRESENTATION_ALLOWED }
            ?.let { raw ->
                phoneNumbers.normalizeLogged(raw = raw, country = row.getString(COUNTRY)) ?: raw
            }
        return kind?.let {
            HistoryCall(
                time = Instant.ofEpochMilli(row.getLong(DATE)),
                number = number,
                name = row.getString(NAME)?.takeIf { it.isNotBlank() },
                kind = it,
            )
        }
    }

    companion object {
        private val COLUMNS = arrayOf(
            Calls.DATE,
            Calls.TYPE,
            Calls.NUMBER,
            Calls.NUMBER_PRESENTATION,
            Calls.COUNTRY_ISO,
            Calls.CACHED_NAME,
        )
        private const val DATE = 0
        private const val TYPE = 1
        private const val NUMBER = 2
        private const val PRESENTATION = 3
        private const val COUNTRY = 4
        private const val NAME = 5
    }
}
