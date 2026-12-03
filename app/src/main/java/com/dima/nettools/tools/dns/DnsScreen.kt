package com.dima.nettools.tools.dns

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dima.nettools.ui.common.BoundTextField
import com.dima.nettools.ui.common.LabeledSwitch
import com.dima.nettools.ui.common.ToolScaffold

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DnsScreen(onBack: () -> Unit, vm: DnsViewModel = viewModel()) {
    val host by vm.host.collectAsStateWithLifecycle()
    val type by vm.type.collectAsStateWithLifecycle()
    val tcp by vm.tcp.collectAsStateWithLifecycle()

    ToolScaffold(vm = vm, onBack = onBack, canRun = host.isNotBlank()) {
        BoundTextField(vm.host, label = "Name (or IP for PTR)", placeholder = "e.g. example.com", onDone = vm::start)
        BoundTextField(vm.resolver, label = "Resolver", placeholder = "Empty = this network's DNS server")
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            DnsEngine.supportedTypes.forEach { t ->
                FilterChip(selected = type == t, onClick = { vm.type.value = t }, label = { Text(t) })
            }
        }
        LabeledSwitch(tcp, { vm.tcp.value = it }, "Query over TCP")
    }
}
