package tech.extrabox.vibeblocker.list

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NumberFormTest {

    @Test
    fun keepsAnInternationalNumberAndDropsSeparators() {
        assertEquals("+27990000001", plainE164("+27 (99) 000-0001", nationalPrefixCode = "27"))
        assertEquals("+27990000001", plainE164("0027990000001", nationalPrefixCode = null))
    }

    @Test
    fun turnsALocalNumberIntoTheCountrysForm() {
        assertEquals("+27990000001", plainE164("099 000 0001", nationalPrefixCode = "27"))
    }

    @Test
    fun dropsTheZeroWrittenAfterTheCountryCode() {
        assertEquals("+27990000001", plainE164("+27 (0)99 000 0001", nationalPrefixCode = "27"))
        assertEquals("+27990000001", plainE164("0027 099 000 0001", nationalPrefixCode = null))
    }

    @Test
    fun leavesWhatItCannotPlace() {
        assertNull(plainE164("099 000 0001", nationalPrefixCode = null))
        assertNull(plainE164("112", nationalPrefixCode = "27"))
        assertNull(plainE164("+27 call me", nationalPrefixCode = "27"))
        assertNull(plainE164("", nationalPrefixCode = "27"))
    }

    @Test
    fun turnsATypedRangeIntoTheListsForm() {
        assertEquals("+2799*", rangeTarget("099*", nationalPrefixCode = "27"))
        assertEquals("+2799*", rangeTarget("+27 (0)99*", nationalPrefixCode = "27"))
        assertEquals("+2799*", rangeTarget("+2799*", nationalPrefixCode = null))
    }

    @Test
    fun refusesWhatIsNotARange() {
        assertNull(rangeTarget("+2799", nationalPrefixCode = "27"))
        assertNull(rangeTarget("99*", nationalPrefixCode = "27"))
        assertNull(rangeTarget("+2*", nationalPrefixCode = "27"))
        assertNull(rangeTarget("+27 99 x*", nationalPrefixCode = "27"))
    }
}
