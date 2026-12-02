package com.example.launcher

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.LruCache
import com.example.data.model.InstalledAppInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

class InstalledAppsRepository(private val context: Context) {

    private val _apps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val apps: StateFlow<List<InstalledAppInfo>> = _apps.asStateFlow()

    private val bitmapCache = LruCache<String, Bitmap>(120)

    suspend fun refresh(): List<InstalledAppInfo> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }

        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(
                mainIntent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, 0)
        }

        val ownPackage = context.packageName
        val loaded = resolveInfos
            .asSequence()
            .filter { it.activityInfo?.packageName != null && it.activityInfo.packageName != ownPackage }
            .distinctBy { it.activityInfo.packageName }
            .map { resolveInfo ->
                val pkg = resolveInfo.activityInfo.packageName
                val label = resolveInfo.loadLabel(pm)?.toString()?.trim().orEmpty()
                    .ifEmpty { pkg }
                val icon = runCatching { resolveInfo.loadIcon(pm) }.getOrNull()
                if (icon != null) {
                    bitmapCache.put(pkg, drawableToBitmap(icon, 128))
                }
                InstalledAppInfo(
                    packageName = pkg,
                    activityName = resolveInfo.activityInfo.name,
                    label = label,
                    icon = icon
                )
            }
            .sortedBy { it.label.lowercase() }
            .toList()

        _apps.value = loaded
        loaded
    }

    fun getAppByPackage(packageName: String): InstalledAppInfo? {
        return _apps.value.firstOrNull { it.packageName == packageName }
    }

    fun getAppBitmap(packageName: String): Bitmap? {
        bitmapCache.get(packageName)?.let { return it }
        val icon = runCatching { context.packageManager.getApplicationIcon(packageName) }.getOrNull()
            ?: return null
        val bitmap = drawableToBitmap(icon, 128)
        bitmapCache.put(packageName, bitmap)
        return bitmap
    }

    private fun drawableToBitmap(drawable: Drawable, sizePx: Int): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            val src = drawable.bitmap
            if (src.width == sizePx && src.height == sizePx) return src
        }
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }
}
