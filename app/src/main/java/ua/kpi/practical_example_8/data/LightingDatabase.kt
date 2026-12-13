package ua.kpi.practical_example_8.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import ua.kpi.practical_example_7.model.LightingMode

class Converters {
    @TypeConverter
    fun fromMode(mode: LightingMode): String = mode.name

    @TypeConverter
    fun toMode(value: String): LightingMode = LightingMode.valueOf(value)
}

@Database(
    entities = [LampEntity::class, MeasurementEntity::class],
    version = 1,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class LightingDatabase : RoomDatabase() {
    abstract fun lampDao(): LampDao
    abstract fun measurementDao(): MeasurementDao

    companion object {
        @Volatile
        private var instance: LightingDatabase? = null

        fun get(context: Context): LightingDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    LightingDatabase::class.java,
                    "lighting.db"
                ).build().also { instance = it }
            }
    }
}
