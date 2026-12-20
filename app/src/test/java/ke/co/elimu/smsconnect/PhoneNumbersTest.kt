package ke.co.elimu.smsconnect

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PhoneNumbersTest {
    @Test fun normalizesKenyanLocalAndInternationalNumbers() {
        assertEquals("+254707131010", PhoneNumbers.normalize("0707131010"))
        assertEquals("+254707131010", PhoneNumbers.normalize("254707131010"))
        assertEquals("+254707131010", PhoneNumbers.normalize(" +254 707-131-010 "))
        assertEquals("+447911123456", PhoneNumbers.normalize("+44 7911 123456"))
    }

    @Test fun rejectsMalformedAndTooShortNumbers() {
        listOf("", "abc", "123", "071234", "+254abc", "0000000000", "+0123456789")
            .forEach { assertNull("Should reject: $it", PhoneNumbers.normalize(it)) }
    }

    @Test fun parsesSeparatorsRemovesDuplicatesAndIgnoresInvalidEntries() {
        assertEquals(
            listOf("+254707131010", "+254711111111"),
            PhoneNumbers.parseList("0707131010, +254 707131010\nabc; +254711111111")
        )
    }

    @Test fun capsRecipientListAtOneHundred() {
        val input = (1..110).joinToString(",") { "+2547" + it.toString().padStart(8, '0') }
        assertEquals(100, PhoneNumbers.parseList(input).size)
    }
}
