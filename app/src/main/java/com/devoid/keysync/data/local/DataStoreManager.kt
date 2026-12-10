package com.devoid.keysync.data.local

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.devoid.keysync.model.AppConfig
import com.devoid.keysync.model.DraggableItem
import com.devoid.keysync.model.LayoutSnapshot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import javax.inject.Inject

val Context.datastore by preferencesDataStore("app_configurations")

class DataStoreManager @Inject constructor(private val context: Context) {
    private val jsonFormat = Json { ignoreUnknownKeys = true }


    companion object {
        fun getButtonsConfigKey(packageName: String): Preferences.Key<String> =
            stringPreferencesKey("buttons_config_$packageName")

        val ADDED_PACKAGES = stringPreferencesKey("added_packages")
        val POINTER_SENSITIVITY = floatPreferencesKey("pointer_sensitivity")
        val OVERLAY_OPACITY = floatPreferencesKey("overlay_opacity")
        val KEYS_CONFIG = stringPreferencesKey("keys_config")
        const val MAX_HISTORY = 50
        fun getHistoryKey(packageName: String): Preferences.Key<String> =
            stringPreferencesKey("layout_history_$packageName")
    }
    
    fun getButtonsConfigKeys(): Flow<List<Preferences.Key<String>>> {
       return context.datastore.data.map { it.asMap().keys.map { it as Preferences.Key<String> }.filter { prefKey->prefKey.name.startsWith("buttons_config") } }
    }

    suspend fun remove(key: Preferences.Key<String>) {
        context.datastore.edit { pref ->
            pref.remove(key)
        }
    }

    private fun readHistory(json: String?): List<LayoutSnapshot> =
        json?.let { runCatching { jsonFormat.decodeFromString<List<LayoutSnapshot>>(it) }.getOrNull() } ?: emptyList()

    fun getHistory(packageName: String): Flow<List<LayoutSnapshot>> =
        context.datastore.data.map { readHistory(it[getHistoryKey(packageName)]) }

    /** Saves the layout and keeps every distinct version (newest first) in the app's history. */
    suspend fun saveWithHistory(
        key: Preferences.Key<String>,
        packageName: String,
        items: List<DraggableItem>,
        label: String = "Saved"
    ) {
        val historyKey = getHistoryKey(packageName)
        context.datastore.edit { pref ->
            var list = readHistory(pref[historyKey])
            var changed = false
            val now = System.currentTimeMillis()
            val previous = pref[key]?.let { runCatching { jsonFormat.decodeFromString<List<DraggableItem>>(it) }.getOrNull() }
            if (list.isEmpty() && !previous.isNullOrEmpty() && previous != items) {
                list = listOf(LayoutSnapshot(now - 1, "Before history started", previous))
                changed = true
            }
            if (!(list.isEmpty() && items.isEmpty()) && list.firstOrNull()?.items != items) {
                list = (listOf(LayoutSnapshot(now, label, items)) + list).take(MAX_HISTORY)
                changed = true
            }
            if (changed) pref[historyKey] = jsonFormat.encodeToString(list)
            pref[key] = jsonFormat.encodeToString(items)
        }
    }

    suspend fun deleteSnapshot(packageName: String, id: Long) {
        val historyKey = getHistoryKey(packageName)
        context.datastore.edit { pref ->
            pref[historyKey] = jsonFormat.encodeToString(readHistory(pref[historyKey]).filter { it.id != id })
        }
    }

    suspend fun save(key: Preferences.Key<String>, value: List<DraggableItem>) {
        val json = jsonFormat.encodeToString(value)
        context.datastore.edit { pref ->
            pref[key] = json
        }
    }

    fun getButtons(key: Preferences.Key<String>): Flow<List<DraggableItem>> {
        return context.datastore.data.map { pref ->
            val json = pref[key] ?: return@map emptyList()
            jsonFormat.decodeFromString(json)
        }
    }

    suspend fun saveList(key: Preferences.Key<String>, value: List<String>) {
        val json = jsonFormat.encodeToString(value)
        context.datastore.edit { pref ->
            pref[key] = json
        }
    }

    fun getList(key: Preferences.Key<String>): Flow<List<String>> {
        return context.datastore.data.map { pref ->
            val json = pref[key] ?: return@map emptyList()
            jsonFormat.decodeFromString(json)
        }
    }

    suspend fun save(key: Preferences.Key<String>, value: AppConfig) {
        val json = jsonFormat.encodeToString(value)
        context.datastore.edit { pref ->
            pref[key] = json
        }
    }

    fun getKeyConfig(key: Preferences.Key<String>): Flow<AppConfig> {
        return context.datastore.data.map { pref ->
            val json = pref[key] ?: return@map AppConfig.Default
            jsonFormat.decodeFromString(json)
        }
    }

    suspend fun save(key: Preferences.Key<String>, value: String) {
        context.datastore.edit { pref ->
            pref[key] = value
        }
    }


    fun getString(key: Preferences.Key<String>): Flow<String?> {
        return context.datastore.data.map { pref ->
            pref[key]
        }
    }

    suspend fun save(key: Preferences.Key<Int>, value: Int) {
        context.datastore.edit { pref ->
            pref[key] = value
        }
    }

    fun getInt(key: Preferences.Key<Int>): Flow<Int?> {
        return context.datastore.data.map { pref ->
            pref[key]
        }
    }

    suspend fun save(key: Preferences.Key<Float>, value: Float) {
        context.datastore.edit { pref ->
            pref[key] = value
        }
    }

    fun getFloat(key: Preferences.Key<Float>): Flow<Float?> {
        return context.datastore.data.map { pref ->
            pref[key]
        }
    }


}