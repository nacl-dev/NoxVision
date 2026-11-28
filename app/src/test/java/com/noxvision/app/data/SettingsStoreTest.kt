package com.noxvision.app.data

import android.content.Context
import androidx.core.content.edit
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SettingsStoreTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun migratesExistingSharedPreferences() {
        val name = "migration_test_${System.nanoTime()}"
        context.getSharedPreferences(name, Context.MODE_PRIVATE).edit(commit = true) {
            putString("camera_ip", "192.168.42.1")
            putInt("http_port", 8080)
            putFloat("emissivity", 0.95f)
            putBoolean("first_run", false)
            putLong("last_seen", 42L)
        }

        val store = SettingsStore.get(context, name)
        assertEquals("192.168.42.1", store.getString("camera_ip", null))
        assertEquals(8080, store.getInt("http_port", 0))
        assertEquals(0.95f, store.getFloat("emissivity", 0f), 0f)
        assertFalse(store.getBoolean("first_run", true))
        assertEquals(42L, store.getLong("last_seen", 0L))
    }

    @Test
    fun editsAreVisibleAtOnceAndCanBeRemoved() = runBlocking {
        val store = SettingsStore.get(context, "edit_test_${System.nanoTime()}")
        assertFalse(store.contains("palette"))
        store.edit { putInt("palette", 3) }
        assertEquals(3, store.getInt("palette", 0))
        store.edit { putString("palette", "white") } // a key can change type
        assertEquals("white", store.getString("palette", null))
        assertEquals(-1, store.getInt("palette", -1))
        store.edit { remove("palette") }
        assertFalse(store.contains("palette"))
        store.edit { putString("ssid", null) }
        assertNull(store.getString("ssid", null))
        store.edit { putBoolean("redlight", true) }
        store.flush()
        assertTrue(store.getBoolean("redlight", false))
    }
}
