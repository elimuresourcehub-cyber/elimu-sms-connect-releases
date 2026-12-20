package ke.co.elimu.smsconnect.work
import android.content.Context
import androidx.work.*
import ke.co.elimu.smsconnect.data.SmsDatabase
import ke.co.elimu.smsconnect.gateway.InternetGateway
import ke.co.elimu.smsconnect.security.BodyCipher
import java.io.IOException
/** Network worker only. SMS sends are not blindly retried because carrier outcomes can be uncertain. */
class GatewaySendWorker(context:Context,params:WorkerParameters):CoroutineWorker(context,params){
 override suspend fun doWork():Result{
  val id=inputData.getString(KEY_RECORD_ID)?:return Result.failure()
  val dao=SmsDatabase.get(applicationContext).records()
  val record=dao.byId(id)?:return Result.failure()
  if(record.channel!=CHANNEL_INTERNET)return Result.failure()
  if(record.status=="SENT_TO_GATEWAY"||record.status=="DELIVERED")return Result.success()
  val prefs=applicationContext.getSharedPreferences(PREFS,Context.MODE_PRIVATE)
  val endpoint=prefs.getString("endpoint",null);val token=prefs.getString("token",null)
  if(endpoint.isNullOrBlank()||token.isNullOrBlank()){
   dao.setStatus(id,"WAITING_FOR_GATEWAY_CONFIG",System.currentTimeMillis(),"Gateway configuration missing.")
   return Result.failure()
  }
  dao.incrementAttempt(id,System.currentTimeMillis())
  dao.setStatus(id,"GATEWAY_SENDING",System.currentTimeMillis(),null)
  return try{
   val body=BodyCipher.decrypt(record.encryptedBody,record.bodyIv)
   val response=InternetGateway(endpoint,token).send(id,record.recipient,body)
   when{
    response.accepted->{dao.setStatus(id,"SENT_TO_GATEWAY",System.currentTimeMillis(),null);Result.success()}
    response.statusCode==408||response.statusCode==429||response.statusCode>=500->{
     dao.setStatus(id,"GATEWAY_RETRY_PENDING",System.currentTimeMillis(),"Temporary HTTP "+response.statusCode);Result.retry()}
    else->{dao.setStatus(id,"GATEWAY_REJECTED",System.currentTimeMillis(),"HTTP "+response.statusCode);Result.failure()}
   }
  }catch(e:IOException){
   dao.setStatus(id,"GATEWAY_RETRY_PENDING",System.currentTimeMillis(),"Network unavailable.");Result.retry()
  }catch(e:Exception){
   dao.setStatus(id,"GATEWAY_FAILED",System.currentTimeMillis(),e.message?:"Gateway error.");Result.failure()
  }
 }
 companion object{const val KEY_RECORD_ID="record_id";const val CHANNEL_INTERNET="INTERNET";const val PREFS="elimu_gateway_config"}
}
