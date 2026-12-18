package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONObject

private val Context.lanteraDataStore by preferencesDataStore(name = "lantera_prefs")

data class SavedLoginPrefs(
    val rememberMe: Boolean = false,
    val lastTab: String = "warga",
    val savedUsername: String = "",
    val rtUsername: String = "",
    val rwUsername: String = "",
    val loaded: Boolean = false,
)

class UserPreferences(private val context: Context) {
    private val soundEnabledKey = booleanPreferencesKey("notification_sound_enabled")
    private val seenStatusesKey = stringPreferencesKey("seen_submission_statuses")
    private val seenOwnerKey = stringPreferencesKey("seen_submission_owner")
    private val rememberMeKey = booleanPreferencesKey("login_remember_me")
    private val lastTabKey = stringPreferencesKey("login_last_tab")
    private val savedUsernameKey = stringPreferencesKey("login_saved_username")
    private val savedRtUsernameKey = stringPreferencesKey("login_saved_rt_username")
    private val savedRwUsernameKey = stringPreferencesKey("login_saved_rw_username")

    val soundEnabled: Flow<Boolean> = context.lanteraDataStore.data
        .map { prefs -> prefs[soundEnabledKey] ?: true }

    val savedLoginPrefs: Flow<SavedLoginPrefs> = context.lanteraDataStore.data
        .map { prefs ->
            val legacyRt = prefs[savedRtUsernameKey].orEmpty()
            val legacyRw = prefs[savedRwUsernameKey].orEmpty()
            val unified = prefs[savedUsernameKey].orEmpty().ifBlank { legacyRt.ifBlank { legacyRw } }
            SavedLoginPrefs(
                rememberMe = prefs[rememberMeKey] ?: false,
                lastTab = prefs[lastTabKey] ?: "warga",
                savedUsername = unified,
                rtUsername = legacyRt,
                rwUsername = legacyRw,
                loaded = true,
            )
        }

    suspend fun saveLoginUsername(rememberMe: Boolean, username: String) {
        context.lanteraDataStore.edit { prefs ->
            prefs[rememberMeKey] = rememberMe
            if (rememberMe) {
                val cleanUser = username.trim().take(60)
                if (cleanUser.isNotBlank()) prefs[savedUsernameKey] = cleanUser
            } else {
                prefs.remove(savedUsernameKey)
                prefs.remove(savedRtUsernameKey)
                prefs.remove(savedRwUsernameKey)
            }
        }
    }

    suspend fun saveLoginPrefs(rememberMe: Boolean, tab: String, username: String) {
        context.lanteraDataStore.edit { prefs ->
            prefs[rememberMeKey] = rememberMe
            prefs[lastTabKey] = tab.lowercase()
            if (rememberMe) {
                val cleanUser = username.trim().take(60)
                if (cleanUser.isNotBlank()) prefs[savedUsernameKey] = cleanUser
                when (tab.lowercase()) {
                    "rt" -> if (cleanUser.isNotBlank()) prefs[savedRtUsernameKey] = cleanUser
                    "rw" -> if (cleanUser.isNotBlank()) prefs[savedRwUsernameKey] = cleanUser
                }
            } else {
                prefs.remove(savedUsernameKey)
                prefs.remove(savedRtUsernameKey)
                prefs.remove(savedRwUsernameKey)
            }
        }
    }

    suspend fun clearSavedLoginUsernames() {
        context.lanteraDataStore.edit { prefs ->
            prefs[rememberMeKey] = false
            prefs.remove(savedUsernameKey)
            prefs.remove(savedRtUsernameKey)
            prefs.remove(savedRwUsernameKey)
        }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.lanteraDataStore.edit { prefs ->
            prefs[soundEnabledKey] = enabled
        }
    }

    suspend fun getSeenStatuses(uid: String): Map<String, String>? {
        val prefs = context.lanteraDataStore.data.first()
        if (prefs[seenOwnerKey] != uid) return null
        val raw = prefs[seenStatusesKey] ?: return null
        return try {
            val json = JSONObject(raw)
            buildMap {
                val keys = json.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    put(k, json.optString(k))
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun saveSeenStatuses(uid: String, map: Map<String, String>) {
        val json = JSONObject()
        map.forEach { (k, v) -> json.put(k, v) }
        context.lanteraDataStore.edit { prefs ->
            prefs[seenOwnerKey] = uid
            prefs[seenStatusesKey] = json.toString()
        }
    }

    suspend fun clearSeenStatuses() {
        context.lanteraDataStore.edit { prefs ->
            prefs.remove(seenOwnerKey)
            prefs.remove(seenStatusesKey)
        }
    }
}
