package ke.co.elimu.smsconnect.gateway

import android.content.Context
import ke.co.elimu.smsconnect.security.BodyCipher

/** Stores endpoint and Supabase session tokens encrypted with Android Keystore AES-GCM. */
object GatewayConfig {
    private const val PREFS = "elimu_gateway_secure_config"
    data class Values(
        val endpoint: String,
        val token: String,
        val refreshToken: String? = null,
        val expiresAtMillis: Long = 0L
    )

    fun saveSession(context: Context, endpoint: String, accessToken: String, refreshToken: String, expiresAtMillis: Long) {
        val uri = java.net.URI(endpoint)
        require(uri.scheme.equals("https", true) && !uri.host.isNullOrBlank()) { "Gateway endpoint must be HTTPS." }
        require(accessToken.isNotBlank() && refreshToken.isNotBlank()) { "A valid administrator session is required." }
        val e = BodyCipher.encrypt(endpoint)
        val a = BodyCipher.encrypt(accessToken)
        val r = BodyCipher.encrypt(refreshToken)
        val committed = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("endpoint_cipher", e.ciphertext).putString("endpoint_iv", e.iv)
            .putString("token_cipher", a.ciphertext).putString("token_iv", a.iv)
            .putString("refresh_cipher", r.ciphertext).putString("refresh_iv", r.iv)
            .putLong("expires_at", expiresAtMillis).commit()
        check(committed) { "Could not securely save administrator session." }
    }

    fun read(context: Context): Values? {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val ec = p.getString("endpoint_cipher", null) ?: return null
        val ei = p.getString("endpoint_iv", null) ?: return null
        val tc = p.getString("token_cipher", null) ?: return null
        val ti = p.getString("token_iv", null) ?: return null
        val rc = p.getString("refresh_cipher", null)
        val ri = p.getString("refresh_iv", null)
        val refresh = if (rc != null && ri != null) BodyCipher.decrypt(rc, ri) else null
        return Values(
            BodyCipher.decrypt(ec, ei),
            BodyCipher.decrypt(tc, ti),
            refresh,
            p.getLong("expires_at", 0L)
        )
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().commit()
    }
}
