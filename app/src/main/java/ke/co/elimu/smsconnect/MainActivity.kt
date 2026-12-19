package ke.co.elimu.smsconnect

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.telephony.SubscriptionManager
import android.telephony.SmsManager
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {
    private lateinit var status: TextView
    private lateinit var recipient: EditText
    private lateinit var message: EditText
    private val permissions = arrayOf(Manifest.permission.SEND_SMS, Manifest.permission.RECEIVE_SMS, Manifest.permission.READ_SMS, Manifest.permission.READ_CONTACTS)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(32, 32, 32, 32) }
        root.addView(TextView(this).apply { text = "ELIMU SMS CONNECT"; textSize = 24f })
        status = TextView(this).apply { text = "Sender line configured: +254707131010 (confirm SIM selection before sending)" }
        root.addView(status)
        recipient = EditText(this).apply { hint = "Recipient phone (+254...)" }; root.addView(recipient)
        message = EditText(this).apply { hint = "Type your message"; minLines = 4 }; root.addView(message)
        root.addView(Button(this).apply { text = "Send SMS"; setOnClickListener { sendSms() } })
        root.addView(Button(this).apply { text = "Import contacts"; setOnClickListener { showContactPermissionStatus() } })
        root.addView(TextView(this).apply { text = "Internet sync and verified M-Pesa replies require backend configuration. Payment notifications alone never trigger success replies." })
        setContentView(ScrollView(this).apply { addView(root) })
        requestMissingPermissions()
    }

    private fun requestMissingPermissions() {
        val missing = permissions.filter { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isNotEmpty()) ActivityCompat.requestPermissions(this, missing.toTypedArray(), 100)
    }

    private fun sendSms() {
        val to = recipient.text.toString().trim()
        val body = message.text.toString().trim()
        if (!to.matches(Regex("^\\+?[1-9][0-9]{7,14}$")) || body.isBlank()) {
            status.text = "Enter a valid international phone number and message."; return
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) {
            status.text = "SMS permission is required."; requestMissingPermissions(); return
        }
        try {
            val manager = getSystemService(SubscriptionManager::class.java)
            val active = manager.activeSubscriptionInfoList.orEmpty()
            if (active.isEmpty()) { status.text = "No active SIM detected."; return }
            // Use the first active subscription until the user selects a SIM in the full settings screen.
            val sms = getSystemService(SmsManager::class.java).createForSubscriptionId(active.first().subscriptionId)
            val parts = sms.divideMessage(body)
            sms.sendMultipartTextMessage(to, null, parts, null, null)
            status.text = "SMS submitted to Android telephony service. Carrier delivery confirmation is not yet available."
        } catch (e: Exception) {
            status.text = "SMS failed: ${e.message ?: "unknown error"}"
        }
    }

    private fun showContactPermissionStatus() {
        status.text = if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED)
            "Contacts permission granted. Contact picker implementation is next." else "Contacts permission not granted."
    }
}
