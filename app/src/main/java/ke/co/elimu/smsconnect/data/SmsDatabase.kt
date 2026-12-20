package ke.co.elimu.smsconnect.data
import android.content.Context
import androidx.room.*
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.room.migration.Migration

@Database(entities=[SmsRecord::class],version=2,exportSchema=false)
abstract class SmsDatabase:RoomDatabase(){
 abstract fun records():SmsRecordDao
 companion object {
  private val MIGRATION_1_2=object:Migration(1,2){
   override fun migrate(db:SupportSQLiteDatabase){
    db.execSQL("ALTER TABLE sms_records ADD COLUMN partCount INTEGER NOT NULL DEFAULT 1")
    db.execSQL("ALTER TABLE sms_records ADD COLUMN sentPartsJson TEXT NOT NULL DEFAULT '[]'")
    db.execSQL("ALTER TABLE sms_records ADD COLUMN deliveredPartsJson TEXT NOT NULL DEFAULT '[]'")
   }
  }
  @Volatile private var INSTANCE:SmsDatabase?=null
  fun get(context:Context):SmsDatabase=INSTANCE?: synchronized(this){
   INSTANCE?:Room.databaseBuilder(context.applicationContext,SmsDatabase::class.java,"elimu_sms.db")
    .addMigrations(MIGRATION_1_2).build().also{INSTANCE=it}
  }
 }
}
