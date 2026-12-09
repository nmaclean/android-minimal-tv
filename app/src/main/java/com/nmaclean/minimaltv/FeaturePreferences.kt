package com.nmaclean.minimaltv

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class FeatureFlags(
    val homeEnabled: Boolean = false,
    val camerasEnabled: Boolean = false
)

/**
 * Persists optional feature toggles (Home & Cameras), defaulting to off on fresh install.
 */
class FeaturePreferences internal constructor(
    private val prefs: SharedPreferences
) {
    constructor(context: Context) : this(
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    )

    fun isHomeEnabled(): Boolean = prefs.getBoolean(KEY_HOME_ENABLED, false)

    fun isCamerasEnabled(): Boolean = prefs.getBoolean(KEY_CAMERAS_ENABLED, false)

    fun getFlags(): FeatureFlags = FeatureFlags(
        homeEnabled = isHomeEnabled(),
        camerasEnabled = isCamerasEnabled()
    )

    fun setHomeEnabled(enabled: Boolean): FeatureFlags {
        prefs.edit().putBoolean(KEY_HOME_ENABLED, enabled).apply()
        return getFlags()
    }

    fun setCamerasEnabled(enabled: Boolean): FeatureFlags {
        prefs.edit().putBoolean(KEY_CAMERAS_ENABLED, enabled).apply()
        return getFlags()
    }

    companion object {
        private const val PREFS_NAME = "minimal_tv_feature_prefs"
        private const val KEY_HOME_ENABLED = "home_enabled"
        private const val KEY_CAMERAS_ENABLED = "cameras_enabled"
    }
}

/**
 * Process-wide observable feature flags so toggling Home/Cameras in Settings updates MainActivity immediately.
 */
object FeatureRepository {
    private val _flags = MutableStateFlow(FeatureFlags())
    val flags: StateFlow<FeatureFlags> = _flags.asStateFlow()

    fun init(context: Context) {
        _flags.value = FeaturePreferences(context).getFlags()
    }

    fun setHomeEnabled(context: Context, enabled: Boolean) {
        _flags.value = FeaturePreferences(context).setHomeEnabled(enabled)
    }

    fun setCamerasEnabled(context: Context, enabled: Boolean) {
        _flags.value = FeaturePreferences(context).setCamerasEnabled(enabled)
    }
}
