package com.dima.nettools.tools.whois

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import com.dima.nettools.ui.common.ToolScaffold

@Composable
fun WhoisScreen(onBack: () -> Unit, vm: WhoisViewModel = viewModel()) {
    val query by vm.query.collectAsState()
    val server by vm.server.collectAsState()
    val follow by vm.followReferrals.collectAsState()
    val lines by vm.lines.collectAsState()
    val running by vm.running.collectAsState()

    ToolScaffold(
        title = "Whois",
        onBack = onBack,
        isRunning = running,
        canRun = query.isNotBlank(),
        onRun = { vm.runWhois() },
        onStop = { vm.stop() },
        onClear = { vm.clear() },
        onSaveFavorite = { vm.saveAsFavorite() },
        lines = lines,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = query,
                onValueChange = { vm.query.value = it },
                label = { Text("Domain, IP, or ASN") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
            OutlinedTextField(
                value = server,
                onValueChange = { vm.server.value = it },
                label = { Text("Whois server") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Switch(checked = follow, onCheckedChange = { vm.followReferrals.value = it })
                Text("Follow referrals (IANA → RIR → registrar)")
            }
        }
    }
}
