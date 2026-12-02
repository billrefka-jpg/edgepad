package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.example.data.model.ScreenEdge
import com.example.data.model.SlotActionType

@Entity(tableName = "pads")
data class LauncherPadEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val rows: Int = 3,
    val columns: Int = 3,
    val accentColorHex: Long = 0xFF2EE6D6L,
    val isDefault: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "pad_slots",
    foreignKeys = [
        ForeignKey(
            entity = LauncherPadEntity::class,
            parentColumns = ["id"],
            childColumns = ["padId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["padId", "slotIndex"], unique = true)]
)
data class PadSlotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val padId: Long,
    val slotIndex: Int,
    val actionType: SlotActionType,
    val label: String,
    val targetValue: String,
    val iconKey: String = "",
    val badgeColorHex: Long = 0xFF2EE6D6L
)

@Entity(tableName = "edge_zones")
data class EdgeZoneEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val edge: ScreenEdge,
    val positionPercent: Float = 0.52f,
    val lengthPercent: Float = 0.28f,
    val thicknessDp: Int = 22,
    val targetPadId: Long,
    val enabled: Boolean = true,
    val colorHex: Long = 0xFF2EE6D6L,
    val showIndicator: Boolean = true
)

@Entity(tableName = "launch_history")
data class LaunchHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val actionType: SlotActionType,
    val targetValue: String,
    val iconKey: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

data class PadWithSlots(
    @Embedded val pad: LauncherPadEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "padId"
    )
    val slots: List<PadSlotEntity>
)
