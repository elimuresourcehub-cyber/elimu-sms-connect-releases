package ke.co.elimu.smsconnect.gateway

import android.content.Context
import ke.co.elimu.smsconnect.security.BodyCipher

/** Stores gateway endpoint and bearer credential as Keystore-encrypted values, never plaintext. */
object GatewayConfig {
    private const val PREFS = "elimu_gateway_secure_config"
    data class Values(val endpoint: String, val token: String)

    fun save(context: Context, endpoint: String, token: String) {
        val uri = java.net.URI(endpoint)
        require(uri.scheme.equals("https", true) && !uri.host.isNullOrBlank()) {
            "Gateway endpoint must be HTTPS."
        }
        require(token.isNotBlank()) { "Gateway token cannot be blank." }
        val e = BodyCipher.encrypt(endpoint)
        val t = BodyCipher.encrypt(token)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("endpoint_cipher", e.ciphertext).putString("endpoint_iv", e.iv)
            .putString("token_cipher", t.ciphertext).putString("token_iv", t.iv)
            .apply()
    }

    fun read(context: Context): Values? {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val ec = p.getString("endpoint_cipher", null) ?: return null
        val ei = p.getString("endpoint_iv", null) ?: return null
        val tc = p.getString("token_cipher", null) ?: return null
        val ti = p.getString("token_iv", null) ?: return null
        return Values(BodyCipher.decrypt(ec, ei), BodyCipher.decrypt(tc, ti))
    }
}
