package ke.co.elimu.smsconnect.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "sms_records")
data class SmsRecord(
    @PrimaryKey val id: String,
    val recipient: String,
    val encryptedBody: String,
    val bodyIv: String,
    val channel: String,
    val status: String,
    val createdAt: Long,
    val updatedAt: Long,
    val partCount: Int = 1,
    val sentPartsJson: String = "[]",
    val deliveredPartsJson: String = "[]",
    val attemptCount: Int = 0,
    val lastError: String? = null
)
