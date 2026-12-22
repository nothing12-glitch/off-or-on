package com.offoron.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.offoron.app.data.model.UserLocation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "offoron")

class LocationStore(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }
    private val listSerializer = ListSerializer(UserLocation.serializer())
    private val keyLocations = stringPreferencesKey("locations_v1")
    private val keySelected = stringPreferencesKey("selected_location_v1")

    val locations: Flow<List<UserLocation>> =
        context.dataStore.data.map { prefs -> decode(prefs[keyLocations]) }

    val selectedId: Flow<String?> =
        context.dataStore.data.map { prefs -> prefs[keySelected] }

    suspend fun upsert(location: UserLocation) {
        context.dataStore.edit { prefs ->
            val current = decode(prefs[keyLocations]).toMutableList()
            val idx = current.indexOfFirst { it.id == location.id }
            if (idx >= 0) current[idx] = location else current.add(location)
            prefs[keyLocations] = json.encodeToString(listSerializer, current)
            if (prefs[keySelected] == null) prefs[keySelected] = location.id
        }
    }

    suspend fun remove(id: String) {
        context.dataStore.edit { prefs ->
            val current = decode(prefs[keyLocations]).filter { it.id != id }
            prefs[keyLocations] = json.encodeToString(listSerializer, current)
            if (prefs[keySelected] == id) prefs[keySelected] = current.firstOrNull()?.id ?: ""
        }
    }

    suspend fun select(id: String) {
        context.dataStore.edit { it[keySelected] = id }
    }

    private fun decode(raw: String?): List<UserLocation> =
        raw?.takeIf { it.isNotBlank() }
            ?.let { runCatching { json.decodeFromString(listSerializer, it) }.getOrNull() }
            ?: emptyList()
}
