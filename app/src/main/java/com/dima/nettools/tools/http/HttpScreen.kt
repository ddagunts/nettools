package com.dima.nettools.tools.http

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dima.nettools.ui.common.AddressFamilySelector
import com.dima.nettools.ui.common.BoundTextField
import com.dima.nettools.ui.common.LabeledSwitch
import com.dima.nettools.ui.common.ToolScaffold

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HttpScreen(onBack: () -> Unit, vm: HttpViewModel = viewModel()) {
    val url by vm.url.collectAsStateWithLifecycle()
    val method by vm.method.collectAsStateWithLifecycle()
    val family by vm.family.collectAsStateWithLifecycle()
    val follow by vm.followRedirects.collectAsStateWithLifecycle()

    ToolScaffold(vm = vm, onBack = onBack, canRun = url.isNotBlank()) {
        BoundTextField(vm.url, label = "URL", placeholder = "https://example.com/", onDone = vm::start)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HttpEngine.methods.forEach { m ->
                FilterChip(selected = method == m, onClick = { vm.method.value = m }, label = { Text(m) })
            }
        }
        BoundTextField(
            vm.headers,
            label = "Headers",
            placeholder = "Name: Value (one per line)",
            singleLine = false,
            minLines = 2,
            maxLines = 6,
            keyboardType = KeyboardType.Ascii,
        )
        if (method !in listOf("GET", "HEAD")) {
            BoundTextField(vm.body, label = "Body", singleLine = false, minLines = 3, maxLines = 10, keyboardType = KeyboardType.Ascii)
        }
        AddressFamilySelector(selected = family, onSelect = { vm.family.value = it })
        LabeledSwitch(follow, { vm.followRedirects.value = it }, "Follow redirects")
    }
}
