package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.GestureMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.edgePadDataStore: DataStore<Preferences> by preferencesDataStore(name = "edgepad_settings")

data class EdgePadSettings(
    val gestureMode: GestureMode = GestureMode.HYBRID,
    val swipeThresholdDp: Float = 10f,
    val padScale: Float = 1.15f,
    val padOpacity: Float = 0.94f,
    val showLabels: Boolean = true,
    val hapticFeedback: Boolean = true,
    val aggressiveEdgeCapture: Boolean = true,
    val darkMode: Boolean = true,
    val systemOverlayActive: Boolean = false
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val GESTURE_MODE = stringPreferencesKey("gesture_mode")
        val SWIPE_THRESHOLD_DP = floatPreferencesKey("swipe_threshold_dp")
        val PAD_SCALE = floatPreferencesKey("pad_scale")
        val PAD_OPACITY = floatPreferencesKey("pad_opacity")
        val SHOW_LABELS = booleanPreferencesKey("show_labels")
        val HAPTIC_FEEDBACK = booleanPreferencesKey("haptic_feedback")
        val AGGRESSIVE_EDGE_CAPTURE = booleanPreferencesKey("aggressive_edge_capture")
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val SYSTEM_OVERLAY_ACTIVE = booleanPreferencesKey("system_overlay_active")
    }

    val settingsFlow: Flow<EdgePadSettings> = context.edgePadDataStore.data.map { prefs ->
        val mode = prefs[Keys.GESTURE_MODE]?.let { raw ->
            runCatching { GestureMode.valueOf(raw) }.getOrNull()
        } ?: GestureMode.HYBRID

        EdgePadSettings(
            gestureMode = mode,
            swipeThresholdDp = (prefs[Keys.SWIPE_THRESHOLD_DP] ?: 10f).coerceIn(4f, 40f),
            padScale = (prefs[Keys.PAD_SCALE] ?: 1.15f).coerceIn(0.85f, 1.55f),
            padOpacity = prefs[Keys.PAD_OPACITY] ?: 0.94f,
            showLabels = prefs[Keys.SHOW_LABELS] ?: true,
            hapticFeedback = prefs[Keys.HAPTIC_FEEDBACK] ?: true,
            aggressiveEdgeCapture = prefs[Keys.AGGRESSIVE_EDGE_CAPTURE] ?: true,
            darkMode = prefs[Keys.DARK_MODE] ?: true,
            systemOverlayActive = prefs[Keys.SYSTEM_OVERLAY_ACTIVE] ?: false
        )
    }

    suspend fun setGestureMode(mode: GestureMode) {
        context.edgePadDataStore.edit { it[Keys.GESTURE_MODE] = mode.name }
    }

    suspend fun setSwipeThresholdDp(dp: Float) {
        context.edgePadDataStore.edit { it[Keys.SWIPE_THRESHOLD_DP] = dp.coerceIn(4f, 40f) }
    }

    suspend fun setPadScale(scale: Float) {
        context.edgePadDataStore.edit { it[Keys.PAD_SCALE] = scale.coerceIn(0.85f, 1.55f) }
    }

    suspend fun setPadOpacity(opacity: Float) {
        context.edgePadDataStore.edit { it[Keys.PAD_OPACITY] = opacity.coerceIn(0.6f, 1.0f) }
    }

    suspend fun setShowLabels(show: Boolean) {
        context.edgePadDataStore.edit { it[Keys.SHOW_LABELS] = show }
    }

    suspend fun setHapticFeedback(enabled: Boolean) {
        context.edgePadDataStore.edit { it[Keys.HAPTIC_FEEDBACK] = enabled }
    }

    suspend fun setAggressiveEdgeCapture(enabled: Boolean) {
        context.edgePadDataStore.edit { it[Keys.AGGRESSIVE_EDGE_CAPTURE] = enabled }
    }

    suspend fun setDarkMode(dark: Boolean) {
        context.edgePadDataStore.edit { it[Keys.DARK_MODE] = dark }
    }

    suspend fun setSystemOverlayActive(active: Boolean) {
        context.edgePadDataStore.edit { it[Keys.SYSTEM_OVERLAY_ACTIVE] = active }
    }
}
