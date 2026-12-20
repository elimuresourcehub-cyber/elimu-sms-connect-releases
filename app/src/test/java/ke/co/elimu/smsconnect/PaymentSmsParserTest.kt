package ke.co.elimu.smsconnect

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PaymentSmsParserTest {
    @Test fun acceptsTypicalSafaricomPaymentCandidate() {
        assertTrue(PaymentSmsParser.looksLikeMpesa("QWE1234567 Confirmed. You have received Ksh1,250.00 from customer."))
    }
    @Test fun rejectsMessageWithoutTransactionId() {
        assertFalse(PaymentSmsParser.looksLikeMpesa("Confirmed. You have received Ksh1,250.00 from customer."))
    }
    @Test fun rejectsMessageWithoutAmount() {
        assertFalse(PaymentSmsParser.looksLikeMpesa("QWE1234567 Confirmed. Payment received from customer."))
    }
    @Test fun rejectsOrdinaryChat() {
        assertFalse(PaymentSmsParser.looksLikeMpesa("Hello, I have paid you. Call me."))
    }
    @Test fun rejectsOversizedInput() {
        assertFalse(PaymentSmsParser.looksLikeMpesa("QWE1234567 Confirmed Ksh100.00 " + "x".repeat(2100)))
    }
}
