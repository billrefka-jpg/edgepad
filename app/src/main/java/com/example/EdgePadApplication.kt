package com.example

import android.app.Application
import com.example.data.local.EdgePadDatabase
import com.example.data.preferences.SettingsRepository
import com.example.data.repository.EdgePadRepository
import com.example.launcher.ActionExecutor
import com.example.launcher.InstalledAppsRepository

class EdgePadApplication : Application() {

    val database: EdgePadDatabase by lazy { EdgePadDatabase.getInstance(this) }
    val repository: EdgePadRepository by lazy {
        EdgePadRepository(database, database.edgePadDao())
    }
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(this) }
    val installedAppsRepository: InstalledAppsRepository by lazy { InstalledAppsRepository(this) }
    val actionExecutor: ActionExecutor by lazy { ActionExecutor(this, repository) }
}
