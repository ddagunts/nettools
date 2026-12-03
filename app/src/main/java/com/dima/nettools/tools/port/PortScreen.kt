package com.dima.nettools.tools.port

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dima.nettools.R
import com.dima.nettools.ui.common.AddressFamilySelector
import com.dima.nettools.ui.common.BoundTextField
import com.dima.nettools.ui.common.ToolScaffold
import com.dima.nettools.ui.common.labelRes

@Composable
fun PortScreen(onBack: () -> Unit, vm: PortViewModel = viewModel()) {
    val host by vm.host.collectAsStateWithLifecycle()
    val ports by vm.ports.collectAsStateWithLifecycle()
    val family by vm.family.collectAsStateWithLifecycle()

    ToolScaffold(
        vm = vm,
        onBack = onBack,
        canRun = host.isNotBlank() && PortParser.parse(ports).isNotEmpty(),
        optionsSummary = stringResource(family.labelRes),
        options = { AddressFamilySelector(selected = family, onSelect = { vm.family.value = it }) },
    ) {
        BoundTextField(vm.host, label = stringResource(R.string.label_host), placeholder = stringResource(R.string.hint_host), onDone = vm::start)
        BoundTextField(
            vm.ports,
            label = stringResource(R.string.label_ports),
            placeholder = stringResource(R.string.hint_ports, PortParser.MAX_PORTS),
        )
    }
}
