package com.dima.nettools.tools.http

import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dima.nettools.R
import com.dima.nettools.ui.common.AddressFamilySelector
import com.dima.nettools.ui.common.BoundTextField
import com.dima.nettools.ui.common.ChipRow
import com.dima.nettools.ui.common.LabeledSwitch
import com.dima.nettools.ui.common.ToolScaffold
import com.dima.nettools.ui.common.labelRes

@Composable
fun HttpScreen(onBack: () -> Unit, vm: HttpViewModel = viewModel()) {
    val url by vm.url.collectAsStateWithLifecycle()
    val method by vm.method.collectAsStateWithLifecycle()
    val headers by vm.headers.collectAsStateWithLifecycle()
    val family by vm.family.collectAsStateWithLifecycle()
    val follow by vm.followRedirects.collectAsStateWithLifecycle()

    val headerCount = HttpEngine.parseHeaders(headers).size
    val summary = buildList {
        add(stringResource(family.labelRes))
        if (headerCount > 0) add(stringResource(R.string.label_headers) + " ($headerCount)")
        if (!follow) add(stringResource(R.string.options_no_redirects))
    }.joinToString(" · ")

    ToolScaffold(
        vm = vm,
        onBack = onBack,
        canRun = url.isNotBlank(),
        optionsSummary = summary,
        options = {
            BoundTextField(
                vm.headers,
                label = stringResource(R.string.label_headers),
                placeholder = stringResource(R.string.hint_headers),
                singleLine = false,
                minLines = 2,
                maxLines = 6,
                keyboardType = KeyboardType.Ascii,
            )
            AddressFamilySelector(selected = family, onSelect = { vm.family.value = it })
            LabeledSwitch(follow, { vm.followRedirects.value = it }, stringResource(R.string.switch_follow_redirects))
        },
    ) {
        BoundTextField(vm.url, label = stringResource(R.string.label_url), placeholder = stringResource(R.string.hint_url), onDone = vm::start)
        ChipRow {
            HttpEngine.methods.forEach { m ->
                FilterChip(selected = method == m, onClick = { vm.method.value = m }, label = { Text(m) })
            }
        }
        if (method !in listOf("GET", "HEAD")) {
            BoundTextField(
                vm.body,
                label = stringResource(R.string.label_body),
                singleLine = false,
                minLines = 3,
                maxLines = 10,
                keyboardType = KeyboardType.Ascii,
            )
        }
    }
}
