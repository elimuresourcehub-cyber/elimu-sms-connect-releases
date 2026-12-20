package ke.co.elimu.smsconnect

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony

class IncomingSmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        Telephony.Sms.Intents.getMessagesFromIntent(intent).forEach { sms ->
            if (PaymentSmsParser.looksLikeMpesa(sms.messageBody.orEmpty())) {
                PaymentInbox.recordCandidate(context, sms.timestampMillis)
            }
        }
    }
}

object PaymentSmsParser {
    private val transactionId = Regex("\\b(?=[A-Z0-9]{8,12}\\b)(?=[A-Z0-9]*[A-Z])(?=[A-Z0-9]*[0-9])[A-Z0-9]{8,12}\\b", RegexOption.IGNORE_CASE)
    private val amount = Regex("\\b(?:KSH|KES)\\s*[0-9][0-9,]*(?:\\.[0-9]{2})?\\b(?![0-9.,])", RegexOption.IGNORE_CASE)
    private val paymentLanguage = Regex("\\b(confirmed|received|paid)\\b", RegexOption.IGNORE_CASE)
    fun looksLikeMpesa(body: String): Boolean {
        val text = body.trim()
        return text.length in 20..2000 && transactionId.containsMatchIn(text) &&
            amount.containsMatchIn(text) && paymentLanguage.containsMatchIn(text)
    }
}

object PaymentInbox {
    fun recordCandidate(context: Context, timestamp: Long) {
        val prefs = context.getSharedPreferences("payment_candidates", Context.MODE_PRIVATE)
        prefs.edit().putLong("last_candidate_at", timestamp)
            .putInt("candidate_count", prefs.getInt("candidate_count", 0) + 1).apply()
    }
}
