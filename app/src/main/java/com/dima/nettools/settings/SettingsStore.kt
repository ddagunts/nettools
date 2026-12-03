package com.dima.nettools.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.dima.nettools.BuildConfig
import com.dima.nettools.core.AddressFamily
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class AppSettings(
    val defaultFamily: AddressFamily = AddressFamily.Auto,
    /** Empty = the active network's DNS servers. */
    val defaultDnsResolver: String = "",
    val httpUserAgent: String = DEFAULT_USER_AGENT,
) {
    companion object {
        val DEFAULT_USER_AGENT = "NetTools/${BuildConfig.VERSION_NAME} (Android)"
    }
}

val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "nettools-settings")

private object Keys {
    val family = stringPreferencesKey("default_family")
    val dnsResolver = stringPreferencesKey("default_dns_resolver")
    val httpUserAgent = stringPreferencesKey("http_user_agent")
}

class SettingsStore(private val store: DataStore<Preferences>) {

    val state: Flow<AppSettings> = store.data.map { prefs -> prefs.toSettings() }

    private fun Preferences.toSettings(): AppSettings = AppSettings(
        defaultFamily = this[Keys.family]
            ?.let { runCatching { AddressFamily.valueOf(it) }.getOrNull() }
            ?: AddressFamily.Auto,
        defaultDnsResolver = this[Keys.dnsResolver].orEmpty(),
        httpUserAgent = this[Keys.httpUserAgent]?.takeIf { it.isNotBlank() } ?: AppSettings.DEFAULT_USER_AGENT,
    )

    suspend fun setDefaultFamily(value: AddressFamily) {
        store.edit { it[Keys.family] = value.name }
    }

    suspend fun setDefaultDnsResolver(value: String) {
        store.edit { it[Keys.dnsResolver] = value.trim() }
    }

    suspend fun setHttpUserAgent(value: String) {
        store.edit { it[Keys.httpUserAgent] = value }
    }
}
