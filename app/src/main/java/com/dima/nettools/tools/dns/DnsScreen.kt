package com.dima.nettools.tools.dns

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dima.nettools.ui.common.ToolScaffold

@Composable
fun DnsScreen(onBack: () -> Unit, vm: DnsViewModel = viewModel()) {
    val host by vm.host.collectAsState()
    val type by vm.type.collectAsState()
    val resolver by vm.resolver.collectAsState()
    val lines by vm.lines.collectAsState()
    val running by vm.running.collectAsState()

    ToolScaffold(
        title = "DNS",
        onBack = onBack,
        isRunning = running,
        canRun = host.isNotBlank(),
        onRun = { vm.runQuery() },
        onStop = { vm.stop() },
        onClear = { vm.clear() },
        onSaveFavorite = { vm.saveAsFavorite() },
        lines = lines,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = host,
                onValueChange = { vm.host.value = it },
                label = { Text("Host or IP (for PTR)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
            OutlinedTextField(
                value = resolver,
                onValueChange = { vm.resolver.value = it },
                label = { Text("Resolver (empty = system)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(DnsEngine.supportedTypes) { t ->
                    FilterChip(
                        selected = type == t,
                        onClick = { vm.type.value = t },
                        label = { Text(t) },
                    )
                }
            }
        }
    }
}
