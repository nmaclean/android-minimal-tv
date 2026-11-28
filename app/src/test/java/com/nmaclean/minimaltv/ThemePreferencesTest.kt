package com.nmaclean.minimaltv

import android.content.SharedPreferences
import com.nmaclean.minimaltv.ui.theme.ThemePresets
import org.junit.Assert.assertEquals
import org.junit.Test

class ThemePreferencesTest {

    @Test
    fun defaultsToMidnightCyanWhenUnsetOrUnknown() {
        val prefs = ThemePreferences(InMemoryPrefs())
        assertEquals(ThemePresets.MidnightCyan.id, prefs.getSelectedThemeId())
        assertEquals(ThemePresets.MidnightCyan, prefs.getSelectedPalette())
        assertEquals(ThemePresets.MidnightCyan, ThemePresets.findById("does_not_exist"))
    }

    @Test
    fun saveThemeId_persistsValidPresetAndFallsBackForInvalid() {
        val prefs = ThemePreferences(InMemoryPrefs())
        val saved = prefs.saveThemeId(ThemePresets.ObsidianAmber.id)
        assertEquals(ThemePresets.ObsidianAmber, saved)
        assertEquals(ThemePresets.ObsidianAmber, prefs.getSelectedPalette())

        val fallback = prefs.saveThemeId("unknown_theme")
        assertEquals(ThemePresets.MidnightCyan, fallback)
        assertEquals(ThemePresets.MidnightCyan, prefs.getSelectedPalette())
    }

    private class InMemoryPrefs : SharedPreferences {
        private val data = mutableMapOf<String, Any?>()
        override fun getAll(): MutableMap<String, *> = data.toMutableMap()
        override fun getString(key: String?, defValue: String?): String? = (data[key] as? String) ?: defValue
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? = defValues
        override fun getInt(key: String?, defValue: Int): Int = (data[key] as? Int) ?: defValue
        override fun getLong(key: String?, defValue: Long): Long = (data[key] as? Long) ?: defValue
        override fun getFloat(key: String?, defValue: Float): Float = (data[key] as? Float) ?: defValue
        override fun getBoolean(key: String?, defValue: Boolean): Boolean = (data[key] as? Boolean) ?: defValue
        override fun contains(key: String?): Boolean = data.containsKey(key)
        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
            private val pending = mutableMapOf<String, Any?>()
            private var clearAll = false
            override fun putString(key: String?, value: String?) = apply { if (key != null) pending[key] = value }
            override fun putStringSet(key: String?, values: MutableSet<String>?) = apply { if (key != null) pending[key] = values }
            override fun putInt(key: String?, value: Int) = apply { if (key != null) pending[key] = value }
            override fun putLong(key: String?, value: Long) = apply { if (key != null) pending[key] = value }
            override fun putFloat(key: String?, value: Float) = apply { if (key != null) pending[key] = value }
            override fun putBoolean(key: String?, value: Boolean) = apply { if (key != null) pending[key] = value }
            override fun remove(key: String?) = apply { if (key != null) pending[key] = null }
            override fun clear() = apply { clearAll = true }
            override fun commit(): Boolean { apply(); return true }
            override fun apply() {
                if (clearAll) data.clear()
                pending.forEach { (k, v) -> if (v == null) data.remove(k) else data[k] = v }
            }
        }
    }
}
