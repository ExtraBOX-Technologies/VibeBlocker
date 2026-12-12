package tech.extrabox.vibeblocker.screening

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.UserManager
import android.provider.ContactsContract.PhoneLookup
import android.telecom.Call
import android.telecom.CallScreeningService
import android.telecom.TelecomManager
import java.time.Instant
import tech.extrabox.vibeblocker.VibeBlockerApp

/**
 * Android asks this service about each call as it arrives, before the phone rings, and moves on
 * once it answers. The Phone app still handles everything else about the call.
 */
class BlockerScreeningService : CallScreeningService() {

    private val app: VibeBlockerApp
        get() = VibeBlockerApp.from(this)

    override fun onScreenCall(callDetails: Call.Details) {
        val decision = decideOrLetThrough(callDetails)
        respondToCall(callDetails, responseFor(decision.verdict))
        if (decision.verdict != Verdict.LET_THROUGH) {
            val entry = LogEntry(
                time = Instant.now(),
                verdict = decision.verdict,
                reason = decision.reason,
                number = callerNumber(callDetails)?.let { raw ->
                    app.phoneNumbers.normalizeIncoming(raw) ?: raw
                },
                matchedTarget = decision.entry?.target,
                description = decision.entry?.description.orEmpty(),
            )
            app.background.execute {
                app.screeningLog.record(entry)
                app.blockNotifier.notify(entry)
            }
        }
    }

    // Any failure lets the call ring: a missed block costs one spam call, a wrong block could cost
    // a call that mattered.
    private fun decideOrLetThrough(callDetails: Call.Details): Decision {
        return try {
            when (callDetails.callDirection) {
                Call.Details.DIRECTION_INCOMING -> decideIncoming(callDetails)
                else -> Decision(verdict = Verdict.LET_THROUGH, reason = Reason.NOT_INCOMING)
            }
        } catch (exception: Exception) {
            Decision(verdict = Verdict.LET_THROUGH, reason = Reason.FAILED)
        }
    }

    private fun decideIncoming(callDetails: Call.Details): Decision {
        val raw = callerNumber(callDetails)
        val number = raw?.let(app.phoneNumbers::normalizeIncoming)
        return decide(
            screeningOn = app.screeningOn,
            number = number,
            isWithheld = raw == null,
            isEmergency = raw != null && app.phoneNumbers.isEmergency(raw),
            rules = app.repository.rules(),
            silenceUnknownCallers = app.silenceUnknownCallers,
            // Contacts matches numbers its own way, so ask with the caller ID as delivered first;
            // a contact must never be silenced because this app wrote the number differently.
            isContact = { listOfNotNull(raw, number).distinct().any(::isContact) },
        )
    }

    private fun callerNumber(callDetails: Call.Details): String? {
        return callDetails.handle
            ?.takeIf { callDetails.handlePresentation == TelecomManager.PRESENTATION_ALLOWED }
            ?.schemeSpecificPart
            ?.takeIf { it.isNotBlank() }
    }

    // Contacts can't be read without the permission, nor before the first unlock after a
    // restart; then every caller counts as a contact, so the unknown-callers switch never silences
    // someone it cannot check.
    private fun isContact(number: String): Boolean {
        val unlocked = getSystemService(UserManager::class.java).isUserUnlocked
        val permission = checkSelfPermission(Manifest.permission.READ_CONTACTS)
        return !unlocked || permission != PackageManager.PERMISSION_GRANTED || hasContact(number)
    }

    private fun hasContact(number: String): Boolean {
        val lookup = Uri.withAppendedPath(
            PhoneLookup.ENTERPRISE_CONTENT_FILTER_URI,
            Uri.encode(number),
        )
        val cursor = contentResolver.query(lookup, arrayOf(PhoneLookup._ID), null, null, null)
        return cursor?.use { it.count > 0 } ?: true
    }

    private fun responseFor(verdict: Verdict): CallResponse {
        val builder = CallResponse.Builder()
        when (verdict) {
            Verdict.REJECT -> builder
                .setDisallowCall(true)
                .setRejectCall(true)
                .setSkipNotification(true)
            Verdict.SILENCE -> builder.setSilenceCall(true)
            Verdict.LET_THROUGH -> builder
        }
        return builder.build()
    }
}
