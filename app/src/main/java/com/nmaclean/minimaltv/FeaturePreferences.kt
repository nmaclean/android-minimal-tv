package com.nmaclean.minimaltv

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ScreensaverTimeout(val minutes: Int, val label: String) {
    OFF(0, "Off"),
    ONE_MIN(1, "1 min"),
    FIVE_MIN(5, "5 min"),
    TEN_MIN(10, "10 min"),
    FIFTEEN_MIN(15, "15 min"),
    THIRTY_MIN(30, "30 min"),
    ONE_HOUR(60, "1 hour");

    companion object {
        fun fromMinutes(minutes: Int): ScreensaverTimeout =
            entries.firstOrNull { it.minutes == minutes } ?: OFF
    }
}

enum class ScreensaverTheme(val id: String, val label: String) {
    MINIMAL_CLOCK("minimal_clock", "Minimal Clock"),
    FIREPLACE("fireplace", "Cozy Fireplace"),
    SUMMERS_DAY("summers_day", "Summer's Day"),
    SPRING_BLOSSOM("spring_blossom", "Spring Blossom"),
    AUTUMN_LEAVES("autumn_leaves", "Autumn Leaves"),
    WINTER_SNOW("winter_snow", "Winter Snow"),
    CHRISTMAS("christmas", "Christmas"),
    HALLOWEEN("halloween", "Halloween"),
    CUSTOM_VIDEO("custom_video", "Custom Video");

    companion object {
        fun fromId(id: String?): ScreensaverTheme =
            entries.firstOrNull { it.id == id } ?: MINIMAL_CLOCK
    }
}

data class FeatureFlags(
    val homeEnabled: Boolean = false,
    val camerasEnabled: Boolean = false,
    val moviePickerEnabled: Boolean = false,
    val moviePickerTheme: String = MoviePickerSeasonTheme.CHRISTMAS.id,
    val screensaverTimeoutMinutes: Int = 0,
    val screensaverTheme: String = ScreensaverTheme.MINIMAL_CLOCK.id,
    val screensaverVideoUrl: String = ""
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

    fun isMoviePickerEnabled(): Boolean = prefs.getBoolean(KEY_MOVIE_PICKER_ENABLED, false)

    fun getMoviePickerTheme(): String =
        prefs.getString(KEY_MOVIE_PICKER_THEME, MoviePickerSeasonTheme.CHRISTMAS.id)
            ?: MoviePickerSeasonTheme.CHRISTMAS.id

    fun getScreensaverTimeoutMinutes(): Int =
        prefs.getInt(KEY_SCREENSAVER_TIMEOUT_MINUTES, 0)

    fun getScreensaverTheme(): String =
        prefs.getString(KEY_SCREENSAVER_THEME, ScreensaverTheme.MINIMAL_CLOCK.id)
            ?: ScreensaverTheme.MINIMAL_CLOCK.id

    fun getScreensaverVideoUrl(): String =
        prefs.getString(KEY_SCREENSAVER_VIDEO_URL, "") ?: ""

    fun getFlags(): FeatureFlags = FeatureFlags(
        homeEnabled = isHomeEnabled(),
        camerasEnabled = isCamerasEnabled(),
        moviePickerEnabled = isMoviePickerEnabled(),
        moviePickerTheme = getMoviePickerTheme(),
        screensaverTimeoutMinutes = getScreensaverTimeoutMinutes(),
        screensaverTheme = getScreensaverTheme(),
        screensaverVideoUrl = getScreensaverVideoUrl()
    )

    fun setHomeEnabled(enabled: Boolean): FeatureFlags {
        prefs.edit().putBoolean(KEY_HOME_ENABLED, enabled).apply()
        return getFlags()
    }

    fun setCamerasEnabled(enabled: Boolean): FeatureFlags {
        prefs.edit().putBoolean(KEY_CAMERAS_ENABLED, enabled).apply()
        return getFlags()
    }

    fun setMoviePickerEnabled(enabled: Boolean): FeatureFlags {
        prefs.edit().putBoolean(KEY_MOVIE_PICKER_ENABLED, enabled).apply()
        return getFlags()
    }

    fun setMoviePickerTheme(themeId: String): FeatureFlags {
        prefs.edit().putString(KEY_MOVIE_PICKER_THEME, themeId).apply()
        return getFlags()
    }

    fun setScreensaverTimeoutMinutes(minutes: Int): FeatureFlags {
        prefs.edit().putInt(KEY_SCREENSAVER_TIMEOUT_MINUTES, minutes).apply()
        return getFlags()
    }

    fun setScreensaverTheme(themeId: String): FeatureFlags {
        prefs.edit().putString(KEY_SCREENSAVER_THEME, themeId).apply()
        return getFlags()
    }

    fun setScreensaverVideoUrl(url: String): FeatureFlags {
        prefs.edit().putString(KEY_SCREENSAVER_VIDEO_URL, url.trim()).apply()
        return getFlags()
    }

    companion object {
        private const val PREFS_NAME = "minimal_tv_feature_prefs"
        private const val KEY_HOME_ENABLED = "home_enabled"
        private const val KEY_CAMERAS_ENABLED = "cameras_enabled"
        private const val KEY_MOVIE_PICKER_ENABLED = "movie_picker_enabled"
        private const val KEY_MOVIE_PICKER_THEME = "movie_picker_theme"
        private const val KEY_SCREENSAVER_TIMEOUT_MINUTES = "screensaver_timeout_minutes"
        private const val KEY_SCREENSAVER_THEME = "screensaver_theme"
        private const val KEY_SCREENSAVER_VIDEO_URL = "screensaver_video_url"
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

    fun setMoviePickerEnabled(context: Context, enabled: Boolean) {
        _flags.value = FeaturePreferences(context).setMoviePickerEnabled(enabled)
    }

    fun setMoviePickerTheme(context: Context, themeId: String) {
        _flags.value = FeaturePreferences(context).setMoviePickerTheme(themeId)
    }

    fun setScreensaverTimeoutMinutes(context: Context, minutes: Int) {
        _flags.value = FeaturePreferences(context).setScreensaverTimeoutMinutes(minutes)
    }

    fun setScreensaverTheme(context: Context, themeId: String) {
        _flags.value = FeaturePreferences(context).setScreensaverTheme(themeId)
    }

    fun setScreensaverVideoUrl(context: Context, url: String) {
        _flags.value = FeaturePreferences(context).setScreensaverVideoUrl(url)
    }
}
