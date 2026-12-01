package com.example.teqgastos.data.datastore

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.teqgastos.model.UserRole
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "user_preferences")

enum class ThemeMode(val label: String) {
    SYSTEM("Seguir Sistema"),
    LIGHT("Modo Claro"),
    DARK("Modo Oscuro")
}

data class UserSession(
    val nombre: String,
    val rut: String,
    val rol: UserRole
)

class UserPreferences(private val context: Context) {
    companion object {
        const val DEFAULT_API_BASE_URL = "http://10.0.2.2:3000/"

        val KEY_USER_NAME = stringPreferencesKey("user_name")
        val KEY_USER_RUT = stringPreferencesKey("user_rut")
        val KEY_USER_ROLE = stringPreferencesKey("user_role")
        val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        val KEY_OFFLINE_SIMULATION = booleanPreferencesKey("offline_simulation")
        val KEY_BIOMETRICS_ENABLED = booleanPreferencesKey("biometrics_enabled")
        val KEY_API_BASE_URL = stringPreferencesKey("api_base_url")
        val KEY_REMEMBER_USER = booleanPreferencesKey("remember_user")
        val KEY_REMEMBERED_RUT = stringPreferencesKey("remembered_rut")

        fun normalizeBaseUrl(rawUrl: String): String {
            val trimmed = rawUrl.trim()
            if (trimmed.isBlank()) return DEFAULT_API_BASE_URL
            val withScheme = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                trimmed
            } else {
                "http://$trimmed"
            }
            return if (withScheme.endsWith("/")) withScheme else "$withScheme/"
        }
    }

    val userSessionFlow: Flow<UserSession> = context.dataStore.data.map { preferences ->
        val nombre = preferences[KEY_USER_NAME] ?: "Gerardo Galán"
        val rut = preferences[KEY_USER_RUT] ?: "17.482.913-K"
        val rolString = preferences[KEY_USER_ROLE] ?: UserRole.TECNICO.name
        val rol = try {
            UserRole.valueOf(rolString)
        } catch (e: Exception) {
            UserRole.TECNICO
        }
        UserSession(nombre, rut, rol)
    }

    suspend fun saveUserSession(nombre: String, rut: String, rol: UserRole) {
        context.dataStore.edit { preferences ->
            preferences[KEY_USER_NAME] = nombre
            preferences[KEY_USER_RUT] = rut
            preferences[KEY_USER_ROLE] = rol.name
        }
    }

    val themeModeFlow: Flow<ThemeMode> = context.dataStore.data.map { preferences ->
        val raw = preferences[KEY_THEME_MODE] ?: ThemeMode.SYSTEM.name
        try {
            ThemeMode.valueOf(raw)
        } catch (e: Exception) {
            ThemeMode.SYSTEM
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { preferences ->
            preferences[KEY_THEME_MODE] = mode.name
        }
    }

    val offlineSimulationFlow: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[KEY_OFFLINE_SIMULATION] ?: false
    }

    suspend fun setOfflineSimulation(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[KEY_OFFLINE_SIMULATION] = enabled
        }
    }

    val biometricsEnabledFlow: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[KEY_BIOMETRICS_ENABLED] ?: true
    }

    suspend fun setBiometricsEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[KEY_BIOMETRICS_ENABLED] = enabled
        }
    }

    val apiBaseUrlFlow: Flow<String> = context.dataStore.data.map { preferences ->
        normalizeBaseUrl(preferences[KEY_API_BASE_URL] ?: DEFAULT_API_BASE_URL)
    }

    suspend fun setApiBaseUrl(url: String) {
        val normalized = normalizeBaseUrl(url)
        context.dataStore.edit { preferences ->
            preferences[KEY_API_BASE_URL] = normalized
        }
    }

    val rememberUserFlow: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[KEY_REMEMBER_USER] ?: true
    }

    val rememberedRutFlow: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[KEY_REMEMBERED_RUT] ?: ""
    }

    suspend fun saveRememberPreference(remember: Boolean, rut: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_REMEMBER_USER] = remember
            preferences[KEY_REMEMBERED_RUT] = if (remember) rut else ""
        }
    }
}
