package com.dima.nettools.tools.http

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dima.nettools.ui.common.AddressFamilySelector
import com.dima.nettools.ui.common.ToolScaffold

private val methods = listOf("GET", "HEAD", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")

@Composable
fun HttpScreen(onBack: () -> Unit, vm: HttpViewModel = viewModel()) {
    val url by vm.url.collectAsState()
    val method by vm.method.collectAsState()
    val headers by vm.headers.collectAsState()
    val body by vm.body.collectAsState()
    val family by vm.family.collectAsState()
    val follow by vm.followRedirects.collectAsState()
    val lines by vm.lines.collectAsState()
    val running by vm.running.collectAsState()

    ToolScaffold(
        title = "HTTP",
        onBack = onBack,
        isRunning = running,
        canRun = url.isNotBlank(),
        onRun = { vm.runRequest() },
        onStop = { vm.stop() },
        onClear = { vm.clear() },
        onSaveFavorite = { vm.saveAsFavorite() },
        lines = lines,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = url,
                onValueChange = { vm.url.value = it },
                label = { Text("URL") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(methods) { m ->
                    FilterChip(
                        selected = method == m,
                        onClick = { vm.method.value = m },
                        label = { Text(m) },
                    )
                }
            }
            OutlinedTextField(
                value = headers,
                onValueChange = { vm.headers.value = it },
                label = { Text("Headers (one per line, Name: Value)") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                maxLines = 5,
            )
            if (method !in listOf("GET", "HEAD", "DELETE")) {
                OutlinedTextField(
                    value = body,
                    onValueChange = { vm.body.value = it },
                    label = { Text("Body") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 6,
                )
            }
            AddressFamilySelector(selected = family, onSelect = { vm.family.value = it })
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Switch(checked = follow, onCheckedChange = { vm.followRedirects.value = it })
                Text("Follow redirects")
            }
        }
    }
}
