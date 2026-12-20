package ke.co.elimu.smsconnect

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneNumberValidationTest {
    @Test fun acceptsInternationalNumber() {
        assertTrue(Regex("^\\+?[1-9][0-9]{7,14}$").matches("+254707131010"))
    }

    @Test fun rejectsShortOrMalformedNumber() {
        assertFalse(Regex("^\\+?[1-9][0-9]{7,14}$").matches("123"))
        assertFalse(Regex("^\\+?[1-9][0-9]{7,14}$").matches("+254abc"))
    }
}
