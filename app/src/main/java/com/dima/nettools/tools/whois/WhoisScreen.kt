package com.dima.nettools.tools.whois

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dima.nettools.R
import com.dima.nettools.ui.common.BoundTextField
import com.dima.nettools.ui.common.LabeledSwitch
import com.dima.nettools.ui.common.ToolScaffold

@Composable
fun WhoisScreen(onBack: () -> Unit, vm: WhoisViewModel = viewModel()) {
    val query by vm.query.collectAsStateWithLifecycle()
    val server by vm.server.collectAsStateWithLifecycle()
    val follow by vm.followReferrals.collectAsStateWithLifecycle()
    val useRdap by vm.useRdap.collectAsStateWithLifecycle()

    ToolScaffold(
        vm = vm,
        onBack = onBack,
        canRun = query.isNotBlank(),
        optionsSummary = (if (useRdap) "RDAP · " else "") + stringResource(R.string.options_server, server.trim()),
        options = {
            LabeledSwitch(useRdap, { vm.useRdap.value = it }, stringResource(R.string.switch_rdap))
            BoundTextField(vm.server, label = stringResource(R.string.label_whois_server))
            LabeledSwitch(follow, { vm.followReferrals.value = it }, stringResource(R.string.switch_follow_referrals))
        },
    ) {
        BoundTextField(
            vm.query,
            label = stringResource(R.string.label_whois_query),
            placeholder = stringResource(R.string.hint_whois),
            onDone = vm::start,
        )
    }
}
