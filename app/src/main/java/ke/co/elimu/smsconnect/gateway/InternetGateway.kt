package ke.co.elimu.smsconnect.gateway
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.URI
import java.util.concurrent.TimeUnit
/** Separate HTTPS channel. Server must authenticate and enforce Idempotency-Key. */
class InternetGateway(private val endpoint:String,private val bearerToken:String,
 private val client:OkHttpClient=OkHttpClient.Builder().connectTimeout(15,TimeUnit.SECONDS)
  .readTimeout(30,TimeUnit.SECONDS).callTimeout(45,TimeUnit.SECONDS).build()){
 data class Result(val accepted:Boolean,val statusCode:Int,val response:String)
 fun send(messageId:String,recipient:String,message:String):Result{
  val uri=URI(endpoint)
  require(uri.scheme.equals("https",true)&&!uri.host.isNullOrBlank()){ "Gateway must use HTTPS." }
  require(bearerToken.isNotBlank()){ "Gateway credential is not configured." }
  val json=JSONObject().put("messageId",messageId).put("recipient",recipient).put("message",message).toString()
  val req=Request.Builder().url(endpoint).header("Authorization","Bearer "+bearerToken)
   .header("Idempotency-Key",messageId)
   .post(json.toRequestBody("application/json; charset=utf-8".toMediaType())).build()
  return client.newCall(req).execute().use { res -> Result(res.isSuccessful,res.code,res.body?.string().orEmpty().take(2000)) }
 }
}
