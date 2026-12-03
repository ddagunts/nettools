package com.dima.nettools.tools.netinfo

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dima.nettools.ui.common.ToolScaffold

@Composable
fun NetInfoScreen(onBack: () -> Unit, vm: NetInfoViewModel = viewModel()) {
    val lines by vm.lines.collectAsState()
    val running by vm.running.collectAsState()

    ToolScaffold(
        title = "Network info",
        onBack = onBack,
        isRunning = running,
        canRun = true,
        onRun = { vm.runDump() },
        onStop = { vm.stop() },
        onClear = { vm.clear() },
        onSaveFavorite = { vm.saveAsFavorite() },
        lines = lines,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Shows the active network, interfaces, addresses, routes, and DNS servers.")
        }
    }
}
