package com.dima.nettools.tools.traceroute

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dima.nettools.ui.common.AddressFamilySelector
import com.dima.nettools.ui.common.BoundTextField
import com.dima.nettools.ui.common.LabeledSwitch
import com.dima.nettools.ui.common.ToolScaffold

@Composable
fun TracerouteScreen(onBack: () -> Unit, vm: TracerouteViewModel = viewModel()) {
    val host by vm.host.collectAsStateWithLifecycle()
    val resolveNames by vm.resolveNames.collectAsStateWithLifecycle()
    val family by vm.family.collectAsStateWithLifecycle()

    ToolScaffold(vm = vm, onBack = onBack, canRun = host.isNotBlank()) {
        BoundTextField(vm.host, label = "Host or IP", placeholder = "e.g. 1.1.1.1", onDone = vm::start)
        BoundTextField(
            vm.maxHops,
            label = "Max hops",
            keyboardType = KeyboardType.Number,
            filter = { it.filter(Char::isDigit).take(2) },
        )
        AddressFamilySelector(selected = family, onSelect = { vm.family.value = it })
        LabeledSwitch(resolveNames, { vm.resolveNames.value = it }, "Resolve hop names (PTR)")
    }
}
