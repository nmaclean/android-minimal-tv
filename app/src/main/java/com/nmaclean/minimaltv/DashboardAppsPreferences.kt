package com.nmaclean.minimaltv

import android.content.Context
import android.content.SharedPreferences

/**
 * Persists the user-configured list and order of application package names
 * displayed on the home dashboard.
 */
class DashboardAppsPreferences internal constructor(
    private val prefs: SharedPreferences
) {
    constructor(context: Context) : this(
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    )

    fun getDashboardPackages(): List<String> {
        val raw = prefs.getString(KEY_DASHBOARD_APPS_ORDER, null) ?: return DEFAULT_PACKAGES
        if (raw.isBlank()) return emptyList()
        return raw.split(DELIMITER)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
    }

    fun saveDashboardPackages(packages: List<String>) {
        val cleaned = packages.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        prefs.edit().putString(KEY_DASHBOARD_APPS_ORDER, cleaned.joinToString(DELIMITER)).apply()
    }

    fun resetToDefault() {
        prefs.edit().remove(KEY_DASHBOARD_APPS_ORDER).apply()
    }

    companion object {
        private const val PREFS_NAME = "minimal_tv_dashboard_apps_prefs"
        private const val KEY_DASHBOARD_APPS_ORDER = "dashboard_apps_order"
        private const val DELIMITER = ","

        val DEFAULT_PACKAGES: List<String> = listOf(
            "com.nmaclean.tvheadend",
            "com.google.android.youtube.tv",
            "org.jellyfin.androidtv",
            "com.amazon.amazonvideo.livingroom",
            "com.netflix.ninja",
            "com.disney.disneyplus",
            "com.apple.atve.sony.appletv",
            "com.bbc.iplayer.androidtv",
            "com.plexapp.android",
            "org.xbmc.kodi",
            "com.videolan.vlc"
        )

        fun togglePackage(current: List<String>, packageName: String): List<String> {
            return if (packageName in current) {
                current.filterNot { it == packageName }
            } else {
                current + packageName
            }
        }

        fun moveUp(current: List<String>, packageName: String): List<String> {
            val index = current.indexOf(packageName)
            if (index <= 0) return current
            val mutable = current.toMutableList()
            val prev = mutable[index - 1]
            mutable[index - 1] = mutable[index]
            mutable[index] = prev
            return mutable
        }

        fun moveDown(current: List<String>, packageName: String): List<String> {
            val index = current.indexOf(packageName)
            if (index < 0 || index >= current.lastIndex) return current
            val mutable = current.toMutableList()
            val next = mutable[index + 1]
            mutable[index + 1] = mutable[index]
            mutable[index] = next
            return mutable
        }
    }
}
