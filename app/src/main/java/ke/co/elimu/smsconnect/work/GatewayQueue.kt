package ke.co.elimu.smsconnect.work
import android.content.Context
import androidx.work.*
object GatewayQueue{
 fun enqueue(context:Context,recordId:String){
  val req=OneTimeWorkRequestBuilder<GatewaySendWorker>()
   .setInputData(Data.Builder().putString(GatewaySendWorker.KEY_RECORD_ID,recordId).build())
   .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
  WorkManager.getInstance(context).enqueueUniqueWork("elimu-gateway-"+recordId,ExistingWorkPolicy.KEEP,req)
 }
}
