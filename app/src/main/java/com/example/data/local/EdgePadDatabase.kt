package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.example.data.model.ScreenEdge
import com.example.data.model.SlotActionType

class EdgePadTypeConverters {
    @TypeConverter
    fun fromScreenEdge(edge: ScreenEdge): String = edge.name

    @TypeConverter
    fun toScreenEdge(value: String): ScreenEdge =
        runCatching { ScreenEdge.valueOf(value) }.getOrDefault(ScreenEdge.RIGHT)

    @TypeConverter
    fun fromSlotActionType(type: SlotActionType): String = type.name

    @TypeConverter
    fun toSlotActionType(value: String): SlotActionType =
        runCatching { SlotActionType.valueOf(value) }.getOrDefault(SlotActionType.APP)
}

@Database(
    entities = [
        LauncherPadEntity::class,
        PadSlotEntity::class,
        EdgeZoneEntity::class,
        LaunchHistoryEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(EdgePadTypeConverters::class)
abstract class EdgePadDatabase : RoomDatabase() {
    abstract fun edgePadDao(): EdgePadDao

    companion object {
        @Volatile
        private var INSTANCE: EdgePadDatabase? = null

        fun getInstance(context: Context): EdgePadDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    EdgePadDatabase::class.java,
                    "edgepad_database"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
