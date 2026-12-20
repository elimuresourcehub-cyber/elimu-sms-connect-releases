package ke.co.elimu.smsconnect

/** Normalizes Kenyan local numbers and international E.164 recipients. */
object PhoneNumbers {
    private val e164 = Regex("^\\+[1-9][0-9]{7,14}$")

    fun normalize(raw: String): String? {
        val value = raw.trim().replace(Regex("[\\s().-]"), "")
        val normalized = when {
            value.matches(Regex("^0[17][0-9]{8}$")) -> "+254" + value.drop(1)
            value.matches(Regex("^254[17][0-9]{8}$")) -> "+$value"
            value.matches(Regex("^[1-9][0-9]{7,14}$")) -> "+$value"
            else -> value
        }
        return normalized.takeIf { e164.matches(it) }
    }

    fun parseList(raw: String): List<String> =
        raw.split(Regex("[,;\\n\\r]+"))
            .mapNotNull(::normalize)
            .distinct()
            .take(100)
}
