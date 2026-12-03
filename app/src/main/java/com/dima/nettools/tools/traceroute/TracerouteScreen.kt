package com.dima.nettools.tools.traceroute

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dima.nettools.R
import com.dima.nettools.ui.common.AddressFamilySelector
import com.dima.nettools.ui.common.BoundTextField
import com.dima.nettools.ui.common.LabeledSwitch
import com.dima.nettools.ui.common.ToolScaffold
import com.dima.nettools.ui.common.labelRes

@Composable
fun TracerouteScreen(onBack: () -> Unit, vm: TracerouteViewModel = viewModel()) {
    val host by vm.host.collectAsStateWithLifecycle()
    val maxHops by vm.maxHops.collectAsStateWithLifecycle()
    val resolveNames by vm.resolveNames.collectAsStateWithLifecycle()
    val family by vm.family.collectAsStateWithLifecycle()

    ToolScaffold(
        vm = vm,
        onBack = onBack,
        canRun = host.isNotBlank(),
        optionsSummary = (maxHops.toIntOrNull() ?: 30).let { pluralStringResource(R.plurals.options_hops, it, it) } + " · " + stringResource(family.labelRes),
        options = {
            BoundTextField(
                vm.maxHops,
                label = stringResource(R.string.label_max_hops),
                keyboardType = KeyboardType.Number,
                filter = { it.filter(Char::isDigit).take(2) },
            )
            AddressFamilySelector(selected = family, onSelect = { vm.family.value = it })
            LabeledSwitch(resolveNames, { vm.resolveNames.value = it }, stringResource(R.string.switch_resolve_names))
        },
    ) {
        BoundTextField(
            vm.host,
            label = stringResource(R.string.label_host),
            placeholder = stringResource(R.string.hint_trace_host),
            onDone = vm::start,
        )
    }
}
