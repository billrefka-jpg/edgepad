package com.example.launcher

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.provider.MediaStore
import android.provider.Settings
import com.example.data.local.LaunchHistoryEntity
import com.example.data.local.PadSlotEntity
import com.example.data.model.SlotActionType
import com.example.data.model.SystemShortcutAction
import com.example.data.repository.EdgePadRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface LaunchOutcome {
    data class Launched(val label: String) : LaunchOutcome
    data class SwitchSubPad(val targetPadId: Long) : LaunchOutcome
    data class ToggledTorch(val enabled: Boolean) : LaunchOutcome
    data class Failed(val message: String) : LaunchOutcome
}

class ActionExecutor(
    private val context: Context,
    private val repository: EdgePadRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _isTorchOn = MutableStateFlow(false)
    val isTorchOn: StateFlow<Boolean> = _isTorchOn.asStateFlow()

    fun execute(slot: PadSlotEntity): LaunchOutcome {
        val outcome = when (slot.actionType) {
            SlotActionType.SUB_PAD -> {
                val targetId = slot.targetValue.toLongOrNull()
                if (targetId != null) {
                    LaunchOutcome.SwitchSubPad(targetId)
                } else {
                    LaunchOutcome.Failed("Target pad no longer exists")
                }
            }
            SlotActionType.APP -> launchPackage(slot.targetValue, slot.label)
            SlotActionType.URL -> launchUrl(slot.targetValue, slot.label)
            SlotActionType.DIAL_CONTACT -> launchDialer(slot.targetValue, slot.label)
            SlotActionType.SYSTEM_ACTION -> executeSystemAction(
                SystemShortcutAction.fromKey(slot.targetValue)
            )
        }

        if (outcome is LaunchOutcome.Launched || outcome is LaunchOutcome.ToggledTorch) {
            scope.launch {
                repository.recordLaunch(
                    LaunchHistoryEntity(
                        label = slot.label,
                        actionType = slot.actionType,
                        targetValue = slot.targetValue,
                        iconKey = slot.iconKey
                    )
                )
            }
        }
        return outcome
    }

    private fun launchPackage(packageName: String, label: String): LaunchOutcome {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName)
            ?: return LaunchOutcome.Failed("$label is not installed on this device")
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        return runCatching {
            context.startActivity(intent)
            LaunchOutcome.Launched(label)
        }.getOrElse {
            LaunchOutcome.Failed("Unable to open $label")
        }
    }

    private fun launchUrl(rawUrl: String, label: String): LaunchOutcome {
        val normalized = if (rawUrl.startsWith("http://") || rawUrl.startsWith("https://")) {
            rawUrl
        } else {
            "https://$rawUrl"
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(normalized)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            LaunchOutcome.Launched(label)
        }.getOrElse {
            LaunchOutcome.Failed("No browser available for $normalized")
        }
    }

    private fun launchDialer(number: String, label: String): LaunchOutcome {
        val clean = number.trim()
        val uri = if (clean.startsWith("tel:")) Uri.parse(clean) else Uri.parse("tel:$clean")
        val intent = Intent(Intent.ACTION_DIAL, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            LaunchOutcome.Launched(label)
        }.getOrElse {
            LaunchOutcome.Failed("Unable to open dialer")
        }
    }

    private fun executeSystemAction(action: SystemShortcutAction): LaunchOutcome {
        if (action == SystemShortcutAction.TORCH) {
            return toggleTorch()
        }

        val intent = when (action) {
            SystemShortcutAction.SETTINGS -> Intent(Settings.ACTION_SETTINGS)
            SystemShortcutAction.WIFI -> Intent(Settings.ACTION_WIFI_SETTINGS)
            SystemShortcutAction.BLUETOOTH -> Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
            SystemShortcutAction.CAMERA -> Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
            SystemShortcutAction.SEARCH -> Intent(Intent.ACTION_WEB_SEARCH)
            SystemShortcutAction.DIALER -> Intent(Intent.ACTION_DIAL)
            SystemShortcutAction.CALENDAR -> Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_APP_CALENDAR)
            }
            SystemShortcutAction.MESSAGES -> Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_APP_MESSAGING)
            }
            SystemShortcutAction.TORCH -> Intent()
        }.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return runCatching {
            context.startActivity(intent)
            LaunchOutcome.Launched(action.label)
        }.getOrElse {
            if (action == SystemShortcutAction.SEARCH) {
                launchUrl("https://www.google.com", "Web Search")
            } else {
                LaunchOutcome.Failed("No handler available for ${action.label}")
            }
        }
    }

    private fun toggleTorch(): LaunchOutcome {
        val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            ?: return LaunchOutcome.Failed("Flashlight unavailable")
        return runCatching {
            val backCameraId = cameraManager.cameraIdList.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val lensFacing = chars.get(CameraCharacteristics.LENS_FACING)
                hasFlash && lensFacing == CameraCharacteristics.LENS_FACING_BACK
            } ?: cameraManager.cameraIdList.firstOrNull { id ->
                cameraManager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return LaunchOutcome.Failed("No camera flash found on this device")

            val nextState = !_isTorchOn.value
            cameraManager.setTorchMode(backCameraId, nextState)
            _isTorchOn.value = nextState
            LaunchOutcome.ToggledTorch(nextState)
        }.getOrElse {
            LaunchOutcome.Failed("Could not toggle flashlight")
        }
    }
}
