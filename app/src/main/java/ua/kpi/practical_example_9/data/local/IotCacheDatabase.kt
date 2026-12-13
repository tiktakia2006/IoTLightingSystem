package ua.kpi.practical_example_9.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [LampCacheEntity::class, CacheMetaEntity::class],
    version = 1,
    exportSchema = true
)
abstract class IotCacheDatabase : RoomDatabase() {
    abstract fun lampCacheDao(): LampCacheDao
    abstract fun cacheMetaDao(): CacheMetaDao

    companion object {
        const val FILE_NAME = "iot_cache.db"

        @Volatile
        private var instance: IotCacheDatabase? = null

        fun get(context: Context): IotCacheDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    IotCacheDatabase::class.java,
                    FILE_NAME
                ).build().also { instance = it }
            }
    }
}
