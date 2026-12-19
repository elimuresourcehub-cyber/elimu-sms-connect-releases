package ke.co.elimu.smsconnect

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log

class IncomingSmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        messages.forEach { sms ->
            val sender = sms.originatingAddress.orEmpty()
            val body = sms.messageBody.orEmpty()
            // Detection only: never treat an SMS as proof of payment or auto-reply from this receiver.
            if (PaymentSmsParser.looksLikeMpesa(body)) {
                Log.i("ElimuM-Pesa", "Payment notification detected from trusted-format candidate; sender=$sender")
                PaymentInbox.recordCandidate(context, sender, body, sms.timestampMillis)
            }
        }
    }
}

object PaymentSmsParser {
    fun looksLikeMpesa(body: String): Boolean {
        val text = body.uppercase()
        return Regex("\\b[A-Z0-9]{8,12}\\b").containsMatchIn(text) &&
            Regex("\\b(KSH|KES)\\s?[0-9,]+(?:\\.[0-9]{2})?\\b").containsMatchIn(text) &&
            (text.contains("CONFIRMED") || text.contains("RECEIVED") || text.contains("PAID"))
    }
}

object PaymentInbox {
    fun recordCandidate(context: Context, sender: String, body: String, timestamp: Long) {
        // TODO: persist encrypted candidate and submit a redacted event to the authenticated backend.
        // Full phone numbers and message contents must not be logged.
        context.getSharedPreferences("payment_candidates", Context.MODE_PRIVATE)
            .edit().putLong("last_candidate_at", timestamp).apply()
    }
}
