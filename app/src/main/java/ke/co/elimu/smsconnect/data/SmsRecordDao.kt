package ke.co.elimu.smsconnect.data
import androidx.room.*
@Dao interface SmsRecordDao {
 @Insert(onConflict=OnConflictStrategy.ABORT) suspend fun insert(record: SmsRecord)
 @Update suspend fun update(record: SmsRecord)
 @Query("SELECT * FROM sms_records ORDER BY createdAt DESC LIMIT 200") suspend fun recent(): List<SmsRecord>
 @Query("SELECT * FROM sms_records WHERE id=:id LIMIT 1") suspend fun byId(id:String): SmsRecord?
 @Query("UPDATE sms_records SET status=:status, updatedAt=:updatedAt, lastError=:error WHERE id=:id") suspend fun setStatus(id:String,status:String,updatedAt:Long,error:String?)
 @Query("UPDATE sms_records SET attemptCount=attemptCount+1, updatedAt=:updatedAt WHERE id=:id") suspend fun incrementAttempt(id:String,updatedAt:Long)
}
