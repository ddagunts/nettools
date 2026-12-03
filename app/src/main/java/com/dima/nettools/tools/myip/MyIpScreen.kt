package com.dima.nettools.tools.myip

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dima.nettools.ui.common.ToolScaffold

@Composable
fun MyIpScreen(onBack: () -> Unit, vm: MyIpViewModel = viewModel()) {
    ToolScaffold(vm = vm, onBack = onBack, canRun = true) {
        Text(
            "Asks icanhazip.com for the public IPv4 and IPv6 addresses your traffic comes from.",
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}
