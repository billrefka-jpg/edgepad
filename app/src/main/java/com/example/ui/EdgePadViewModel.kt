package com.example.ui

import android.app.Application
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.EdgePadApplication
import com.example.data.local.EdgeZoneEntity
import com.example.data.local.LaunchHistoryEntity
import com.example.data.local.LauncherPadEntity
import com.example.data.local.PadSlotEntity
import com.example.data.local.PadWithSlots
import com.example.data.model.GestureMode
import com.example.data.model.InstalledAppInfo
import com.example.data.model.ScreenEdge
import com.example.data.model.SlotActionType
import com.example.data.preferences.EdgePadSettings
import com.example.launcher.LaunchOutcome
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class EdgePadUiState(
    val isLoading: Boolean = true,
    val padsWithSlots: List<PadWithSlots> = emptyList(),
    val edgeZones: List<EdgeZoneEntity> = emptyList(),
    val recentLaunches: List<LaunchHistoryEntity> = emptyList(),
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val settings: EdgePadSettings = EdgePadSettings(),
    val isTorchOn: Boolean = false,
    val selectedPadId: Long? = null,
    val canDrawOverlays: Boolean = false,
    val statusMessage: String? = null
)

class EdgePadViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as EdgePadApplication
    private val repository = app.repository
    private val settingsRepo = app.settingsRepository
    private val appsRepo = app.installedAppsRepository
    private val actionExecutor = app.actionExecutor

    private val selectedPadIdFlow = MutableStateFlow<Long?>(null)
    private val canDrawOverlaysFlow = MutableStateFlow(Settings.canDrawOverlays(application))
    private val statusMessageFlow = MutableStateFlow<String?>(null)
    private val isInitializedFlow = MutableStateFlow(false)

    val uiState: StateFlow<EdgePadUiState> = combine(
        repository.padsWithSlots,
        repository.edgeZones,
        repository.recentLaunches,
        appsRepo.apps,
        settingsRepo.settingsFlow,
        actionExecutor.isTorchOn,
        selectedPadIdFlow,
        canDrawOverlaysFlow,
        statusMessageFlow,
        isInitializedFlow
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val pads = values[0] as List<PadWithSlots>
        @Suppress("UNCHECKED_CAST")
        val zones = values[1] as List<EdgeZoneEntity>
        @Suppress("UNCHECKED_CAST")
        val launches = values[2] as List<LaunchHistoryEntity>
        @Suppress("UNCHECKED_CAST")
        val apps = values[3] as List<InstalledAppInfo>
        val settings = values[4] as EdgePadSettings
        val torchOn = values[5] as Boolean
        val selectedPadId = values[6] as Long?
        val canDrawOverlays = values[7] as Boolean
        val statusMsg = values[8] as String?
        val initialized = values[9] as Boolean

        val resolvedPadId = selectedPadId?.takeIf { id -> pads.any { it.pad.id == id } }
            ?: pads.firstOrNull()?.pad?.id

        EdgePadUiState(
            isLoading = !initialized && pads.isEmpty(),
            padsWithSlots = pads,
            edgeZones = zones,
            recentLaunches = launches,
            installedApps = apps,
            settings = settings,
            isTorchOn = torchOn,
            selectedPadId = resolvedPadId,
            canDrawOverlays = canDrawOverlays,
            statusMessage = statusMsg
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = EdgePadUiState()
    )

    init {
        viewModelScope.launch {
            val apps = appsRepo.refresh()
            repository.seedDefaultsIfEmpty(apps)
            isInitializedFlow.value = true
        }
    }

    fun refreshPermissionsAndApps() {
        canDrawOverlaysFlow.value = Settings.canDrawOverlays(app)
        viewModelScope.launch {
            appsRepo.refresh()
        }
    }

    fun selectPadForEditing(padId: Long) {
        selectedPadIdFlow.value = padId
    }

    fun createPad(name: String, rows: Int, columns: Int, accentColorHex: Long) {
        viewModelScope.launch {
            val id = repository.createPad(name, rows, columns, accentColorHex)
            selectedPadIdFlow.value = id
            statusMessageFlow.value = "Created pad \"$name\""
        }
    }

    fun updatePad(pad: LauncherPadEntity) {
        viewModelScope.launch {
            repository.updatePad(pad)
        }
    }

    fun deletePad(padId: Long) {
        viewModelScope.launch {
            repository.deletePad(padId)
            if (selectedPadIdFlow.value == padId) {
                selectedPadIdFlow.value = null
            }
            statusMessageFlow.value = "Pad removed"
        }
    }

    fun assignSlot(
        padId: Long,
        slotIndex: Int,
        actionType: SlotActionType,
        label: String,
        targetValue: String,
        iconKey: String,
        badgeColorHex: Long
    ) {
        viewModelScope.launch {
            repository.assignSlot(
                PadSlotEntity(
                    padId = padId,
                    slotIndex = slotIndex,
                    actionType = actionType,
                    label = label.trim().ifEmpty { "Shortcut" },
                    targetValue = targetValue,
                    iconKey = iconKey,
                    badgeColorHex = badgeColorHex
                )
            )
        }
    }

    fun clearSlot(padId: Long, slotIndex: Int) {
        viewModelScope.launch {
            repository.clearSlot(padId, slotIndex)
        }
    }

    fun createZone(label: String, edge: ScreenEdge, targetPadId: Long, colorHex: Long) {
        viewModelScope.launch {
            repository.createZone(
                EdgeZoneEntity(
                    label = label.trim().ifEmpty { edge.displayName },
                    edge = edge,
                    positionPercent = 0.5f,
                    lengthPercent = 0.28f,
                    thicknessDp = 24,
                    targetPadId = targetPadId,
                    enabled = true,
                    colorHex = colorHex,
                    showIndicator = true
                )
            )
            statusMessageFlow.value = "Added ${edge.displayName} hotspot"
        }
    }

    fun updateZone(zone: EdgeZoneEntity) {
        viewModelScope.launch {
            repository.updateZone(zone)
        }
    }

    fun deleteZone(zoneId: Long) {
        viewModelScope.launch {
            repository.deleteZone(zoneId)
            statusMessageFlow.value = "Hotspot removed"
        }
    }

    fun executeSlot(slot: PadSlotEntity): LaunchOutcome {
        val outcome = actionExecutor.execute(slot)
        when (outcome) {
            is LaunchOutcome.Failed -> statusMessageFlow.value = outcome.message
            is LaunchOutcome.ToggledTorch -> {
                statusMessageFlow.value = if (outcome.enabled) "Flashlight turned on" else "Flashlight turned off"
            }
            is LaunchOutcome.Launched -> {
                statusMessageFlow.value = "Launched ${outcome.label}"
            }
            is LaunchOutcome.SwitchSubPad -> Unit
        }
        return outcome
    }

    fun executeHistoryItem(item: LaunchHistoryEntity) {
        val syntheticSlot = PadSlotEntity(
            padId = 0,
            slotIndex = 0,
            actionType = item.actionType,
            label = item.label,
            targetValue = item.targetValue,
            iconKey = item.iconKey
        )
        executeSlot(syntheticSlot)
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearHistory()
        }
    }

    fun setGestureMode(mode: GestureMode) {
        viewModelScope.launch { settingsRepo.setGestureMode(mode) }
    }

    fun setSwipeThresholdDp(dp: Float) {
        viewModelScope.launch { settingsRepo.setSwipeThresholdDp(dp) }
    }

    fun setPadScale(scale: Float) {
        viewModelScope.launch { settingsRepo.setPadScale(scale) }
    }

    fun setPadOpacity(opacity: Float) {
        viewModelScope.launch { settingsRepo.setPadOpacity(opacity) }
    }

    fun setShowLabels(show: Boolean) {
        viewModelScope.launch { settingsRepo.setShowLabels(show) }
    }

    fun setHapticFeedback(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setHapticFeedback(enabled) }
    }

    fun setAggressiveEdgeCapture(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setAggressiveEdgeCapture(enabled) }
    }

    fun setDarkMode(dark: Boolean) {
        viewModelScope.launch { settingsRepo.setDarkMode(dark) }
    }

    fun setSystemOverlayActive(active: Boolean) {
        viewModelScope.launch { settingsRepo.setSystemOverlayActive(active) }
    }

    fun postMessage(msg: String) {
        statusMessageFlow.value = msg
    }

    fun clearStatusMessage() {
        statusMessageFlow.value = null
    }
}
