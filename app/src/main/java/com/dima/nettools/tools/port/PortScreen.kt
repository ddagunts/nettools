package com.dima.nettools.tools.port

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dima.nettools.ui.common.AddressFamilySelector
import com.dima.nettools.ui.common.ToolScaffold

@Composable
fun PortScreen(onBack: () -> Unit, vm: PortViewModel = viewModel()) {
    val host by vm.host.collectAsState()
    val ports by vm.ports.collectAsState()
    val family by vm.family.collectAsState()
    val lines by vm.lines.collectAsState()
    val running by vm.running.collectAsState()

    ToolScaffold(
        title = "Port check",
        onBack = onBack,
        isRunning = running,
        canRun = host.isNotBlank() && ports.isNotBlank(),
        onRun = { vm.runProbe() },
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
                value = ports,
                onValueChange = { vm.ports.value = it },
                label = { Text("Ports (e.g. 22,80,443 or 8000-8010)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
            AddressFamilySelector(selected = family, onSelect = { vm.family.value = it })
        }
    }
}
