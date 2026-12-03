package com.dima.nettools.ui.common

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.dima.nettools.core.AddressFamily

@Composable
fun AddressFamilySelector(
    selected: AddressFamily,
    onSelect: (AddressFamily) -> Unit,
    modifier: Modifier = Modifier,
) {
    val options = AddressFamily.entries
    SingleChoiceSegmentedButtonRow(modifier = modifier.fillMaxWidth()) {
        options.forEachIndexed { i, opt ->
            SegmentedButton(
                selected = opt == selected,
                onClick = { onSelect(opt) },
                shape = SegmentedButtonDefaults.itemShape(index = i, count = options.size),
            ) { Text(opt.label) }
        }
    }
}
