package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface EdgePadDao {
    @Transaction
    @Query("SELECT * FROM pads ORDER BY isDefault DESC, createdAt ASC")
    fun observePadsWithSlots(): Flow<List<PadWithSlots>>

    @Transaction
    @Query("SELECT * FROM pads ORDER BY isDefault DESC, createdAt ASC")
    suspend fun getPadsWithSlotsOnce(): List<PadWithSlots>

    @Query("SELECT COUNT(*) FROM pads")
    suspend fun getPadCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPad(pad: LauncherPadEntity): Long

    @Update
    suspend fun updatePad(pad: LauncherPadEntity)

    @Query("DELETE FROM pads WHERE id = :padId")
    suspend fun deletePadById(padId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSlot(slot: PadSlotEntity): Long

    @Query("DELETE FROM pad_slots WHERE padId = :padId AND slotIndex = :slotIndex")
    suspend fun deleteSlot(padId: Long, slotIndex: Int)

    @Query("DELETE FROM pad_slots WHERE padId = :padId AND slotIndex >= :maxSlots")
    suspend fun trimSlotsAbove(padId: Long, maxSlots: Int)

    @Query("SELECT * FROM edge_zones ORDER BY id ASC")
    fun observeEdgeZones(): Flow<List<EdgeZoneEntity>>

    @Query("SELECT * FROM edge_zones ORDER BY id ASC")
    suspend fun getEdgeZonesOnce(): List<EdgeZoneEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertZone(zone: EdgeZoneEntity): Long

    @Update
    suspend fun updateZone(zone: EdgeZoneEntity)

    @Query("DELETE FROM edge_zones WHERE id = :zoneId")
    suspend fun deleteZoneById(zoneId: Long)

    @Query("SELECT * FROM launch_history ORDER BY timestamp DESC LIMIT 12")
    fun observeRecentLaunches(): Flow<List<LaunchHistoryEntity>>

    @Insert
    suspend fun insertLaunchHistory(entry: LaunchHistoryEntity)

    @Query("DELETE FROM launch_history")
    suspend fun clearLaunchHistory()
}
