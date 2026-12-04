package com.dima.nettools.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.dima.nettools.R
import com.dima.nettools.tools.dns.PublicResolvers

/**
 * DNS resolver choice: the network's own server, a public preset (Cloudflare, Google, Quad9,
 * AdGuard; IPv4, IPv6 and DNS over HTTPS), or a custom address or https:// DoH URL. [value] is ""
 * for the network's server.
 */
@Composable
fun ResolverPicker(value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val trimmed = value.trim()
    // Custom when chosen from the menu, or when the value (e.g. restored from a favorite) isn't a preset.
    var customChosen by rememberSaveable { mutableStateOf(false) }
    val custom = customChosen || (trimmed.isNotEmpty() && PublicResolvers.providerOf(trimmed) == null)
    var expanded by remember { mutableStateOf(false) }

    val systemLabel = stringResource(R.string.resolver_system)
    val customLabel = stringResource(R.string.resolver_custom)
    val dohLabel = stringResource(R.string.resolver_doh)
    val selectedLabel = when {
        custom -> customLabel
        trimmed.isEmpty() -> systemLabel
        else -> PublicResolvers.providerOf(trimmed)?.let {
            "${it.name} · ${if (trimmed == it.doh) dohLabel else trimmed}"
        } ?: trimmed
    }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box {
            OutlinedTextField(
                value = selectedLabel,
                onValueChange = {},
                readOnly = true,
                singleLine = true,
                label = { Text(stringResource(R.string.label_resolver)) },
                trailingIcon = { Icon(Icons.Default.ArrowDropDown, contentDescription = null) },
                textStyle = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.fillMaxWidth(),
            )
            // The read-only field is display only; this overlay is the actual (single) touch target.
            Box(
                Modifier
                    .matchParentSize()
                    .clickable(role = Role.DropdownList, onClickLabel = stringResource(R.string.label_resolver)) { expanded = true },
            )
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                DropdownMenuItem(
                    text = { Text(systemLabel) },
                    onClick = {
                        customChosen = false
                        onValueChange("")
                        expanded = false
                    },
                )
                PublicResolvers.providers.forEach { provider ->
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    (provider.addresses + provider.doh).forEach { address ->
                        val title = if (address == provider.doh) "${provider.name} · $dohLabel" else provider.name
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(title, style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        address,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = FontFamily.Monospace,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            },
                            onClick = {
                                customChosen = false
                                onValueChange(address)
                                expanded = false
                            },
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                DropdownMenuItem(
                    text = { Text(customLabel) },
                    onClick = {
                        customChosen = true
                        if (PublicResolvers.providerOf(trimmed) != null) onValueChange("")
                        expanded = false
                    },
                )
            }
        }
        if (custom) {
            // Local state keeps the cursor stable while typing. External changes are taken only while
            // the field isn't focused, so late echoes of earlier keystrokes can't overwrite the text.
            var text by remember { mutableStateOf(value) }
            var focused by remember { mutableStateOf(false) }
            LaunchedEffect(value, focused) { if (!focused && value != text) text = value }
            OutlinedTextField(
                value = text,
                onValueChange = {
                    text = it
                    onValueChange(it)
                },
                label = { Text(stringResource(R.string.label_custom_resolver)) },
                placeholder = { Text(stringResource(R.string.hint_custom_resolver)) },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { focused = it.isFocused },
            )
        }
    }
}
