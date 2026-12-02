package com.example.overlay

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import com.example.EdgePadApplication
import com.example.MainActivity
import com.example.R
import com.example.data.local.EdgeZoneEntity
import com.example.data.local.PadWithSlots
import com.example.data.model.ScreenEdge
import com.example.data.preferences.EdgePadSettings
import com.example.launcher.LaunchOutcome
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlin.math.abs

class EdgeOverlayService : Service() {

    companion object {
        const val ACTION_START = "com.example.overlay.ACTION_START"
        const val ACTION_STOP = "com.example.overlay.ACTION_STOP"
        private const val CHANNEL_ID = "edgepad_overlay_channel"
        private const val NOTIFICATION_ID = 4041

        fun start(context: Context) {
            if (!Settings.canDrawOverlays(context)) return
            val intent = Intent(context, EdgeOverlayService::class.java).apply {
                action = ACTION_START
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, EdgeOverlayService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var windowManager: WindowManager
    private val handleViews = mutableListOf<View>()
    private var activePadView: OverlayPadView? = null

    private var currentPads: List<PadWithSlots> = emptyList()
    private var currentZones: List<EdgeZoneEntity> = emptyList()
    private var currentSettings: EdgePadSettings = EdgePadSettings()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildNotification())

        val app = application as EdgePadApplication
        serviceScope.launch {
            app.installedAppsRepository.refresh()
            app.settingsRepository.setSystemOverlayActive(true)
            combine(
                app.repository.padsWithSlots,
                app.repository.edgeZones,
                app.settingsRepository.settingsFlow
            ) { pads, zones, settings ->
                Triple(pads, zones, settings)
            }.collect { (pads, zones, settings) ->
                currentPads = pads
                currentZones = zones
                currentSettings = settings
                rebuildEdgeHandles()
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP || !Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        dismissPadOverlay()
        removeAllEdgeHandles()
        val app = application as EdgePadApplication
        CoroutineScope(Dispatchers.IO).launch {
            app.settingsRepository.setSystemOverlayActive(false)
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun overlayWindowType(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
    }

    private fun rebuildEdgeHandles() {
        removeAllEdgeHandles()
        if (!Settings.canDrawOverlays(this)) return

        val metrics = resources.displayMetrics
        val screenW = metrics.widthPixels
        val screenH = metrics.heightPixels
        val density = metrics.density

        currentZones.filter { it.enabled }.forEach { zone ->
            val handleView = EdgeHandleView(this, zone)
            val thicknessPx = (zone.thicknessDp.coerceIn(12, 44) * density).toInt()
            val lengthPx = when (zone.edge) {
                ScreenEdge.LEFT, ScreenEdge.RIGHT -> (screenH * zone.lengthPercent.coerceIn(0.12f, 0.6f)).toInt()
                ScreenEdge.BOTTOM -> (screenW * zone.lengthPercent.coerceIn(0.15f, 0.7f)).toInt()
            }

            val params = WindowManager.LayoutParams(
                if (zone.edge == ScreenEdge.BOTTOM) lengthPx else thicknessPx,
                if (zone.edge == ScreenEdge.BOTTOM) thicknessPx else lengthPx,
                overlayWindowType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                when (zone.edge) {
                    ScreenEdge.LEFT -> {
                        gravity = Gravity.TOP or Gravity.START
                        x = 0
                        y = ((screenH - lengthPx) * zone.positionPercent.coerceIn(0.05f, 0.95f)).toInt()
                    }
                    ScreenEdge.RIGHT -> {
                        gravity = Gravity.TOP or Gravity.END
                        x = 0
                        y = ((screenH - lengthPx) * zone.positionPercent.coerceIn(0.05f, 0.95f)).toInt()
                    }
                    ScreenEdge.BOTTOM -> {
                        gravity = Gravity.BOTTOM or Gravity.START
                        x = ((screenW - lengthPx) * zone.positionPercent.coerceIn(0.05f, 0.95f)).toInt()
                        y = 0
                    }
                }
            }

            attachSwipeListener(handleView, zone)
            runCatching {
                windowManager.addView(handleView, params)
                handleViews.add(handleView)
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachSwipeListener(handleView: EdgeHandleView, zone: EdgeZoneEntity) {
        val density = resources.displayMetrics.density
        var downX = 0f
        var downY = 0f
        var padOpenedForGesture = false

        handleView.setOnTouchListener { view, event ->
            val thresholdPx = currentSettings.swipeThresholdDp * density
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    padOpenedForGesture = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downX
                    val dy = event.rawY - downY
                    val triggered = when (zone.edge) {
                        ScreenEdge.LEFT -> dx >= thresholdPx
                        ScreenEdge.RIGHT -> -dx >= thresholdPx
                        ScreenEdge.BOTTOM -> -dy >= thresholdPx
                    }

                    if (!padOpenedForGesture && (triggered || abs(dx) > thresholdPx * 1.4f)) {
                        if (triggered) {
                            padOpenedForGesture = true
                            if (currentSettings.hapticFeedback) {
                                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                            }
                            openPadOverlay(zone, event.rawX, event.rawY)
                        }
                    }

                    if (padOpenedForGesture) {
                        activePadView?.handleExternalDragMove(event.rawX, event.rawY)
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (padOpenedForGesture) {
                        activePadView?.handleExternalDragUp(event.rawX, event.rawY)
                        padOpenedForGesture = false
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun openPadOverlay(zone: EdgeZoneEntity, rawX: Float, rawY: Float) {
        dismissPadOverlay()
        val pad = currentPads.firstOrNull { it.pad.id == zone.targetPadId }
            ?: currentPads.firstOrNull()
            ?: return
        val app = application as EdgePadApplication

        val padView = OverlayPadView(
            context = this,
            initialPad = pad,
            allPads = currentPads,
            anchorEdge = zone.edge,
            anchorX = rawX,
            anchorY = rawY,
            settings = currentSettings,
            appsRepository = app.installedAppsRepository,
            onExecuteSlot = { slot ->
                val outcome = app.actionExecutor.execute(slot)
                outcome !is LaunchOutcome.SwitchSubPad
            },
            onDismiss = { dismissPadOverlay() }
        )

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )

        runCatching {
            windowManager.addView(padView, params)
            activePadView = padView
        }
    }

    private fun dismissPadOverlay() {
        activePadView?.let { view ->
            runCatching { windowManager.removeView(view) }
            activePadView = null
        }
    }

    private fun removeAllEdgeHandles() {
        handleViews.forEach { view ->
            runCatching { windowManager.removeView(view) }
        }
        handleViews.clear()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.overlay_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.overlay_channel_desc)
                setShowBadge(false)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, EdgeOverlayService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(getString(R.string.overlay_notification_title))
            .setContentText(getString(R.string.overlay_notification_text))
            .setOngoing(true)
            .setContentIntent(openIntent)
            .addAction(0, getString(R.string.overlay_action_stop), stopIntent)
            .build()
    }

    @SuppressLint("ViewConstructor")
    private class EdgeHandleView(
        context: Context,
        private val zone: EdgeZoneEntity
    ) : View(context) {

        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val rect = RectF()
        private val density = resources.displayMetrics.density

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            if (!zone.showIndicator) return
            val baseColor = zone.colorHex.toInt()
            paint.color = Color.argb(145, Color.red(baseColor), Color.green(baseColor), Color.blue(baseColor))
            val pillThickness = 4f * density
            when (zone.edge) {
                ScreenEdge.LEFT -> rect.set(0f, 4f * density, pillThickness, height - 4f * density)
                ScreenEdge.RIGHT -> rect.set(width - pillThickness, 4f * density, width.toFloat(), height - 4f * density)
                ScreenEdge.BOTTOM -> rect.set(4f * density, height - pillThickness, width - 4f * density, height.toFloat())
            }
            canvas.drawRoundRect(rect, pillThickness, pillThickness, paint)
        }
    }
}
