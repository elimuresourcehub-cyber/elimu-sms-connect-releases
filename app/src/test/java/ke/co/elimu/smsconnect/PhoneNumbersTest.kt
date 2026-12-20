package ke.co.elimu.smsconnect

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PhoneNumbersTest {
    @Test fun normalizesInternationalNumbers() {
        assertEquals("+254707131010", PhoneNumbers.normalize(" +254 707-131-010 "))
    }
    @Test fun rejectsMalformedNumbers() {
        assertNull(PhoneNumbers.normalize("abc"))
        assertNull(PhoneNumbers.normalize("123"))
    }
    @Test fun removesDuplicatesAndInvalidRecipients() {
        assertEquals(listOf("+254707131010", "+254711111111"),
            PhoneNumbers.parseList("+254707131010, +254 707131010\nabc; +254711111111"))
    }
}
