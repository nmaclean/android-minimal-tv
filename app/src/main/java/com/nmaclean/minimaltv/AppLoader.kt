package com.nmaclean.minimaltv

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap

@Immutable
data class AppEntry(
    val label: String,
    val packageName: String,
    val bitmap: ImageBitmap? = null,
    val canUninstall: Boolean = false
)

class AppLoader(private val packageManager: PackageManager) {
    fun loadInstalledApps(
        allowedPackages: List<String> = DashboardAppsPreferences.DEFAULT_PACKAGES
    ): List<AppEntry> {
        val allowedSet = allowedPackages.toSet()
        val appsMap = queryLaunchableApps { pkg -> pkg in allowedSet }

        return appsMap.values.sortedWith(compareBy(
            { entry ->
                val index = allowedPackages.indexOf(entry.packageName)
                if (index != -1) index else Int.MAX_VALUE
            },
            { it.label }
        ))
    }

    fun loadAllInstalledApps(excludePackage: String? = null): List<AppEntry> {
        val appsMap = queryLaunchableApps { pkg -> pkg != excludePackage }
        return appsMap.values.sortedBy { it.label.lowercase() }
    }

    private fun queryLaunchableApps(includePackage: (String) -> Boolean): Map<String, AppEntry> {
        val pm = packageManager
        val appsMap = mutableMapOf<String, AppEntry>()

        val leanbackIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
        }
        val resolveInfos = pm.queryIntentActivities(leanbackIntent, 0)

        val standardIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val allResolveInfos = pm.queryIntentActivities(standardIntent, 0)

        val combined = (resolveInfos + allResolveInfos).distinctBy { info -> info.activityInfo.packageName }

        for (info in combined) {
            val pkg = info.activityInfo.packageName
            if (includePackage(pkg) && !appsMap.containsKey(pkg)) {
                try {
                    val appInfo = pm.getApplicationInfo(pkg, PackageManager.GET_META_DATA)
                    val label = pm.getApplicationLabel(appInfo).toString()
                    val banner = appInfo.loadBanner(pm) ?: appInfo.loadIcon(pm)
                    if (banner != null) {
                        val preloaded = runCatching {
                            val w = if (banner.intrinsicWidth > 0) banner.intrinsicWidth.coerceAtMost(320) else 320
                            val h = if (banner.intrinsicHeight > 0) banner.intrinsicHeight.coerceAtMost(180) else 180
                            banner.toBitmap(width = w, height = h).asImageBitmap()
                        }.getOrNull()
                        val isSystemApp = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                        val isUpdatedSystemApp = (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
                        appsMap[pkg] = AppEntry(
                            label = label,
                            packageName = pkg,
                            bitmap = preloaded,
                            canUninstall = !isSystemApp || isUpdatedSystemApp
                        )
                    }
                } catch (_: Exception) {
                    // Ignore missing packages
                }
            }
        }

        return appsMap
    }

    fun launchApp(context: Context, packageName: String) {
        val pm = context.packageManager
        val intent = pm.getLaunchIntentForPackage(packageName)
        if (intent != null) {
            context.startActivity(intent)
            return
        }

        try {
            val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
                setPackage(packageName)
                addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
            }
            var resolveInfos = pm.queryIntentActivities(mainIntent, 0)
            if (resolveInfos.isEmpty()) {
                mainIntent.removeCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
                mainIntent.addCategory(Intent.CATEGORY_LAUNCHER)
                resolveInfos = pm.queryIntentActivities(mainIntent, 0)
            }

            if (resolveInfos.isNotEmpty()) {
                val activityInfo = resolveInfos[0].activityInfo
                val explicitIntent = Intent(Intent.ACTION_MAIN).apply {
                    setClassName(activityInfo.packageName, activityInfo.name)
                    addCategory(Intent.CATEGORY_LAUNCHER)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
                }
                context.startActivity(explicitIntent)
            }
        } catch (_: Exception) {
            // Ignore
        }
    }
}
