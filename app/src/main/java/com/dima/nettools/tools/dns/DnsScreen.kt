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
import com.dima.nettools.ui.common.ResolverPicker
import com.dima.nettools.ui.common.ToolScaffold

@Composable
fun DnsScreen(onBack: () -> Unit, vm: DnsViewModel = viewModel()) {
    val host by vm.host.collectAsStateWithLifecycle()
    val type by vm.type.collectAsStateWithLifecycle()
    val resolver by vm.resolver.collectAsStateWithLifecycle()
    val tcp by vm.tcp.collectAsStateWithLifecycle()
    val short by vm.short.collectAsStateWithLifecycle()
    val doh = DnsEngine.isDoh(resolver)

    ToolScaffold(
        vm = vm,
        onBack = onBack,
        canRun = host.isNotBlank(),
        optionsSummary = stringResource(if (short) R.string.options_short else R.string.options_full) + " · " +
            stringResource(
                when {
                    doh -> R.string.options_doh
                    tcp -> R.string.options_tcp
                    else -> R.string.options_udp
                }
            ),
        options = {
            LabeledSwitch(short, { vm.short.value = it }, stringResource(R.string.switch_short))
            // DoH always runs over HTTPS; the UDP/TCP choice applies to plain DNS only.
            if (!doh) LabeledSwitch(tcp, { vm.tcp.value = it }, stringResource(R.string.switch_tcp))
        },
    ) {
        BoundTextField(
            vm.host,
            label = stringResource(R.string.label_name_or_ip),
            placeholder = stringResource(R.string.hint_dns_name),
            onDone = vm::start,
        )
        ResolverPicker(value = resolver, onValueChange = { vm.resolver.value = it })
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
