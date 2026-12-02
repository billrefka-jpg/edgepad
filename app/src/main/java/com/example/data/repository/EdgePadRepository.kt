package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.EdgePadDao
import com.example.data.local.EdgePadDatabase
import com.example.data.local.EdgeZoneEntity
import com.example.data.local.LaunchHistoryEntity
import com.example.data.local.LauncherPadEntity
import com.example.data.local.PadSlotEntity
import com.example.data.local.PadWithSlots
import com.example.data.model.InstalledAppInfo
import com.example.data.model.ScreenEdge
import com.example.data.model.SlotActionType
import com.example.data.model.SystemShortcutAction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class EdgePadRepository(
    private val database: EdgePadDatabase,
    private val dao: EdgePadDao
) {
    private val seedMutex = Mutex()

    val padsWithSlots: Flow<List<PadWithSlots>> = dao.observePadsWithSlots()
    val edgeZones: Flow<List<EdgeZoneEntity>> = dao.observeEdgeZones()
    val recentLaunches: Flow<List<LaunchHistoryEntity>> = dao.observeRecentLaunches()

    suspend fun getPadsWithSlotsOnce(): List<PadWithSlots> = dao.getPadsWithSlotsOnce()
    suspend fun getEdgeZonesOnce(): List<EdgeZoneEntity> = dao.getEdgeZonesOnce()

    suspend fun seedDefaultsIfEmpty(installedApps: List<InstalledAppInfo>) {
        seedMutex.withLock {
            if (dao.getPadCount() > 0) return
            database.withTransaction {
                if (dao.getPadCount() > 0) return@withTransaction

                val mainPadId = dao.insertPad(
                    LauncherPadEntity(
                        name = "Quick Pad",
                        rows = 3,
                        columns = 3,
                        accentColorHex = 0xFF2EE6D6L,
                        isDefault = true
                    )
                )

                val toolsPadId = dao.insertPad(
                    LauncherPadEntity(
                        name = "System & Web",
                        rows = 3,
                        columns = 3,
                        accentColorHex = 0xFFFFB454L,
                        isDefault = false
                    )
                )

                // Populate Quick Pad with real installed apps on device + smart actions + sub-pad
                val appSlots = installedApps.take(5)
                appSlots.forEachIndexed { index, app ->
                    dao.upsertSlot(
                        PadSlotEntity(
                            padId = mainPadId,
                            slotIndex = index,
                            actionType = SlotActionType.APP,
                            label = app.label,
                            targetValue = app.packageName,
                            badgeColorHex = 0xFF2EE6D6L
                        )
                    )
                }

                // Fill remaining slots in Quick Pad (up to 9) with useful real system actions & Sub-Pad link
                val fallbackActions = listOf(
                    PadSlotEntity(
                        padId = mainPadId,
                        slotIndex = 5,
                        actionType = SlotActionType.SYSTEM_ACTION,
                        label = "Camera",
                        targetValue = SystemShortcutAction.CAMERA.key,
                        iconKey = SystemShortcutAction.CAMERA.key,
                        badgeColorHex = 0xFF60A5FAL
                    ),
                    PadSlotEntity(
                        padId = mainPadId,
                        slotIndex = 6,
                        actionType = SlotActionType.SYSTEM_ACTION,
                        label = "Flashlight",
                        targetValue = SystemShortcutAction.TORCH.key,
                        iconKey = SystemShortcutAction.TORCH.key,
                        badgeColorHex = 0xFFFFB454L
                    ),
                    PadSlotEntity(
                        padId = mainPadId,
                        slotIndex = 7,
                        actionType = SlotActionType.SYSTEM_ACTION,
                        label = "Settings",
                        targetValue = SystemShortcutAction.SETTINGS.key,
                        iconKey = SystemShortcutAction.SETTINGS.key,
                        badgeColorHex = 0xFFA78BFAL
                    ),
                    PadSlotEntity(
                        padId = mainPadId,
                        slotIndex = 8,
                        actionType = SlotActionType.SUB_PAD,
                        label = "System & Web",
                        targetValue = toolsPadId.toString(),
                        iconKey = "SUB_PAD",
                        badgeColorHex = 0xFFFFB454L
                    )
                )

                // Ensure any unassigned indices between appSlots.size and 8 get useful actions
                val usedIndices = appSlots.indices.toSet()
                fallbackActions.forEach { slot ->
                    if (slot.slotIndex !in usedIndices) {
                        dao.upsertSlot(slot)
                    }
                }
                if (appSlots.size < 5) {
                    val extras = listOf(
                        SystemShortcutAction.DIALER,
                        SystemShortcutAction.MESSAGES,
                        SystemShortcutAction.CALENDAR,
                        SystemShortcutAction.WIFI,
                        SystemShortcutAction.SEARCH
                    )
                    for (idx in appSlots.size until 5) {
                        val action = extras[idx]
                        dao.upsertSlot(
                            PadSlotEntity(
                                padId = mainPadId,
                                slotIndex = idx,
                                actionType = SlotActionType.SYSTEM_ACTION,
                                label = action.label,
                                targetValue = action.key,
                                iconKey = action.key,
                                badgeColorHex = 0xFF2EE6D6L
                            )
                        )
                    }
                }

                // Populate System & Web Sub-Pad
                val subPadDefaults = listOf(
                    PadSlotEntity(
                        padId = toolsPadId,
                        slotIndex = 0,
                        actionType = SlotActionType.SYSTEM_ACTION,
                        label = "Wi-Fi",
                        targetValue = SystemShortcutAction.WIFI.key,
                        iconKey = SystemShortcutAction.WIFI.key,
                        badgeColorHex = 0xFF2EE6D6L
                    ),
                    PadSlotEntity(
                        padId = toolsPadId,
                        slotIndex = 1,
                        actionType = SlotActionType.SYSTEM_ACTION,
                        label = "Bluetooth",
                        targetValue = SystemShortcutAction.BLUETOOTH.key,
                        iconKey = SystemShortcutAction.BLUETOOTH.key,
                        badgeColorHex = 0xFF60A5FAL
                    ),
                    PadSlotEntity(
                        padId = toolsPadId,
                        slotIndex = 2,
                        actionType = SlotActionType.SYSTEM_ACTION,
                        label = "Search",
                        targetValue = SystemShortcutAction.SEARCH.key,
                        iconKey = SystemShortcutAction.SEARCH.key,
                        badgeColorHex = 0xFF34D399L
                    ),
                    PadSlotEntity(
                        padId = toolsPadId,
                        slotIndex = 3,
                        actionType = SlotActionType.URL,
                        label = "Wikipedia",
                        targetValue = "https://www.wikipedia.org",
                        iconKey = "WEB",
                        badgeColorHex = 0xFFA78BFAL
                    ),
                    PadSlotEntity(
                        padId = toolsPadId,
                        slotIndex = 4,
                        actionType = SlotActionType.URL,
                        label = "News",
                        targetValue = "https://news.google.com",
                        iconKey = "WEB",
                        badgeColorHex = 0xFFFB7185L
                    ),
                    PadSlotEntity(
                        padId = toolsPadId,
                        slotIndex = 8,
                        actionType = SlotActionType.SUB_PAD,
                        label = "Quick Pad",
                        targetValue = mainPadId.toString(),
                        iconKey = "SUB_PAD",
                        badgeColorHex = 0xFF2EE6D6L
                    )
                )
                subPadDefaults.forEach { dao.upsertSlot(it) }

                // Default Edge Hotspots (Right Thumb + Left Edge + Bottom Right)
                dao.insertZone(
                    EdgeZoneEntity(
                        label = "Right Thumb",
                        edge = ScreenEdge.RIGHT,
                        positionPercent = 0.56f,
                        lengthPercent = 0.30f,
                        thicknessDp = 24,
                        targetPadId = mainPadId,
                        enabled = true,
                        colorHex = 0xFF2EE6D6L,
                        showIndicator = true
                    )
                )
                dao.insertZone(
                    EdgeZoneEntity(
                        label = "Left Edge",
                        edge = ScreenEdge.LEFT,
                        positionPercent = 0.52f,
                        lengthPercent = 0.28f,
                        thicknessDp = 22,
                        targetPadId = toolsPadId,
                        enabled = true,
                        colorHex = 0xFFFFB454L,
                        showIndicator = true
                    )
                )
                dao.insertZone(
                    EdgeZoneEntity(
                        label = "Bottom Quick",
                        edge = ScreenEdge.BOTTOM,
                        positionPercent = 0.78f,
                        lengthPercent = 0.24f,
                        thicknessDp = 20,
                        targetPadId = mainPadId,
                        enabled = false,
                        colorHex = 0xFFA78BFAL,
                        showIndicator = true
                    )
                )
            }
        }
    }

    suspend fun createPad(name: String, rows: Int, columns: Int, accentColorHex: Long): Long {
        return dao.insertPad(
            LauncherPadEntity(
                name = name.trim().ifEmpty { "Custom Pad" },
                rows = rows.coerceIn(2, 4),
                columns = columns.coerceIn(2, 4),
                accentColorHex = accentColorHex,
                isDefault = false
            )
        )
    }

    suspend fun updatePad(pad: LauncherPadEntity) {
        database.withTransaction {
            dao.updatePad(pad)
            dao.trimSlotsAbove(pad.id, pad.rows * pad.columns)
        }
    }

    suspend fun deletePad(padId: Long) {
        dao.deletePadById(padId)
    }

    suspend fun assignSlot(slot: PadSlotEntity) {
        dao.upsertSlot(slot)
    }

    suspend fun clearSlot(padId: Long, slotIndex: Int) {
        dao.deleteSlot(padId, slotIndex)
    }

    suspend fun createZone(zone: EdgeZoneEntity): Long = dao.insertZone(zone)

    suspend fun updateZone(zone: EdgeZoneEntity) = dao.updateZone(zone)

    suspend fun deleteZone(zoneId: Long) = dao.deleteZoneById(zoneId)

    suspend fun recordLaunch(entry: LaunchHistoryEntity) = dao.insertLaunchHistory(entry)

    suspend fun clearHistory() = dao.clearLaunchHistory()
}
