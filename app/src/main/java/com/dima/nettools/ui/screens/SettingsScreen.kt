package com.dima.nettools.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dima.nettools.AppContainer
import com.dima.nettools.BuildConfig
import com.dima.nettools.settings.AppSettings
import com.dima.nettools.ui.common.AddressFamilySelector
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen() {
    val store = AppContainer.settings
    val scope = rememberCoroutineScope()
    val loaded by store.state.collectAsStateWithLifecycle(initialValue = null)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        val settings = loaded ?: return@Scaffold
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SettingsCard(title = "Defaults for new tool screens") {
                Text("Address family", style = MaterialTheme.typography.labelLarge)
                AddressFamilySelector(
                    selected = settings.defaultFamily,
                    onSelect = { scope.launch { store.setDefaultFamily(it) } },
                )
                // Local state keeps typing smooth; each change is persisted in the background.
                var resolver by remember { mutableStateOf(settings.defaultDnsResolver) }
                OutlinedTextField(
                    value = resolver,
                    onValueChange = {
                        resolver = it
                        scope.launch { store.setDefaultDnsResolver(it) }
                    },
                    label = { Text("DNS resolver") },
                    placeholder = { Text("Empty = this network's DNS server") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false),
                )
                var userAgent by remember { mutableStateOf(settings.httpUserAgent) }
                OutlinedTextField(
                    value = userAgent,
                    onValueChange = {
                        userAgent = it
                        scope.launch { store.setHttpUserAgent(it) }
                    },
                    label = { Text("HTTP User-Agent") },
                    placeholder = { Text(AppSettings.DEFAULT_USER_AGENT) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
                )
            }

            SettingsCard(title = "About") {
                Text("NetTools ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "Open-source network diagnostics. No ads, no analytics, no tracking. " +
                        "My IP contacts icanhazip.com; Whois uses IANA's RDAP directory and public whois servers.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(title.uppercase(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            content()
        }
    }
}
