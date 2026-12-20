package ke.co.elimu.smsconnect.gateway

import android.content.Context
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Supabase Auth sign-in plus server-side owner/approved-admin verification. */
object AdminAuth {
    private const val SUPABASE_URL = "https://lrdpkvfkfbggpoivuujz.supabase.co"
    // Publishable key only; never put a service-role key in the Android app.
    private const val PUBLISHABLE_KEY = "sb_publishable_FEmnZnORmFdfx4ShHkQQXA_bufs1BDs"
    private val jsonType = "application/json; charset=utf-8".toMediaType()
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .build()

    data class Session(val accessToken: String, val refreshToken: String, val expiresAtMillis: Long)

    fun requestPasswordReset(email: String) {
        require(email.isNotBlank()) { "Enter your registered administrator email." }
        val redirect = "ke.co.elimu.smsconnect://auth/recovery"
        val url = "$SUPABASE_URL/auth/v1/recover?redirect_to=" + java.net.URLEncoder.encode(redirect, "UTF-8")
        request(url, JSONObject().put("email", email.trim()).toString(), null)
    }

    fun updatePassword(recoveryAccessToken: String, newPassword: String) {
        require(newPassword.length >= 10) { "Use at least 10 characters for your new password." }
        requestPut("$SUPABASE_URL/auth/v1/user", JSONObject().put("password", newPassword).toString(), recoveryAccessToken)
    }

    fun signIn(email: String, password: String): Session {
        require(email.isNotBlank() && password.isNotBlank()) { "Enter your administrator email and password." }
        val payload = JSONObject().put("email", email.trim()).put("password", password).toString()
        val result = request(
            "$SUPABASE_URL/auth/v1/token?grant_type=password",
            payload,
            null
        )
        val session = parseSession(result)
        verifyAdministrator(session.accessToken)
        return session
    }

    fun restore(context: Context): Boolean {
        val saved = GatewayConfig.read(context) ?: return false
        return try {
            val session = if (saved.expiresAtMillis > System.currentTimeMillis() + 60_000L) {
                Session(saved.token, saved.refreshToken.orEmpty(), saved.expiresAtMillis)
            } else {
                refresh(saved.refreshToken ?: throw IOException("Session expired. Sign in again."))
            }
            verifyAdministrator(session.accessToken)
            GatewayConfig.saveSession(context, saved.endpoint, session.accessToken, session.refreshToken, session.expiresAtMillis)
            true
        } catch (_: Exception) {
            GatewayConfig.clear(context)
            false
        }
    }

    fun freshAccessToken(context: Context): String? {
        val saved = GatewayConfig.read(context) ?: return null
        return try {
            val session = if (saved.expiresAtMillis > System.currentTimeMillis() + 60_000L) {
                Session(saved.token, saved.refreshToken.orEmpty(), saved.expiresAtMillis)
            } else {
                refresh(saved.refreshToken ?: throw IOException("Session expired."))
            }
            verifyAdministrator(session.accessToken)
            GatewayConfig.saveSession(context, saved.endpoint, session.accessToken, session.refreshToken, session.expiresAtMillis)
            session.accessToken
        } catch (_: Exception) {
            GatewayConfig.clear(context)
            null
        }
    }

    private fun refresh(refreshToken: String): Session {
        val payload = JSONObject().put("refresh_token", refreshToken).toString()
        return parseSession(request("$SUPABASE_URL/auth/v1/token?grant_type=refresh_token", payload, null))
    }

    private fun verifyAdministrator(accessToken: String) {
        val response = request("$SUPABASE_URL/rest/v1/rpc/sms_admin_list_devices", "{}", accessToken)
        // A successful response proves the database function accepted auth.uid()
        // against app_owner_accounts or approved user_roles.
        if (response.isBlank()) return
    }

    private fun request(url: String, payload: String, accessToken: String?): String {
        val builder = Request.Builder().url(url)
            .header("apikey", PUBLISHABLE_KEY)
            .header("Accept", "application/json")
            .post(payload.toRequestBody(jsonType))
        if (accessToken != null) builder.header("Authorization", "Bearer $accessToken")
        return client.newCall(builder.build()).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val message = try { JSONObject(body).optString("message") } catch (_: Exception) { "" }
                throw IOException(message.ifBlank { "Administrator authentication failed (HTTP ${response.code})." })
            }
            body
        }
    }

    private fun requestPut(url: String, payload: String, accessToken: String): String {
        val builder = Request.Builder().url(url)
            .header("apikey", PUBLISHABLE_KEY)
            .header("Authorization", "Bearer $accessToken")
            .header("Accept", "application/json")
            .put(payload.toRequestBody(jsonType))
        return client.newCall(builder.build()).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val message = try { JSONObject(body).optString("message") } catch (_: Exception) { "" }
                throw IOException(message.ifBlank { "Password update failed (HTTP " + response.code + ")." })
            }
            body
        }
    }

    private fun parseSession(json: String): Session {
        val obj = JSONObject(json)
        val access = obj.optString("access_token")
        val refresh = obj.optString("refresh_token")
        val expiresIn = obj.optLong("expires_in", 3600L)
        require(access.isNotBlank() && refresh.isNotBlank()) { "Supabase did not return a valid session." }
        val expiresAt = if (obj.has("expires_at")) obj.optLong("expires_at") * 1000L
            else System.currentTimeMillis() + expiresIn * 1000L
        return Session(access, refresh, expiresAt)
    }
}
