package ke.co.elimu.smsconnect.data
import android.content.Context
import androidx.room.*
@Database(entities=[SmsRecord::class],version=1,exportSchema=false)
abstract class SmsDatabase:RoomDatabase(){
 abstract fun records():SmsRecordDao
 companion object {
  @Volatile private var INSTANCE:SmsDatabase?=null
  fun get(context:Context):SmsDatabase=INSTANCE?: synchronized(this){
   INSTANCE?:Room.databaseBuilder(context.applicationContext,SmsDatabase::class.java,"elimu_sms.db").build().also{INSTANCE=it}
  }
 }
}
