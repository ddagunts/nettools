package com.dima.nettools.tools.traceroute

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dima.nettools.ui.common.AddressFamilySelector
import com.dima.nettools.ui.common.ToolScaffold

@Composable
fun TracerouteScreen(onBack: () -> Unit, vm: TracerouteViewModel = viewModel()) {
    val host by vm.host.collectAsState()
    val maxHops by vm.maxHops.collectAsState()
    val resolveNames by vm.resolveNames.collectAsState()
    val family by vm.family.collectAsState()
    val lines by vm.lines.collectAsState()
    val running by vm.running.collectAsState()

    ToolScaffold(
        title = "Traceroute",
        onBack = onBack,
        isRunning = running,
        canRun = host.isNotBlank(),
        onRun = { vm.runTrace() },
        onStop = { vm.stop() },
        onClear = { vm.clear() },
        onSaveFavorite = { vm.saveAsFavorite() },
        lines = lines,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = host,
                onValueChange = { vm.host.value = it },
                label = { Text("Host or IP") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
            OutlinedTextField(
                value = maxHops,
                onValueChange = { vm.maxHops.value = it.filter(Char::isDigit).take(2) },
                label = { Text("Max hops") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            AddressFamilySelector(selected = family, onSelect = { vm.family.value = it })
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Switch(checked = resolveNames, onCheckedChange = { vm.resolveNames.value = it })
                Text("Resolve hop names (PTR)")
            }
        }
    }
}
