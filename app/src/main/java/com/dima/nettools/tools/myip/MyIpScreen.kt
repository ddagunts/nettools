package com.dima.nettools.tools.myip

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dima.nettools.R
import com.dima.nettools.ui.common.ToolScaffold

@Composable
fun MyIpScreen(onBack: () -> Unit, vm: MyIpViewModel = viewModel()) {
    ToolScaffold(vm = vm, onBack = onBack, canRun = true) {
        Text(
            stringResource(R.string.about_myip),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
