package com.kino.tv.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.kino.tv.core.domain.SavedLibraryView
import com.kino.tv.core.network.JellyfinApiClient
import com.kino.tv.core.network.KinoSession
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

private val Context.kinoDataStore: DataStore<Preferences> by preferencesDataStore(name = "kino_prefs")

@Serializable
data class PlayerSettings(
    val preferDirectPlay: Boolean = true,
    val maxBitrateMbps: Int = 120,
    val preferredAudioLang: String = "fr",
    val preferredSubtitleLang: String = "fr",
    val subtitleTextScale: Float = 1.0f,
    val autoSkipIntro: Boolean = false,
    val autoPlayNextEpisode: Boolean = true,
    val showTechHudByDefault: Boolean = false
)

/**
 * DataStore-backed persistence for multi-server Jellyfin sessions, pinned custom library views,
 * stable device ID, and player preferences.
 */
class SessionStore(
    private val context: Context,
    private val json: Json = JellyfinApiClient.defaultJson()
) {
    private object Keys {
        val DEVICE_ID = stringPreferencesKey("device_id")
        val ACTIVE_SESSION = stringPreferencesKey("active_session")
        val SAVED_SESSIONS = stringPreferencesKey("saved_sessions")
        val SAVED_VIEWS = stringPreferencesKey("saved_library_views")
        val PLAYER_SETTINGS = stringPreferencesKey("player_settings")
    }

    val activeSession: Flow<KinoSession?> = context.kinoDataStore.data.map { prefs ->
        prefs[Keys.ACTIVE_SESSION]?.let { raw ->
            runCatching { json.decodeFromString<KinoSession>(raw) }.getOrNull()
        }
    }

    val savedSessions: Flow<List<KinoSession>> = context.kinoDataStore.data.map { prefs ->
        prefs[Keys.SAVED_SESSIONS]?.let { raw ->
            runCatching { json.decodeFromString<List<KinoSession>>(raw) }.getOrNull()
        }.orEmpty()
    }

    val savedViews: Flow<List<SavedLibraryView>> = context.kinoDataStore.data.map { prefs ->
        prefs[Keys.SAVED_VIEWS]?.let { raw ->
            runCatching { json.decodeFromString<List<SavedLibraryView>>(raw) }.getOrNull()
        }.orEmpty()
    }

    val playerSettings: Flow<PlayerSettings> = context.kinoDataStore.data.map { prefs ->
        prefs[Keys.PLAYER_SETTINGS]?.let { raw ->
            runCatching { json.decodeFromString<PlayerSettings>(raw) }.getOrNull()
        } ?: PlayerSettings()
    }

    suspend fun getOrCreateDeviceId(): String {
        val existing = context.kinoDataStore.data.first()[Keys.DEVICE_ID]
        if (!existing.isNullOrBlank()) return existing
        val created = "kino-tv-${UUID.randomUUID()}"
        context.kinoDataStore.edit { it[Keys.DEVICE_ID] = created }
        return created
    }

    suspend fun saveAndActivateSession(session: KinoSession) {
        context.kinoDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_SESSION] = json.encodeToString(session)
            if (!session.isDemo) {
                val current = prefs[Keys.SAVED_SESSIONS]
                    ?.let { runCatching { json.decodeFromString<List<KinoSession>>(it) }.getOrNull() }
                    .orEmpty()
                val updated = listOf(session) + current.filterNot {
                    it.serverUrl.equals(session.serverUrl, ignoreCase = true) && it.userId == session.userId
                }
                prefs[Keys.SAVED_SESSIONS] = json.encodeToString(updated.take(10))
            }
        }
    }

    suspend fun clearActiveSession() {
        context.kinoDataStore.edit { prefs ->
            prefs.remove(Keys.ACTIVE_SESSION)
        }
    }

    suspend fun removeSavedSession(session: KinoSession) {
        context.kinoDataStore.edit { prefs ->
            val current = prefs[Keys.SAVED_SESSIONS]
                ?.let { runCatching { json.decodeFromString<List<KinoSession>>(it) }.getOrNull() }
                .orEmpty()
            val updated = current.filterNot {
                it.serverUrl.equals(session.serverUrl, ignoreCase = true) && it.userId == session.userId
            }
            prefs[Keys.SAVED_SESSIONS] = json.encodeToString(updated)
        }
    }

    suspend fun saveLibraryView(view: SavedLibraryView) {
        context.kinoDataStore.edit { prefs ->
            val current = prefs[Keys.SAVED_VIEWS]
                ?.let { runCatching { json.decodeFromString<List<SavedLibraryView>>(it) }.getOrNull() }
                .orEmpty()
            val updated = current.filterNot { it.id == view.id } + view
            prefs[Keys.SAVED_VIEWS] = json.encodeToString(updated)
        }
    }

    suspend fun deleteLibraryView(viewId: String) {
        context.kinoDataStore.edit { prefs ->
            val current = prefs[Keys.SAVED_VIEWS]
                ?.let { runCatching { json.decodeFromString<List<SavedLibraryView>>(it) }.getOrNull() }
                .orEmpty()
            prefs[Keys.SAVED_VIEWS] = json.encodeToString(current.filterNot { it.id == viewId })
        }
    }

    suspend fun updatePlayerSettings(transform: (PlayerSettings) -> PlayerSettings) {
        context.kinoDataStore.edit { prefs ->
            val current = prefs[Keys.PLAYER_SETTINGS]
                ?.let { runCatching { json.decodeFromString<PlayerSettings>(it) }.getOrNull() }
                ?: PlayerSettings()
            prefs[Keys.PLAYER_SETTINGS] = json.encodeToString(transform(current))
        }
    }
}
