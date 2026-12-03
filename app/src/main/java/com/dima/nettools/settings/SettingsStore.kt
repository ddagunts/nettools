package com.dima.nettools.settings

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.dima.nettools.core.AddressFamily
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class AppSettings(
    val defaultFamily: AddressFamily = AddressFamily.Auto,
    val defaultDnsResolver: String = "",
    val defaultHttpUserAgent: String = "NetTools/0.1 (Android)",
)

private val Context.dataStore by preferencesDataStore(name = "nettools-settings")

private object Keys {
    val family = stringPreferencesKey("default_family")
    val dnsResolver = stringPreferencesKey("default_dns_resolver")
    val httpUserAgent = stringPreferencesKey("http_user_agent")
}

class SettingsStore(private val context: Context) {

    val state: Flow<AppSettings> = context.dataStore.data.map { prefs -> prefs.toSettings() }

    private fun Preferences.toSettings(): AppSettings = AppSettings(
        defaultFamily = this[Keys.family]?.let { runCatching { AddressFamily.valueOf(it) }.getOrNull() }
            ?: AddressFamily.Auto,
        defaultDnsResolver = this[Keys.dnsResolver].orEmpty(),
        defaultHttpUserAgent = this[Keys.httpUserAgent] ?: "NetTools/0.1 (Android)",
    )

    suspend fun setDefaultFamily(value: AddressFamily) {
        context.dataStore.edit { it[Keys.family] = value.name }
    }

    suspend fun setDefaultDnsResolver(value: String) {
        context.dataStore.edit { it[Keys.dnsResolver] = value }
    }

    suspend fun setHttpUserAgent(value: String) {
        context.dataStore.edit { it[Keys.httpUserAgent] = value }
    }
}
