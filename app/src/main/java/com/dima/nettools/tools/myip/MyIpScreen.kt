package com.dima.nettools.tools.myip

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
fun MyIpScreen(onBack: () -> Unit, vm: MyIpViewModel = viewModel()) {
    val lines by vm.lines.collectAsState()
    val running by vm.running.collectAsState()

    ToolScaffold(
        title = "My IP",
        onBack = onBack,
        isRunning = running,
        canRun = true,
        onRun = { vm.runLookup() },
        onStop = { vm.stop() },
        onClear = { vm.clear() },
        onSaveFavorite = { vm.saveAsFavorite() },
        lines = lines,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Looks up your public IPv4 and IPv6 addresses via icanhazip.com.")
        }
    }
}
