package com.dima.nettools.tools.dns

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dima.nettools.R
import com.dima.nettools.ui.common.BoundTextField
import com.dima.nettools.ui.common.ChipRow
import com.dima.nettools.ui.common.LabeledSwitch
import com.dima.nettools.ui.common.ToolScaffold

@Composable
fun DnsScreen(onBack: () -> Unit, vm: DnsViewModel = viewModel()) {
    val host by vm.host.collectAsStateWithLifecycle()
    val type by vm.type.collectAsStateWithLifecycle()
    val resolver by vm.resolver.collectAsStateWithLifecycle()
    val tcp by vm.tcp.collectAsStateWithLifecycle()

    val resolverSummary = resolver.trim().ifEmpty { stringResource(R.string.options_system_resolver) }
    ToolScaffold(
        vm = vm,
        onBack = onBack,
        canRun = host.isNotBlank(),
        optionsSummary = if (tcp) "$resolverSummary · ${stringResource(R.string.options_tcp)}" else resolverSummary,
        options = {
            BoundTextField(vm.resolver, label = stringResource(R.string.label_resolver), placeholder = stringResource(R.string.hint_resolver))
            LabeledSwitch(tcp, { vm.tcp.value = it }, stringResource(R.string.switch_tcp))
        },
    ) {
        BoundTextField(
            vm.host,
            label = stringResource(R.string.label_name_or_ip),
            placeholder = stringResource(R.string.hint_dns_name),
            onDone = vm::start,
        )
        Column {
            Text(
                stringResource(R.string.label_record_type),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ChipRow {
                DnsEngine.supportedTypes.forEach { t ->
                    FilterChip(selected = type == t, onClick = { vm.type.value = t }, label = { Text(t) })
                }
            }
        }
    }
}
