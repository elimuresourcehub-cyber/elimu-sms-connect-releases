package ke.co.elimu.smsconnect

object PhoneNumbers {
    private val valid = Regex("^\\+?[1-9][0-9]{7,14}$")

    fun normalize(raw: String): String? {
        val value = raw.trim().replace(Regex("[\\s().-]"), "")
        return value.takeIf { valid.matches(it) }
    }

    fun parseList(raw: String): List<String> =
        raw.split(Regex("[,;\\n\\r]+"))
            .mapNotNull(::normalize)
            .distinct()
            .take(100)
}
