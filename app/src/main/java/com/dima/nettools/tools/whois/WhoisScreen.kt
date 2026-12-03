package com.dima.nettools.tools.whois

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dima.nettools.ui.common.BoundTextField
import com.dima.nettools.ui.common.LabeledSwitch
import com.dima.nettools.ui.common.ToolScaffold

@Composable
fun WhoisScreen(onBack: () -> Unit, vm: WhoisViewModel = viewModel()) {
    val query by vm.query.collectAsStateWithLifecycle()
    val follow by vm.followReferrals.collectAsStateWithLifecycle()
    val useRdap by vm.useRdap.collectAsStateWithLifecycle()

    ToolScaffold(vm = vm, onBack = onBack, canRun = query.isNotBlank()) {
        BoundTextField(vm.query, label = "Domain, IP, or ASN", placeholder = "e.g. example.com, 8.8.8.8, AS15169", onDone = vm::start)
        LabeledSwitch(useRdap, { vm.useRdap.value = it }, "Use RDAP for domains (recommended)")
        BoundTextField(vm.server, label = "Whois server")
        LabeledSwitch(follow, { vm.followReferrals.value = it }, "Follow whois referrals")
    }
}
