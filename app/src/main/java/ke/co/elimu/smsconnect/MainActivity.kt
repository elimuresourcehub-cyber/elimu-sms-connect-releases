package ke.co.elimu.smsconnect

import android.Manifest
import android.app.PendingIntent
import android.content.*
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.Build
import android.provider.ContactsContract
import android.telephony.SmsManager
import android.telephony.SubscriptionInfo
import android.telephony.SubscriptionManager
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AlertDialog
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : AppCompatActivity() {
    private lateinit var status: TextView
    private lateinit var recipient: EditText
    private lateinit var message: EditText
    private lateinit var simSpinner: Spinner
    private lateinit var confirmSim: CheckBox
    private var subscriptions: List<SubscriptionInfo> = emptyList()
    private var selectedSubscriptionId: Int? = null

    private val contactPicker = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.PickContact()) { uri ->
        if (uri != null) loadContactNumber(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        refreshSims()
        requestMissingPermissions()
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(32,32,32,32) }
        root.addView(TextView(this).apply { text = "ELIMU SMS CONNECT"; textSize = 24f })
        status = TextView(this).apply { text = "Designated sender line: +254707131010. Select and verify the correct SIM before sending." }
        root.addView(status)
        simSpinner = Spinner(this); root.addView(simSpinner)
        confirmSim = CheckBox(this).apply { text = "I have physically confirmed this SIM is +254707131010" }; root.addView(confirmSim)
        recipient = EditText(this).apply { hint = "Recipients: +2547... (separate with commas or new lines)"; minLines = 2 }; root.addView(recipient)
        root.addView(Button(this).apply { text = "Choose contact"; setOnClickListener { contactPicker.launch(null) } })
        message = EditText(this).apply { hint = "Type your message"; minLines = 4 }; root.addView(message)
        root.addView(Button(this).apply { text = "Send SMS"; setOnClickListener { sendSms() } })
        root.addView(Button(this).apply { text = "Refresh SIMs"; setOnClickListener { refreshSims() } })
        root.addView(TextView(this).apply { text = "Delivery history" })
        root.addView(Button(this).apply { text = "View recent results"; setOnClickListener { showHistory() } })
        root.addView(TextView(this).apply { text = "M-Pesa auto-replies remain disabled until the backend verifies the transaction and payer number. SMS notifications alone are not payment proof." })
        setContentView(ScrollView(this).apply { addView(root) })
    }

    private fun requestMissingPermissions() {
        val required = arrayOf(Manifest.permission.SEND_SMS, Manifest.permission.RECEIVE_SMS, Manifest.permission.READ_CONTACTS, Manifest.permission.READ_PHONE_STATE)
        val missing = required.filter { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isNotEmpty()) ActivityCompat.requestPermissions(this, missing.toTypedArray(), 100)
    }

    private fun refreshSims() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) {
            status.text = "Grant phone-state permission, then refresh SIMs."; return
        }
        try {
            val sm = getSystemService(SubscriptionManager::class.java)
            subscriptions = sm.activeSubscriptionInfoList.orEmpty()
            simSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item,
                subscriptions.map { info -> "SIM slot ${info.simSlotIndex + 1} — ${info.carrierName} (line identity must be checked manually)" })
            selectedSubscriptionId = subscriptions.firstOrNull()?.subscriptionId
            simSpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent: android.widget.AdapterView<*>?) { selectedSubscriptionId = null; confirmSim.isChecked = false }
                override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: android.view.View?, position: Int, id: Long) {
                    selectedSubscriptionId = subscriptions.getOrNull(position)?.subscriptionId
                    confirmSim.isChecked = false
                }
            }
            status.text = if (subscriptions.isEmpty()) "No active SIM detected." else "Found ${subscriptions.size} active SIM(s). Select the designated line and physically confirm it."
        } catch (e: SecurityException) { status.text = "SIM information permission unavailable: ${e.message}" }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 100) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED) refreshSims()
            else status.text = "Phone-state permission is needed to list active SIMs. Grant it in Android Settings."
        }
    }

    private fun loadContactNumber(uri: Uri) {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            status.text = "Contacts permission is required."; return
        }
        contentResolver.query(uri, arrayOf(ContactsContract.Contacts._ID), null, null, null)?.use { c ->
            if (!c.moveToFirst()) return
            val id = c.getString(0)
            contentResolver.query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
                "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID}=?", arrayOf(id), null)?.use { phones ->
                if (phones.moveToFirst()) recipient.setText(phones.getString(0))
                else status.text = "No phone number is saved for this contact."
            }
        }
    }

    private fun sendSms() {
        val recipients = PhoneNumbers.parseList(recipient.text.toString())
        val body = message.text.toString().trim()
        if (recipients.isEmpty() || body.isBlank()) {
            status.text = "Enter at least one valid recipient and a message."; return
        }
        if (selectedSubscriptionId == null || !confirmSim.isChecked) {
            status.text = "Select the correct SIM and confirm it is +254707131010 before sending."; return
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) {
            requestMissingPermissions(); return
        }
        val results = mutableListOf<String>()
        recipients.forEach { to ->
            try {
                val id = java.util.UUID.randomUUID().toString()
                val sms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    getSystemService(SmsManager::class.java).createForSubscriptionId(selectedSubscriptionId!!)
                } else {
                    @Suppress("DEPRECATION")
                    SmsManager.getSmsManagerForSubscriptionId(selectedSubscriptionId!!)
                }
                val parts = sms.divideMessage(body)
                val sentParts = ArrayList<PendingIntent>()
                val deliveredParts = ArrayList<PendingIntent>()
                parts.forEachIndexed { index, _ ->
                    val sentIntent = Intent(this, SmsResultReceiver::class.java).setAction(SmsResultReceiver.ACTION_SENT)
                        .putExtra("record_id", id).putExtra("part_index", index).putExtra("part_count", parts.size)
                    val deliveredIntent = Intent(this, SmsResultReceiver::class.java).setAction(SmsResultReceiver.ACTION_DELIVERED)
                        .putExtra("record_id", id).putExtra("part_index", index).putExtra("part_count", parts.size)
                    sentParts.add(PendingIntent.getBroadcast(this, id.hashCode() * 31 + index, sentIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
                    deliveredParts.add(PendingIntent.getBroadcast(this, id.hashCode() * 31 + index + 100000, deliveredIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
                }
                SmsHistory.add(this, id, to, "SUBMITTED", "Submitted to Android telephony service", parts.size)
                sms.sendMultipartTextMessage(to, null, parts, sentParts, deliveredParts)
                results.add(to + ": submitted")
            } catch (e: Exception) {
                results.add(to + ": failed (" + (e.message ?: "SMS error") + ")")
            }
        }
        val submitted = results.count { it.endsWith("submitted") }
        status.text = "Campaign submitted to " + submitted + " of " + recipients.size +
            " unique recipients. Check recent results for carrier status.\n" +
            results.take(8).joinToString("\n") + if (results.size > 8) "\n…and " + (results.size - 8) + " more." else ""
    }

    private fun showHistory() {
        val records = SmsHistory.read(this)
        val lines = (0 until records.length()).map { i ->
            records.getJSONObject(i).let { record ->
                val sent = record.optJSONArray("sent_parts")
                val delivered = record.optJSONArray("delivered_parts")
                val sentOk = if (sent == null) 0 else (0 until sent.length()).count { sent.opt(it) == true }
                val deliveredOk = if (delivered == null) 0 else (0 until delivered.length()).count { delivered.opt(it) == true }
                val total = record.optInt("part_count", 1)
                "${record.optString("recipient")} — ${record.optString("status")} — sent parts $sentOk/$total, delivered confirmations $deliveredOk/$total — ${record.optString("detail")}"
            }
        }
        AlertDialog.Builder(this).setTitle("Recent SMS results").setMessage(if (lines.isEmpty()) "No messages yet." else lines.takeLast(30).reversed().joinToString("\n"))
            .setPositiveButton("Close", null).show()
    }
}

object SmsHistory {
    private const val KEY = "records"
    fun read(c: Context) = JSONArray(c.getSharedPreferences("sms_history", Context.MODE_PRIVATE).getString(KEY, "[]"))

    fun add(c: Context, id: String, to: String, status: String, detail: String, partCount: Int) {
        val a = read(c)
        val sent = JSONArray()
        val delivered = JSONArray()
        repeat(partCount) { sent.put(JSONObject.NULL); delivered.put(JSONObject.NULL) }
        a.put(JSONObject().put("id", id).put("recipient", to).put("status", status)
            .put("detail", detail).put("part_count", partCount)
            .put("sent_parts", sent).put("delivered_parts", delivered)
            .put("at", System.currentTimeMillis()))
        while (a.length() > 200) a.remove(0)
        c.getSharedPreferences("sms_history", Context.MODE_PRIVATE).edit().putString(KEY, a.toString()).apply()
    }

    fun updatePart(c: Context, id: String, index: Int, count: Int, delivery: Boolean, success: Boolean, code: Int) {
        val a = read(c)
        for (i in 0 until a.length()) {
            val record = a.getJSONObject(i)
            if (record.optString("id") != id) continue
            if (count !in 1..100 || index !in 0 until count || record.optInt("part_count") != count) return
            val field = if (delivery) "delivered_parts" else "sent_parts"
            val parts = record.optJSONArray(field) ?: return
            parts.put(index, success)
            record.put(field, parts)
            val successes = (0 until count).count { parts.opt(it) == true }
            val failures = (0 until count).count { parts.opt(it) == false }
            if (delivery) {
                if (successes == count) {
                    record.put("status", "DELIVERED").put("detail", "All parts reported delivered by the carrier.")
                } else if (failures > 0) {
                    record.put("status", "DELIVERY_UNCONFIRMED").put("detail", "One or more parts were not confirmed delivered.")
                }
            } else {
                if (failures > 0) {
                    record.put("status", "SEND_FAILED").put("detail", "One or more parts failed. Android result code: $code")
                } else if (successes == count) {
                    record.put("status", "SENT_TO_NETWORK").put("detail", "All parts accepted by Android telephony; delivery is not guaranteed.")
                }
            }
            break
        }
        c.getSharedPreferences("sms_history", Context.MODE_PRIVATE).edit().putString(KEY, a.toString()).apply()
    }
}

class SmsResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra("record_id") ?: return
        val delivery = when (intent.action) {
            ACTION_SENT -> false
            ACTION_DELIVERED -> true
            else -> return
        }
        SmsHistory.updatePart(
            context, id,
            intent.getIntExtra("part_index", -1),
            intent.getIntExtra("part_count", 1),
            delivery,
            resultCode == android.app.Activity.RESULT_OK,
            resultCode
        )
    }
    companion object { const val ACTION_SENT = "ke.co.elimu.smsconnect.SMS_SENT"; const val ACTION_DELIVERED = "ke.co.elimu.smsconnect.SMS_DELIVERED" }
}
