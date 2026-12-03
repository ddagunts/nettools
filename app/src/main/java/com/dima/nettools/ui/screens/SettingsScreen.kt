package com.dima.nettools.ui.screens

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dima.nettools.AppContainer
import com.dima.nettools.BuildConfig
import com.dima.nettools.R
import com.dima.nettools.settings.AppSettings
import com.dima.nettools.settings.ThemeMode
import com.dima.nettools.ui.common.AddressFamilySelector
import com.dima.nettools.ui.common.LabeledSwitch
import com.dima.nettools.ui.common.NtCard
import com.dima.nettools.ui.common.SectionLabel
import com.dima.nettools.ui.common.SegmentedChoice
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen() {
    val store = AppContainer.settings
    val scope = rememberCoroutineScope()
    val flow = remember { store.state }
    val loaded by flow.collectAsStateWithLifecycle(initialValue = null)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.tab_settings)) },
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
                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SettingsCard(title = stringResource(R.string.settings_appearance)) {
                Text(stringResource(R.string.settings_theme), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                SegmentedChoice(
                    options = ThemeMode.entries,
                    selected = settings.themeMode,
                    label = {
                        stringResource(
                            when (it) {
                                ThemeMode.Light -> R.string.theme_light
                                ThemeMode.Dark -> R.string.theme_dark
                                ThemeMode.System -> R.string.theme_system
                            }
                        )
                    },
                    onSelect = { scope.launch { store.setThemeMode(it) } },
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    LabeledSwitch(
                        checked = settings.dynamicColor,
                        onCheckedChange = { scope.launch { store.setDynamicColor(it) } },
                        label = stringResource(R.string.settings_dynamic_color),
                    )
                }
            }

            SettingsCard(title = stringResource(R.string.settings_defaults)) {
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
                    label = { Text(stringResource(R.string.settings_dns_resolver)) },
                    placeholder = { Text(stringResource(R.string.hint_resolver)) },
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
                    label = { Text(stringResource(R.string.settings_user_agent)) },
                    placeholder = { Text(AppSettings.DEFAULT_USER_AGENT) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
                )
            }

            SettingsCard(title = stringResource(R.string.settings_about)) {
                Text(stringResource(R.string.settings_version, BuildConfig.VERSION_NAME), style = MaterialTheme.typography.bodyLarge)
                Text(
                    stringResource(R.string.settings_about_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    stringResource(R.string.settings_license),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    NtCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionLabel(title)
            content()
        }
    }
}
