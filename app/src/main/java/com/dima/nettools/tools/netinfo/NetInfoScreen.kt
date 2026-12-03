package com.dima.nettools.tools.netinfo

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dima.nettools.ui.common.ToolScaffold

@Composable
fun NetInfoScreen(onBack: () -> Unit, vm: NetInfoViewModel = viewModel()) {
    ToolScaffold(vm = vm, onBack = onBack, canRun = true) {
        Text(
            "Shows the active network, its addresses, gateway, DNS servers and routes, plus every interface.",
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}
