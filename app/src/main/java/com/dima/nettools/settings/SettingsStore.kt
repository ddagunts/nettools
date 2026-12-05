package com.dima.nettools.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.dima.nettools.BuildConfig
import com.dima.nettools.core.AddressFamily
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class ThemeMode { Light, Dark, System }

data class AppSettings(
    val defaultFamily: AddressFamily = AddressFamily.Auto,
    /** Empty = the active network's DNS servers. */
    val defaultDnsResolver: String = "",
    val defaultDnsType: String = "A",
    val pingSoundReply: Boolean = false,
    val pingSoundTimeout: Boolean = false,
    val httpUserAgent: String = DEFAULT_USER_AGENT,
    val themeMode: ThemeMode = ThemeMode.Light,
    val dynamicColor: Boolean = false,
) {
    companion object {
        val DEFAULT_USER_AGENT = "NetTools/${BuildConfig.VERSION_NAME} (Android)"
    }
}

val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "nettools-settings")

private object Keys {
    val family = stringPreferencesKey("default_family")
    val dnsResolver = stringPreferencesKey("default_dns_resolver")
    val dnsType = stringPreferencesKey("default_dns_type")
    val pingSoundReply = booleanPreferencesKey("ping_sound_reply")
    val pingSoundTimeout = booleanPreferencesKey("ping_sound_timeout")
    val httpUserAgent = stringPreferencesKey("http_user_agent")
    val themeMode = stringPreferencesKey("theme_mode")
    val dynamicColor = booleanPreferencesKey("dynamic_color")
}

class SettingsStore(private val store: DataStore<Preferences>) {

    val state: Flow<AppSettings> = store.data.map { prefs -> prefs.toSettings() }

    private fun Preferences.toSettings(): AppSettings = AppSettings(
        defaultFamily = this[Keys.family]?.let(AddressFamily::parse) ?: AddressFamily.Auto,
        defaultDnsResolver = this[Keys.dnsResolver].orEmpty(),
        defaultDnsType = this[Keys.dnsType] ?: "A",
        pingSoundReply = this[Keys.pingSoundReply] ?: false,
        pingSoundTimeout = this[Keys.pingSoundTimeout] ?: false,
        httpUserAgent = this[Keys.httpUserAgent]?.takeIf { it.isNotBlank() } ?: AppSettings.DEFAULT_USER_AGENT,
        themeMode = this[Keys.themeMode]?.let { v -> ThemeMode.entries.firstOrNull { it.name == v } } ?: ThemeMode.Light,
        dynamicColor = this[Keys.dynamicColor] ?: false,
    )

    suspend fun setDefaultFamily(value: AddressFamily) {
        store.edit { it[Keys.family] = value.name }
    }

    suspend fun setDefaultDnsResolver(value: String) {
        store.edit { it[Keys.dnsResolver] = value.trim() }
    }

    suspend fun setDefaultDnsType(value: String) {
        store.edit { it[Keys.dnsType] = value }
    }

    suspend fun setPingSounds(reply: Boolean, timeout: Boolean) {
        store.edit {
            it[Keys.pingSoundReply] = reply
            it[Keys.pingSoundTimeout] = timeout
        }
    }

    suspend fun setHttpUserAgent(value: String) {
        store.edit { it[Keys.httpUserAgent] = value }
    }

    suspend fun setThemeMode(value: ThemeMode) {
        store.edit { it[Keys.themeMode] = value.name }
    }

    suspend fun setDynamicColor(value: Boolean) {
        store.edit { it[Keys.dynamicColor] = value }
    }
}
