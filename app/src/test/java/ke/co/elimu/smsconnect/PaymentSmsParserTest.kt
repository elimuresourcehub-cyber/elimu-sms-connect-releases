package ke.co.elimu.smsconnect

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PaymentSmsParserTest {
    @Test fun recognizesSafaricomPaymentCandidate() {
        assertTrue(PaymentSmsParser.looksLikeMpesa("QWE1234567 Confirmed. You have received Ksh1,250.00 from customer."))
        assertTrue(PaymentSmsParser.looksLikeMpesa("QWE1234567 confirmed KES 1250.00 received"))
    }
    @Test fun rejectsMissingTransactionIdAmountOrConfirmationLanguage() {
        assertFalse(PaymentSmsParser.looksLikeMpesa("Confirmed. You have received Ksh1,250.00 from customer."))
        assertFalse(PaymentSmsParser.looksLikeMpesa("QWE1234567 Confirmed. Payment received from customer."))
        assertFalse(PaymentSmsParser.looksLikeMpesa("QWE1234567 KES 1250.00 balance is now available"))
    }
    @Test fun rejectsOrdinaryChatAndMalformedAmounts() {
        assertFalse(PaymentSmsParser.looksLikeMpesa("Hello, I have paid you. Call me."))
        assertFalse(PaymentSmsParser.looksLikeMpesa("QWE1234567 Confirmed KES 12.5 received"))
    }
    @Test fun rejectsTooShortAndOversizedInput() {
        assertFalse(PaymentSmsParser.looksLikeMpesa("QWE1234567 KES 100 received"))
        assertFalse(PaymentSmsParser.looksLikeMpesa("QWE1234567 Confirmed KES 100.00 received " + "x".repeat(2100)))
    }
    @Test fun candidateDetectionDoesNotClaimPaymentVerification() {
        // This parser only flags a candidate SMS; it cannot activate a subscription.
        assertTrue(PaymentSmsParser.looksLikeMpesa("QWE1234567 Confirmed KES 100.00 received"))
    }
}
