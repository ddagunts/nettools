package com.dima.nettools.tools.ping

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
fun PingScreen(onBack: () -> Unit, vm: PingViewModel = viewModel()) {
    val host by vm.host.collectAsStateWithLifecycle()
    val family by vm.family.collectAsStateWithLifecycle()
    val audibleReply by vm.audibleReply.collectAsStateWithLifecycle()
    val audibleTimeout by vm.audibleTimeout.collectAsStateWithLifecycle()

    ToolScaffold(vm = vm, onBack = onBack, canRun = host.isNotBlank()) {
        BoundTextField(vm.host, label = "Host or IP", placeholder = "e.g. 8.8.8.8 or example.com", onDone = vm::start)
        BoundTextField(
            vm.count,
            label = "Count",
            keyboardType = KeyboardType.Number,
            filter = { it.filter(Char::isDigit).take(4) },
        )
        AddressFamilySelector(selected = family, onSelect = { vm.family.value = it })
        LabeledSwitch(audibleReply, { vm.audibleReply.value = it }, "Beep on reply")
        LabeledSwitch(audibleTimeout, { vm.audibleTimeout.value = it }, "Beep on timeout")
    }
}
