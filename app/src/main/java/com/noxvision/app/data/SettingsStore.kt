package com.noxvision.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.SharedPreferencesMigration
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicReference

/**
 * App settings in Preferences DataStore, with a synchronous facade shaped like
 * SharedPreferences so existing call sites keep working.
 *
 * - The file is loaded once per process; existing SharedPreferences are migrated on first use.
 * - Reads come from an in-memory snapshot and never touch the disk.
 * - Writes update the snapshot at once and are persisted in the background. Bursts (a slider
 *   being dragged) collapse into one write of the latest state.
 * - A corrupt file is replaced with empty settings instead of crashing the app.
 */
class SettingsStore private constructor(context: Context, name: String) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val store: DataStore<Preferences> = PreferenceDataStoreFactory.create(
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        migrations = listOf(SharedPreferencesMigration(context, name)),
        scope = scope,
        produceFile = { context.preferencesDataStoreFile(name) }
    )

    private val snapshot = AtomicReference(runBlocking { store.data.first() })
    private val dirty = Channel<Unit>(Channel.CONFLATED)

    init {
        scope.launch {
            for (signal in dirty) {
                val latest = snapshot.get()
                store.updateData { latest }
            }
        }
    }

    private fun value(key: String): Any? =
        snapshot.get().asMap().entries.firstOrNull { it.key.name == key }?.value

    fun contains(key: String): Boolean = value(key) != null
    fun getString(key: String, default: String?): String? = value(key) as? String ?: default
    fun getInt(key: String, default: Int): Int = value(key) as? Int ?: default
    fun getLong(key: String, default: Long): Long = value(key) as? Long ?: default
    fun getFloat(key: String, default: Float): Float = value(key) as? Float ?: default
    fun getBoolean(key: String, default: Boolean): Boolean = value(key) as? Boolean ?: default

    /** Applies [block] to the settings; persisted asynchronously. */
    fun edit(block: Editor.() -> Unit) {
        snapshot.updateAndGet { current ->
            current.toMutablePreferences().also { Editor(it).block() }.toPreferences()
        }
        dirty.trySend(Unit)
    }

    /** Waits until all edits so far are on disk (tests, and before the process may die). */
    suspend fun flush() {
        val latest = snapshot.get()
        store.updateData { latest }
    }

    class Editor internal constructor(private val prefs: MutablePreferences) {
        private fun drop(key: String) {
            prefs.asMap().keys.filter { it.name == key }.forEach { prefs.remove(it) }
        }

        fun putString(key: String, value: String?) {
            drop(key)
            if (value != null) prefs[stringPreferencesKey(key)] = value
        }

        fun putInt(key: String, value: Int) { drop(key); prefs[intPreferencesKey(key)] = value }
        fun putLong(key: String, value: Long) { drop(key); prefs[longPreferencesKey(key)] = value }
        fun putFloat(key: String, value: Float) { drop(key); prefs[floatPreferencesKey(key)] = value }
        fun putBoolean(key: String, value: Boolean) { drop(key); prefs[booleanPreferencesKey(key)] = value }
        fun remove(key: String) = drop(key)
    }

    companion object {
        // One store per file; DataStore forbids two active instances for the same file.
        private val stores = ConcurrentHashMap<String, SettingsStore>()

        fun get(context: Context, name: String): SettingsStore {
            val app = context.applicationContext
            val path = app.preferencesDataStoreFile(name).absolutePath
            return stores.getOrPut(path) { SettingsStore(app, name) }
        }
    }
}
