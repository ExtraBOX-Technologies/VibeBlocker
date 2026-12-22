package tech.extrabox.vibeblocker.screening

import android.telephony.PhoneNumberUtils
import android.telephony.TelephonyManager
import java.util.Locale
import tech.extrabox.vibeblocker.list.plainE164
import tech.extrabox.vibeblocker.list.rangeTarget

/**
 * Android's own number tools, used to put every number in `+27…` form before matching.
 *
 * Numbers typed or imported are read as written at home, so the SIM's country decides; a caller's
 * number is read as the network delivers it, so the network's country decides. The two differ
 * only while roaming.
 */
internal class PhoneNumbers(private val telephonyManager: TelephonyManager) {

    fun normalizeTyped(raw: String): String? {
        return normalize(raw = raw, country = homeCountry())
    }

    fun normalizeIncoming(raw: String): String? {
        return normalize(raw = raw, country = networkCountry())
    }

    /** For a past call: [country] is where the phone was at the time, as the call log noted it. */
    fun normalizeLogged(raw: String, country: String?): String? {
        val then = country?.ifEmpty { null }?.uppercase(Locale.ROOT)
        return normalize(raw = raw, country = then ?: networkCountry())
    }

    fun rangeTyped(input: String): String? {
        return rangeTarget(input = input, nationalPrefixCode = CALLING_CODES[homeCountry()])
    }

    // Android's list follows the country the phone is in, so abroad it lacks South Africa's own
    // numbers (10111, 10177): the fixed list keeps them, and covers a phone process that fails.
    fun isEmergency(raw: String): Boolean {
        val onFixedList = raw.filter { it.isDigit() } in FIXED_EMERGENCY_NUMBERS
        return onFixedList || try {
            telephonyManager.isEmergencyNumber(raw)
        } catch (exception: RuntimeException) {
            false
        }
    }

    private fun normalize(raw: String, country: String): String? {
        return PhoneNumberUtils.formatNumberToE164(raw.trim(), country)
            ?: plainE164(raw = raw, nationalPrefixCode = CALLING_CODES[country])
    }

    private fun homeCountry(): String {
        return countryOrDefault {
            telephonyManager.simCountryIso.ifEmpty { telephonyManager.networkCountryIso }
        }
    }

    private fun networkCountry(): String {
        return countryOrDefault {
            telephonyManager.networkCountryIso.ifEmpty { telephonyManager.simCountryIso }
        }
    }

    // Both calls throw on a device without telephony.
    private fun countryOrDefault(read: () -> String): String {
        val country = try {
            read()
        } catch (exception: RuntimeException) {
            ""
        }
        return country.ifEmpty { DEFAULT_COUNTRY }.uppercase(Locale.ROOT)
    }

    companion object {
        private const val DEFAULT_COUNTRY = "ZA"

        // Only for numbers Android's own data rejects; the platform offers no public lookup of a
        // country's calling code, and this app is used in South Africa.
        private val CALLING_CODES = mapOf("ZA" to "27")
        // Every phone treats these as emergency numbers even without a SIM (3GPP TS 22.101), and
        // the last two are South Africa's police and ambulance.
        private val FIXED_EMERGENCY_NUMBERS = setOf(
            "000",
            "08",
            "110",
            "112",
            "118",
            "119",
            "911",
            "999",
            "10111",
            "10177",
        )
    }
}
