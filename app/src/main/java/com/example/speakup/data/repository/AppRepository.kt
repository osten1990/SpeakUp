package com.example.speakup.data.repository

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import com.example.speakup.data.model.AppInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AppRepository(private val context: Context) {

    suspend fun getInstalledApps(selectedPackages: Set<String>): List<AppInfo> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val installedApplications = pm.getInstalledApplications(PackageManager.GET_META_DATA)

        installedApplications
            .filter { app ->
                pm.getLaunchIntentForPackage(app.packageName) != null ||
                        SettingsRepository.DEFAULT_MESSENGERS.contains(app.packageName)
            }
            .map { app ->
                val appName = pm.getApplicationLabel(app).toString()
                val icon = try {
                    pm.getApplicationIcon(app.packageName)
                } catch (e: Exception) {
                    null
                }
                val isSystem = (app.flags and ApplicationInfo.FLAG_SYSTEM) != 0

                AppInfo(
                    packageName = app.packageName,
                    appName = appName,
                    icon = icon,
                    isSystemApp = isSystem,
                    isSelected = selectedPackages.contains(app.packageName)
                )
            }
            .sortedWith(compareByDescending<AppInfo> { it.isSelected }.thenBy { it.appName.lowercase() })
    }
}
