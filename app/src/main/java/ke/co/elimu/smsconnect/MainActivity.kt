package ke.co.elimu.smsconnect

import android.Manifest
import android.app.PendingIntent
import android.content.*
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.ContactsContract
import android.telephony.SmsManager
import android.telephony.SubscriptionInfo
import android.telephony.SubscriptionManager
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AlertDialog
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.work.WorkManager
import ke.co.elimu.smsconnect.data.SmsDatabase
import ke.co.elimu.smsconnect.data.SmsRecord
import ke.co.elimu.smsconnect.gateway.GatewayConfig
import ke.co.elimu.smsconnect.gateway.AdminAuth
import ke.co.elimu.smsconnect.work.GatewayQueue
import ke.co.elimu.smsconnect.security.BodyCipher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class MainActivity : AppCompatActivity() {
 private lateinit var status:TextView
 private lateinit var accountIdentity:TextView
 private lateinit var consentConfirmed:CheckBox
 private lateinit var recipient:EditText
 private lateinit var message:EditText
 private lateinit var simSpinner:Spinner
 private lateinit var confirmSim:CheckBox
 private lateinit var channel:Spinner
 private var subscriptions:List<SubscriptionInfo> = emptyList()
 private var selectedSubscriptionId:Int?=null
 private val contactPicker=registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.PickContact()){u->if(u!=null)loadContactNumber(u)}

 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);buildUi();refreshSims();requestMissingPermissions();restoreExistingSession();handleRecoveryIntent(intent)}
 override fun onNewIntent(intent:Intent){super.onNewIntent(intent);setIntent(intent);handleRecoveryIntent(intent)}
 private fun setAccountIdentity(email:String?){ accountIdentity.text=if(email.isNullOrBlank()) "Not signed in" else "Signed in account: $email" }
 private fun restoreExistingSession(){
  val prefs=getSharedPreferences("elimu_session_display",MODE_PRIVATE)
  val email=prefs.getString("signed_in_email",null)
  if(email.isNullOrBlank()){setAccountIdentity(null);return}
  setAccountIdentity("Checking session for $email…")
  status.text="Checking saved administrator session…"
  lifecycleScope.launch{val valid=withContext(Dispatchers.IO){AdminAuth.restore(this@MainActivity)}
   if(valid){setAccountIdentity(email);status.text="Signed in as $email. Owner/approved-administrator access verified."}
   else {prefs.edit().remove("signed_in_email").apply();setAccountIdentity(null);status.text="Your administrator session expired or approval changed. Please sign in again."}
  }
 }
 private fun handleRecoveryIntent(intent:Intent?){
  val uri=intent?.data ?: return
  if(uri.scheme!="ke.co.elimu.smsconnect"||uri.host!="auth"||uri.path!="/recovery")return
  val token=uri.fragment.orEmpty().split("&").mapNotNull{part->val pair=part.split("=",limit=2);if(pair.size==2&&pair[0]=="access_token")java.net.URLDecoder.decode(pair[1],"UTF-8") else null}.firstOrNull()
  if(token.isNullOrBlank()){status.text="Recovery link is invalid or expired. Request a new password-reset email.";return}
  val input=EditText(this).apply{hint="New password (at least 10 characters)";inputType=android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD}
  AlertDialog.Builder(this).setTitle("Reset administrator password").setMessage("Enter a new password for your account.").setView(input)
   .setPositiveButton("Save password"){_,_->val next=input.text.toString()
    if(next.length<10){status.text="Use at least 10 characters. Request a new link if this one expires.";return@setPositiveButton}
    status.text="Updating password securely…"
    lifecycleScope.launch{try{withContext(Dispatchers.IO){AdminAuth.updatePassword(token,next)};val prefs=getSharedPreferences("elimu_session_display",MODE_PRIVATE)
      val resetEmail=prefs.getString("recovery_email",null) ?: prefs.getString("signed_in_email",null)
      prefs.edit().remove("signed_in_email").remove("recovery_email").apply()
      GatewayConfig.clear(this@MainActivity)
      setAccountIdentity(null)
      status.text=if(resetEmail.isNullOrBlank()) "Password changed successfully. Please sign in using your new password."
       else "Password changed successfully for $resetEmail. Please sign in using your new password."}
     catch(e:Exception){status.text=e.message?: "Password update failed. Request a new reset email."}}
   }.setNegativeButton("Cancel",null).show()
  intent?.data=null
 }

 private fun buildUi(){
  val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(32,32,32,32)}
  root.addView(TextView(this).apply{text="ELIMU SMS CONNECT";textSize=24f})
  accountIdentity=TextView(this).apply{text="Not signed in";textSize=16f};root.addView(accountIdentity)
  status=TextView(this).apply{text="SIM SMS uses the selected SIM. Internet gateway uses its own sender identity."};root.addView(status)
  channel=Spinner(this).also{it.adapter=ArrayAdapter(this,android.R.layout.simple_spinner_dropdown_item,listOf("SIM SMS — designated number","Internet gateway — sender may differ"));root.addView(it)}
  simSpinner=Spinner(this);root.addView(simSpinner)
  confirmSim=CheckBox(this).apply{text="I have physically confirmed this SIM is +254707131010"};root.addView(confirmSim)
  consentConfirmed=CheckBox(this).apply{text="I confirm every recipient has agreed to receive this message and I am authorized to contact them."};root.addView(consentConfirmed)
  recipient=EditText(this).apply{hint="Recipients: +254... separate with commas/new lines";minLines=2};root.addView(recipient)
  root.addView(Button(this).apply{text="Choose contact";setOnClickListener{contactPicker.launch(null)}})
  message=EditText(this).apply{hint="Type your message";minLines=4};root.addView(message)
  root.addView(Button(this).apply{text="Administrator sign in";setOnClickListener{configureGateway()}})
  root.addView(Button(this).apply{text="Sign out";setOnClickListener{GatewayConfig.clear(this@MainActivity);getSharedPreferences("elimu_session_display",MODE_PRIVATE).edit().remove("signed_in_email").apply();setAccountIdentity(null);status.text="Signed out. Sending is disabled until an administrator signs in again."}})
  root.addView(Button(this).apply{text="Send";setOnClickListener{sendCampaign()}})
  root.addView(Button(this).apply{text="Refresh SIMs";setOnClickListener{refreshSims()}})
  root.addView(Button(this).apply{text="Recent message history";setOnClickListener{showHistory()}})
  root.addView(TextView(this).apply{text="M-Pesa auto-replies remain disabled until trusted backend verification confirms payment and independently supplies the payer number."})
  setContentView(ScrollView(this).apply{addView(root)})
 }
 private fun requestMissingPermissions(){
  val req=arrayOf(Manifest.permission.SEND_SMS,Manifest.permission.RECEIVE_SMS,Manifest.permission.READ_CONTACTS,Manifest.permission.READ_PHONE_STATE)
  val missing=req.filter{ContextCompat.checkSelfPermission(this,it)!=PackageManager.PERMISSION_GRANTED}
  if(missing.isNotEmpty())ActivityCompat.requestPermissions(this,missing.toTypedArray(),100)
 }
 private fun refreshSims(){
  if(ContextCompat.checkSelfPermission(this,Manifest.permission.READ_PHONE_STATE)!=PackageManager.PERMISSION_GRANTED){status.text="Grant phone-state permission, then refresh SIMs.";return}
  try{
   subscriptions=getSystemService(SubscriptionManager::class.java).activeSubscriptionInfoList.orEmpty()
   simSpinner.adapter=ArrayAdapter(this,android.R.layout.simple_spinner_dropdown_item,subscriptions.map{"SIM slot ${it.simSlotIndex+1} — ${it.carrierName} (verify line manually)"})
   selectedSubscriptionId=subscriptions.firstOrNull()?.subscriptionId
   simSpinner.onItemSelectedListener=object:AdapterView.OnItemSelectedListener{
    override fun onNothingSelected(p:android.widget.AdapterView<*>?){selectedSubscriptionId=null;confirmSim.isChecked=false}
    override fun onItemSelected(p:android.widget.AdapterView<*>?,v:android.view.View?,pos:Int,id:Long){selectedSubscriptionId=subscriptions.getOrNull(pos)?.subscriptionId;confirmSim.isChecked=false}
   }
   status.text=if(subscriptions.isEmpty())"No active SIM detected." else "Found ${subscriptions.size} active SIM(s). Verify the designated SIM before sending."
  }catch(e:SecurityException){status.text="SIM permission unavailable."}
 }
 override fun onRequestPermissionsResult(requestCode:Int,permissions:Array<out String>,grantResults:IntArray){super.onRequestPermissionsResult(requestCode,permissions,grantResults);if(requestCode==100)refreshSims()}
 private fun loadContactNumber(uri:Uri){
  if(ContextCompat.checkSelfPermission(this,Manifest.permission.READ_CONTACTS)!=PackageManager.PERMISSION_GRANTED){status.text="Contacts permission is required.";return}
  contentResolver.query(uri,arrayOf(ContactsContract.Contacts._ID),null,null,null)?.use{c->
   if(!c.moveToFirst())return
   val id=c.getString(0)
   contentResolver.query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI,arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
    "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID}=?",arrayOf(id),null)?.use{p->if(p.moveToFirst())recipient.setText(p.getString(0)) else status.text="No phone number on this contact."}
  }
 }
 private fun configureGateway(){
  val box=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(24,8,24,8)}
  val email=EditText(this).apply{hint="Approved administrator email";inputType=android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS};box.addView(email)
  val password=EditText(this).apply{hint="Password";inputType=android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD};box.addView(password)
  AlertDialog.Builder(this).setTitle("ELIMU administrator sign in").setView(box)
   .setNeutralButton("Forgot password?"){_,_->
    val address=email.text.toString().trim()
    if(!android.util.Patterns.EMAIL_ADDRESS.matcher(address).matches()){status.text="Enter your registered administrator email first.";return@setNeutralButton}
    status.text="Requesting password-reset email…"
    lifecycleScope.launch{try{withContext(Dispatchers.IO){AdminAuth.requestPasswordReset(address)};getSharedPreferences("elimu_session_display",MODE_PRIVATE).edit().putString("recovery_email",address).apply()
     status.text="If the account exists, a password-reset email has been sent to $address. Open it on this phone to set a new password."}
     catch(e:Exception){status.text=e.message?: "Password reset request failed."}}
   }.setPositiveButton("Sign in"){_,_->
    val user=email.text.toString().trim();val pass=password.text.toString()
    status.text="Authenticating administrator and checking approval…"
    lifecycleScope.launch{
     try{
      val session=withContext(Dispatchers.IO){AdminAuth.signIn(user,pass)}
      withContext(Dispatchers.IO){GatewayConfig.saveSession(this@MainActivity,GATEWAY_ENDPOINT,session.accessToken,session.refreshToken,session.expiresAtMillis)}
      getSharedPreferences("elimu_session_display",MODE_PRIVATE).edit().putString("signed_in_email",user).apply()
      setAccountIdentity(user)
      status.text="Signed in as $user. Owner/approved-administrator access verified."
     }catch(e:Exception){GatewayConfig.clear(this@MainActivity);getSharedPreferences("elimu_session_display",MODE_PRIVATE).edit().remove("signed_in_email").apply();setAccountIdentity(null);status.text=e.message?: "Administrator sign-in failed."}
    }
   }.setNegativeButton("Cancel",null).show()
 }
 private fun sendCampaign(){
  if(!consentConfirmed.isChecked){status.text="Sending is blocked until you confirm that every recipient consented to receive this message.";return}
  if(try{GatewayConfig.read(this)==null}catch(e:Exception){true}){status.text="Administrator sign-in is required. Sending is blocked.";configureGateway();return}
  val recipients=PhoneNumbers.parseList(recipient.text.toString());val body=message.text.toString().trim()
  if(recipients.isEmpty()||body.isBlank()){status.text="Enter valid recipients and a message.";return}
  val internet=channel.selectedItemPosition==1
  if(!internet&&(selectedSubscriptionId==null||!confirmSim.isChecked)){status.text="Select and physically confirm the SIM is +254707131010.";return}
  if(!internet&&ContextCompat.checkSelfPermission(this,Manifest.permission.SEND_SMS)!=PackageManager.PERMISSION_GRANTED){requestMissingPermissions();return}
  if(internet&&try{GatewayConfig.read(this)==null}catch(e:Exception){true}){status.text="Configure a valid HTTPS gateway first.";return}
  status.text="Saving campaign records…"
  lifecycleScope.launch{
   val adminToken=withContext(Dispatchers.IO){AdminAuth.freshAccessToken(this@MainActivity)}
   if(adminToken==null){status.text="Administrator session expired or is no longer approved. Sign in again.";configureGateway();return@launch}
   var submitted=0
   for(to in recipients){
    val id=UUID.randomUUID().toString()
    val sealed=try{withContext(Dispatchers.Default){BodyCipher.encrypt(body)}}catch(e:Exception){status.text="Secure storage unavailable; no messages sent.";return@launch}
    val record=SmsRecord(id,to,sealed.ciphertext,sealed.iv,if(internet)"INTERNET" else "SIM","QUEUED",System.currentTimeMillis(),System.currentTimeMillis(),
     partCount=1,sentPartsJson="[]",deliveredPartsJson="[]")
    try{withContext(Dispatchers.IO){SmsDatabase.get(this@MainActivity).records().insert(record)}}catch(e:Exception){status.text="Could not save campaign safely. Nothing sent to $to.";continue}
    if(internet){
     try{GatewayQueue.enqueue(this@MainActivity,id);submitted++}catch(e:Exception){withContext(Dispatchers.IO){SmsDatabase.get(this@MainActivity).records().setStatus(id,"QUEUE_FAILED",System.currentTimeMillis(),e.message)}}
    }else{
     try{
      val sms=if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.S)getSystemService(SmsManager::class.java).createForSubscriptionId(selectedSubscriptionId!!)
       else { @Suppress("DEPRECATION") SmsManager.getSmsManagerForSubscriptionId(selectedSubscriptionId!!) }
      val parts=sms.divideMessage(body)
      val sent=ArrayList<PendingIntent>();val delivered=ArrayList<PendingIntent>()
      withContext(Dispatchers.IO){SmsDatabase.get(this@MainActivity).records().update(SmsDatabase.get(this@MainActivity).records().byId(id)!!.copy(partCount=parts.size,sentPartsJson=JSONArray().apply{repeat(parts.size){put(JSONObject.NULL)}}.toString(),deliveredPartsJson=JSONArray().apply{repeat(parts.size){put(JSONObject.NULL)}}.toString()))}
      parts.forEachIndexed{index,_->
       val si=Intent(this@MainActivity,SmsResultReceiver::class.java).setAction(SmsResultReceiver.ACTION_SENT).putExtra("record_id",id).putExtra("part_index",index).putExtra("part_count",parts.size)
       val di=Intent(this@MainActivity,SmsResultReceiver::class.java).setAction(SmsResultReceiver.ACTION_DELIVERED).putExtra("record_id",id).putExtra("part_index",index).putExtra("part_count",parts.size)
       sent.add(PendingIntent.getBroadcast(this@MainActivity,id.hashCode()*31+index,si,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
       delivered.add(PendingIntent.getBroadcast(this@MainActivity,id.hashCode()*31+index+100000,di,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
      }
      sms.sendMultipartTextMessage(to,null,parts,sent,delivered)
      withContext(Dispatchers.IO){SmsDatabase.get(this@MainActivity).records().setStatus(id,"SUBMITTED",System.currentTimeMillis(),null)}
      submitted++
     }catch(e:Exception){withContext(Dispatchers.IO){SmsDatabase.get(this@MainActivity).records().setStatus(id,"SEND_FAILED",System.currentTimeMillis(),e.message)}}
    }
   }
   status.text="Queued/submitted $submitted of ${recipients.size} recipients. Check history for actual carrier/gateway status."
  }
 }
 private fun showHistory(){
  lifecycleScope.launch{
   val records=withContext(Dispatchers.IO){SmsDatabase.get(this@MainActivity).records().recent()}
   val lines=records.map{"${it.recipient} — ${it.channel} — ${it.status} — parts ${it.partCount} — ${it.lastError.orEmpty()}"}
   AlertDialog.Builder(this@MainActivity).setTitle("Recent messages").setMessage(if(lines.isEmpty())"No messages yet." else lines.joinToString("\n"))
    .setPositiveButton("Close",null).show()
  }
 }
 companion object{;private const val GATEWAY_ENDPOINT="https://lrdpkvfkfbggpoivuujz.supabase.co/functions/v1/elimu-internet-sms-gateway"}
}

class SmsResultReceiver:BroadcastReceiver(){
 override fun onReceive(context:Context,intent:Intent){
  val id=intent.getStringExtra("record_id")?:return
  val delivery=when(intent.action){ACTION_SENT->false;ACTION_DELIVERED->true;else->return}
  val index=intent.getIntExtra("part_index",-1);val count=intent.getIntExtra("part_count",1)
  if(index !in 0 until count||count !in 1..100)return
  val pending=goAsync()
  kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch{
   try{
    val dao=SmsDatabase.get(context).records();val record=dao.byId(id)?:return@launch
    if(record.partCount!=count)return@launch
    val values=JSONArray(if(delivery)record.deliveredPartsJson else record.sentPartsJson)
    while(values.length()<count)values.put(JSONObject.NULL)
    values.put(index,resultCode==android.app.Activity.RESULT_OK)
    val successes=(0 until count).count{values.opt(it)==true}
    val failures=(0 until count).count{values.opt(it)==false}
    val newStatus=if(delivery){if(successes==count)"DELIVERED" else if(failures>0)"DELIVERY_UNCONFIRMED" else record.status}
     else {if(failures>0)"SEND_FAILED" else if(successes==count)"SENT_TO_NETWORK" else record.status}
    dao.update(record.copy(status=newStatus,updatedAt=System.currentTimeMillis(),
     sentPartsJson=if(delivery)record.sentPartsJson else values.toString(),
     deliveredPartsJson=if(delivery)values.toString() else record.deliveredPartsJson,
     lastError=if(failures>0)"One or more SMS parts failed or were not confirmed." else null))
   }finally{pending.finish()}
  }
 }
 companion object{const val ACTION_SENT="ke.co.elimu.smsconnect.SMS_SENT";const val ACTION_DELIVERED="ke.co.elimu.smsconnect.SMS_DELIVERED";}
}
