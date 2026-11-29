package app.finitude.ledger.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        TaskEntity::class,
        ProjectEntity::class,
        DoneEntryEntity::class,
        FailContractEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(FinitudeConverters::class)
abstract class FinitudeDatabase : RoomDatabase() {
    abstract fun finitudeDao(): FinitudeDao

    companion object {
        @Volatile
        private var INSTANCE: FinitudeDatabase? = null

        fun getInstance(context: Context): FinitudeDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    FinitudeDatabase::class.java,
                    "finitude_ledger.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
