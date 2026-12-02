package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Message
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.EdgePadApplication
import com.example.data.local.PadSlotEntity
import com.example.data.model.SlotActionType
import com.example.data.model.SystemShortcutAction

fun drawableToImageBitmap(drawable: Drawable, sizePx: Int = 128): ImageBitmap {
    val bmp = if (drawable is BitmapDrawable && drawable.bitmap != null) {
        drawable.bitmap
    } else {
        Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).also { bitmap ->
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, canvas.width, canvas.height)
            drawable.draw(canvas)
        }
    }
    return bmp.asImageBitmap()
}

fun systemActionIcon(action: SystemShortcutAction, isTorchOn: Boolean = false): ImageVector {
    return when (action) {
        SystemShortcutAction.SETTINGS -> Icons.Rounded.Settings
        SystemShortcutAction.WIFI -> Icons.Rounded.Wifi
        SystemShortcutAction.BLUETOOTH -> Icons.Rounded.Bluetooth
        SystemShortcutAction.CAMERA -> Icons.Rounded.CameraAlt
        SystemShortcutAction.TORCH -> if (isTorchOn) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff
        SystemShortcutAction.SEARCH -> Icons.Rounded.Search
        SystemShortcutAction.DIALER -> Icons.Rounded.Call
        SystemShortcutAction.CALENDAR -> Icons.Rounded.CalendarMonth
        SystemShortcutAction.MESSAGES -> Icons.AutoMirrored.Rounded.Message
    }
}

@Composable
fun SlotIconBadge(
    slot: PadSlotEntity,
    isTorchOn: Boolean = false,
    size: Dp = 36.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val appsRepo = remember(context) { (context.applicationContext as EdgePadApplication).installedAppsRepository }
    val appBitmap: ImageBitmap? = remember(slot.actionType, slot.targetValue) {
        if (slot.actionType == SlotActionType.APP) {
            appsRepo.getAppBitmap(slot.targetValue)?.asImageBitmap()
        } else {
            null
        }
    }

    if (appBitmap != null) {
        Image(
            bitmap = appBitmap,
            contentDescription = slot.label,
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(10.dp))
        )
    } else {
        val badgeColor = Color(slot.badgeColorHex)
        val vector = when (slot.actionType) {
            SlotActionType.APP -> Icons.Rounded.Apps
            SlotActionType.SUB_PAD -> Icons.Rounded.Dashboard
            SlotActionType.URL -> Icons.Rounded.Public
            SlotActionType.DIAL_CONTACT -> Icons.Rounded.Call
            SlotActionType.SYSTEM_ACTION -> systemActionIcon(
                SystemShortcutAction.fromKey(slot.targetValue),
                isTorchOn
            )
        }
        val activeTint = if (
            slot.actionType == SlotActionType.SYSTEM_ACTION &&
            slot.targetValue == SystemShortcutAction.TORCH.key &&
            isTorchOn
        ) {
            Color(0xFFFFB454)
        } else {
            badgeColor
        }

        Box(
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(11.dp))
                .background(activeTint.copy(alpha = 0.16f))
                .padding(6.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = vector,
                contentDescription = slot.label,
                tint = activeTint,
                modifier = Modifier.size(size * 0.6f)
            )
        }
    }
}
