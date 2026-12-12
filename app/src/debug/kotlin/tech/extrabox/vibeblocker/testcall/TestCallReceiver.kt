package tech.extrabox.vibeblocker.testcall

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.telecom.PhoneAccount
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.util.Log
import tech.extrabox.vibeblocker.R

/**
 * Rings this phone on the test line, from the number in the `number` extra or, without one, from
 * a withheld number:
 *
 * `adb shell am broadcast -n tech.extrabox.vibeblocker.dev/tech.extrabox.vibeblocker.testcall.TestCallReceiver --es number +27…`
 *
 * Android keeps a new line switched off until it is switched on once over USB; the log says how.
 */
class TestCallReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val telecomManager = context.getSystemService(TelecomManager::class.java)
        val handle = PhoneAccountHandle(
            ComponentName(context, TestCallService::class.java),
            LINE_ID,
        )
        val line = PhoneAccount.builder(handle, context.getString(R.string.test_line))
            .setCapabilities(PhoneAccount.CAPABILITY_CALL_PROVIDER)
            .addSupportedUriScheme(PhoneAccount.SCHEME_TEL)
            .build()
        telecomManager.registerPhoneAccount(line)
        val number = intent.getStringExtra(EXTRA_NUMBER)
        val extras = Bundle()
        if (number != null) {
            val address = Uri.fromParts(PhoneAccount.SCHEME_TEL, number, null)
            extras.putParcelable(TelecomManager.EXTRA_INCOMING_CALL_ADDRESS, address)
        }
        // Asking whether the line is on needs a phone-numbers permission on newer Android, so ring
        // and let Telecom refuse a line that is still off.
        try {
            telecomManager.addNewIncomingCall(handle, extras)
            Log.i(TAG, "Ringing")
        } catch (exception: SecurityException) {
            val component = handle.componentName.flattenToString()
            Log.w(TAG, "Line is off: adb shell telecom set-phone-account-enabled $component $LINE_ID 0")
        }
    }

    private companion object {
        const val EXTRA_NUMBER = "number"
        const val LINE_ID = "test-line"
    }
}

internal const val TAG = "VibeBlockerTestLine"
