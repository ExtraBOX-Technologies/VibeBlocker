package tech.extrabox.vibeblocker.testcall

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.telecom.Connection
import android.telecom.ConnectionRequest
import android.telecom.ConnectionService
import android.telecom.DisconnectCause
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.util.Log

/** Answers Android's request for each test call with a call that rings until it ends. */
class TestCallService : ConnectionService() {

    override fun onCreateIncomingConnection(
        connectionManagerPhoneAccount: PhoneAccountHandle?,
        request: ConnectionRequest,
    ): Connection {
        val connection = TestConnection(arrivedAt = SystemClock.elapsedRealtime())
        val address = request.address
        val presentation = when (address) {
            null -> TelecomManager.PRESENTATION_RESTRICTED
            else -> TelecomManager.PRESENTATION_ALLOWED
        }
        connection.setAddress(address, presentation)
        connection.setRinging()
        return connection
    }

    override fun onCreateIncomingConnectionFailed(
        connectionManagerPhoneAccount: PhoneAccountHandle?,
        request: ConnectionRequest,
    ) {
        Log.w(TAG, "Android refused the test call")
    }
}

/**
 * Logs how long after arriving the call was rejected: Android asks the screening app between the
 * two, so this is the delay a caller would hear before being cut off.
 */
private class TestConnection(private val arrivedAt: Long) : Connection() {

    private val handler = Handler(Looper.getMainLooper())

    init {
        handler.postDelayed({ end(DisconnectCause.REMOTE) }, RING_FOR_MILLIS)
    }

    override fun onReject() {
        Log.i(TAG, "Rejected ${elapsed()} ms after arriving")
        end(DisconnectCause.REJECTED)
    }

    override fun onAnswer() {
        Log.i(TAG, "Answered ${elapsed()} ms after arriving")
        setActive()
    }

    override fun onSilence() {
        Log.i(TAG, "Ringer silenced ${elapsed()} ms after arriving")
    }

    override fun onDisconnect() {
        end(DisconnectCause.LOCAL)
    }

    private fun elapsed(): Long {
        return SystemClock.elapsedRealtime() - arrivedAt
    }

    private fun end(cause: Int) {
        handler.removeCallbacksAndMessages(null)
        if (state != STATE_DISCONNECTED) {
            Log.i(TAG, "Ended after ${elapsed()} ms")
            setDisconnected(DisconnectCause(cause))
            destroy()
        }
    }

    private companion object {
        // Long enough to see and hear the call, short enough that a test never leaves one ringing.
        const val RING_FOR_MILLIS = 20_000L
    }
}
