package com.dima.nettools.tools.ping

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
fun PingScreen(onBack: () -> Unit, vm: PingViewModel = viewModel()) {
    val host by vm.host.collectAsState()
    val count by vm.count.collectAsState()
    val family by vm.family.collectAsState()
    val audibleReply by vm.audibleReply.collectAsState()
    val audibleTimeout by vm.audibleTimeout.collectAsState()
    val lines by vm.lines.collectAsState()
    val running by vm.running.collectAsState()

    ToolScaffold(
        title = "Ping",
        onBack = onBack,
        isRunning = running,
        canRun = host.isNotBlank(),
        onRun = { vm.runPing() },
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
                value = count,
                onValueChange = { vm.count.value = it.filter(Char::isDigit).take(3) },
                label = { Text("Count") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            AddressFamilySelector(selected = family, onSelect = { vm.family.value = it })

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Switch(checked = audibleReply, onCheckedChange = { vm.audibleReply.value = it })
                Text("Beep on reply")
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Switch(checked = audibleTimeout, onCheckedChange = { vm.audibleTimeout.value = it })
                Text("Beep on timeout")
            }
        }
    }
}
