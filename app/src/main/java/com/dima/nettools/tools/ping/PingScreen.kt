package com.dima.nettools.tools.ping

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
fun PingScreen(onBack: () -> Unit, vm: PingViewModel = viewModel()) {
    val host by vm.host.collectAsStateWithLifecycle()
    val count by vm.count.collectAsStateWithLifecycle()
    val family by vm.family.collectAsStateWithLifecycle()
    val audibleReply by vm.audibleReply.collectAsStateWithLifecycle()
    val audibleTimeout by vm.audibleTimeout.collectAsStateWithLifecycle()

    ToolScaffold(
        vm = vm,
        onBack = onBack,
        canRun = host.isNotBlank(),
        optionsSummary = (count.toIntOrNull() ?: 5).let { pluralStringResource(R.plurals.options_packets, it, it) } + " · " + stringResource(family.labelRes),
        options = {
            BoundTextField(
                vm.count,
                label = stringResource(R.string.label_count),
                keyboardType = KeyboardType.Number,
                filter = { it.filter(Char::isDigit).take(4) },
            )
            AddressFamilySelector(selected = family, onSelect = { vm.family.value = it })
            LabeledSwitch(audibleReply, { vm.audibleReply.value = it }, stringResource(R.string.switch_beep_reply))
            LabeledSwitch(audibleTimeout, { vm.audibleTimeout.value = it }, stringResource(R.string.switch_beep_timeout))
        },
    ) {
        BoundTextField(
            vm.host,
            label = stringResource(R.string.label_host),
            placeholder = stringResource(R.string.hint_ping_host),
            onDone = vm::start,
        )
    }
}
