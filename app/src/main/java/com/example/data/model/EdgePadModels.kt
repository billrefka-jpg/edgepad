package com.example.data.model

import android.graphics.drawable.Drawable

enum class ScreenEdge(val displayName: String) {
    LEFT("Left Edge"),
    RIGHT("Right Edge"),
    BOTTOM("Bottom Edge")
}

enum class SlotActionType(val displayName: String) {
    APP("App"),
    SYSTEM_ACTION("Quick Action"),
    URL("Web Link"),
    DIAL_CONTACT("Quick Dial"),
    SUB_PAD("Sub-Pad")
}

enum class GestureMode(val title: String, val description: String) {
    HYBRID(
        title = "Smart Hybrid",
        description = "Release on any tile to launch immediately, or release on the edge handle to pin open & tap."
    ),
    HOLD_AND_RELEASE(
        title = "Swipe & Release",
        description = "Classic SwipePad style: drag from edge to a tile and lift your finger in one motion."
    ),
    FLICK_AND_TAP(
        title = "Flick & Tap",
        description = "Zone Launcher style: swipe inward to open the pad, then tap any tile to launch."
    )
}

enum class SystemShortcutAction(val key: String, val label: String) {
    SETTINGS("SETTINGS", "Settings"),
    WIFI("WIFI", "Wi-Fi"),
    BLUETOOTH("BLUETOOTH", "Bluetooth"),
    CAMERA("CAMERA", "Camera"),
    TORCH("TORCH", "Flashlight"),
    SEARCH("SEARCH", "Web Search"),
    DIALER("DIALER", "Phone"),
    CALENDAR("CALENDAR", "Calendar"),
    MESSAGES("MESSAGES", "Messages");

    companion object {
        fun fromKey(key: String): SystemShortcutAction =
            entries.firstOrNull { it.key == key } ?: SETTINGS
    }
}

data class InstalledAppInfo(
    val packageName: String,
    val activityName: String,
    val label: String,
    val icon: Drawable?
)
