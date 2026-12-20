package ke.co.elimu.smsconnect.work
import android.content.Context
import androidx.work.*
import ke.co.elimu.smsconnect.data.SmsDatabase
import ke.co.elimu.smsconnect.gateway.InternetGateway
import ke.co.elimu.smsconnect.gateway.GatewayConfig
import ke.co.elimu.smsconnect.gateway.AdminAuth
import ke.co.elimu.smsconnect.security.BodyCipher
import java.io.IOException
import org.json.JSONObject
/** Dispatches queued messages once. Uncertain provider outcomes are terminal until reconciled. */
class GatewaySendWorker(context:Context,params:WorkerParameters):CoroutineWorker(context,params){
 override suspend fun doWork():Result{
  val id=inputData.getString(KEY_RECORD_ID)?:return Result.failure()
  val dao=SmsDatabase.get(applicationContext).records()
  val record=dao.byId(id)?:return Result.failure()
  if(record.channel!=CHANNEL_INTERNET)return Result.failure()
  if(record.status in setOf("PROVIDER_ACCEPTED","DELIVERED","GATEWAY_UNKNOWN"))return Result.success()
  val config=try{GatewayConfig.read(applicationContext)}catch(e:Exception){null}
  val freshToken=AdminAuth.freshAccessToken(applicationContext)
  if(config==null||freshToken==null){dao.setStatus(id,"GATEWAY_AUTH_REQUIRED",System.currentTimeMillis(),"Approved administrator session missing or expired.");return Result.failure()}
  dao.incrementAttempt(id,System.currentTimeMillis())
  dao.setStatus(id,"GATEWAY_SENDING",System.currentTimeMillis(),null)
  return try{
   val body=BodyCipher.decrypt(record.encryptedBody,record.bodyIv)
   val response=InternetGateway(config.endpoint,freshToken).send(id,record.recipient,body)
   when(response.statusCode){
    200->{dao.setStatus(id,"PROVIDER_ACCEPTED",System.currentTimeMillis(),null);Result.success()}
    202->{dao.setStatus(id,"GATEWAY_UNKNOWN",System.currentTimeMillis(),"Provider response uncertain; not automatically resent.");Result.success()}
    401,403->{dao.setStatus(id,"GATEWAY_AUTH_REQUIRED",System.currentTimeMillis(),"Refresh the ELIMU admin session.");Result.failure()}
    408,429->{dao.setStatus(id,"GATEWAY_RETRY_PENDING",System.currentTimeMillis(),"Temporary HTTP "+response.statusCode);Result.retry()}
    in 500..599->{dao.setStatus(id,"GATEWAY_RETRY_PENDING",System.currentTimeMillis(),"Gateway HTTP "+response.statusCode);Result.retry()}
    else->{dao.setStatus(id,"GATEWAY_REJECTED",System.currentTimeMillis(),"HTTP "+response.statusCode);Result.failure()}
   }
  }catch(e:IOException){
   dao.setStatus(id,"GATEWAY_UNKNOWN",System.currentTimeMillis(),"Network failed after submission began; reconcile before retry.");Result.success()
  }catch(e:Exception){
   dao.setStatus(id,"GATEWAY_FAILED",System.currentTimeMillis(),e.message?:"Gateway error.");Result.failure()
  }
 }
 companion object{const val KEY_RECORD_ID="record_id";const val CHANNEL_INTERNET="INTERNET"}
}
