package com.dima.nettools.tools.port

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dima.nettools.ui.common.AddressFamilySelector
import com.dima.nettools.ui.common.BoundTextField
import com.dima.nettools.ui.common.ToolScaffold

@Composable
fun PortScreen(onBack: () -> Unit, vm: PortViewModel = viewModel()) {
    val host by vm.host.collectAsStateWithLifecycle()
    val ports by vm.ports.collectAsStateWithLifecycle()
    val family by vm.family.collectAsStateWithLifecycle()

    ToolScaffold(vm = vm, onBack = onBack, canRun = host.isNotBlank() && PortParser.parse(ports).isNotEmpty()) {
        BoundTextField(vm.host, label = "Host or IP", placeholder = "e.g. example.com", onDone = vm::start)
        BoundTextField(vm.ports, label = "TCP ports", placeholder = "22,80,443 or 8000-8010 (max ${PortParser.MAX_PORTS})")
        AddressFamilySelector(selected = family, onSelect = { vm.family.value = it })
    }
}
