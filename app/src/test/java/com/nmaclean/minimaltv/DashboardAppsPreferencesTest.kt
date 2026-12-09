package com.nmaclean.minimaltv

import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Test

class DashboardAppsPreferencesTest {

    @Test
    fun `returns default packages when nothing saved`() {
        val prefs = DashboardAppsPreferences(InMemorySharedPreferences())
        assertEquals(DashboardAppsPreferences.DEFAULT_PACKAGES, prefs.getDashboardPackages())
    }

    @Test
    fun `saves and restores custom ordered packages`() {
        val prefs = DashboardAppsPreferences(InMemorySharedPreferences())
        val custom = listOf("com.plexapp.android", "org.xbmc.kodi", "com.plexapp.android")
        prefs.saveDashboardPackages(custom)
        assertEquals(listOf("com.plexapp.android", "org.xbmc.kodi"), prefs.getDashboardPackages())
    }

    @Test
    fun `empty list is preserved when explicitly saved`() {
        val prefs = DashboardAppsPreferences(InMemorySharedPreferences())
        prefs.saveDashboardPackages(emptyList())
        assertEquals(emptyList<String>(), prefs.getDashboardPackages())
    }

    @Test
    fun `resetToDefault restores default packages`() {
        val prefs = DashboardAppsPreferences(InMemorySharedPreferences())
        prefs.saveDashboardPackages(listOf("com.videolan.vlc"))
        prefs.resetToDefault()
        assertEquals(DashboardAppsPreferences.DEFAULT_PACKAGES, prefs.getDashboardPackages())
    }

    @Test
    fun `togglePackage adds and removes packages`() {
        val initial = listOf("a", "b")
        assertEquals(listOf("a", "b", "c"), DashboardAppsPreferences.togglePackage(initial, "c"))
        assertEquals(listOf("a"), DashboardAppsPreferences.togglePackage(initial, "b"))
    }

    @Test
    fun `moveUp and moveDown reorder packages within bounds`() {
        val initial = listOf("a", "b", "c")
        assertEquals(listOf("a", "b", "c"), DashboardAppsPreferences.moveUp(initial, "a"))
        assertEquals(listOf("b", "a", "c"), DashboardAppsPreferences.moveUp(initial, "b"))
        assertEquals(listOf("a", "c", "b"), DashboardAppsPreferences.moveDown(initial, "b"))
        assertEquals(listOf("a", "b", "c"), DashboardAppsPreferences.moveDown(initial, "c"))
    }

    private class InMemorySharedPreferences : SharedPreferences {
        private val data = mutableMapOf<String, Any?>()

        override fun getAll(): MutableMap<String, *> = data.toMutableMap()
        override fun getString(key: String?, defValue: String?): String? =
            (data[key] as? String) ?: defValue
        @Suppress("UNCHECKED_CAST")
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
            (data[key] as? Set<String>)?.toMutableSet() ?: defValues
        override fun getInt(key: String?, defValue: Int): Int = (data[key] as? Int) ?: defValue
        override fun getLong(key: String?, defValue: Long): Long = (data[key] as? Long) ?: defValue
        override fun getFloat(key: String?, defValue: Float): Float = (data[key] as? Float) ?: defValue
        override fun getBoolean(key: String?, defValue: Boolean): Boolean = (data[key] as? Boolean) ?: defValue
        override fun contains(key: String?): Boolean = data.containsKey(key)
        override fun edit(): SharedPreferences.Editor = Editor(data)
        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}

        private class Editor(private val data: MutableMap<String, Any?>) : SharedPreferences.Editor {
            private val pending = mutableMapOf<String, Any?>()
            private var clear = false

            override fun putString(key: String?, value: String?): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }
            override fun putStringSet(key: String?, values: MutableSet<String>?): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = values?.toSet()
            }
            override fun putInt(key: String?, value: Int): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }
            override fun putLong(key: String?, value: Long): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }
            override fun putFloat(key: String?, value: Float): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }
            override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }
            override fun remove(key: String?): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = null
            }
            override fun clear(): SharedPreferences.Editor = apply { clear = true }
            override fun commit(): Boolean {
                apply()
                return true
            }
            override fun apply() {
                if (clear) data.clear()
                for ((k, v) in pending) {
                    if (v == null) data.remove(k) else data[k] = v
                }
                pending.clear()
                clear = false
            }
        }
    }
}
