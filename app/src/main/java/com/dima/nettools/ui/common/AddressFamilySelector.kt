package com.dima.nettools.ui.common

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.dima.nettools.R
import com.dima.nettools.core.AddressFamily

val AddressFamily.labelRes: Int
    get() = when (this) {
        AddressFamily.Auto -> R.string.family_auto
        AddressFamily.V4 -> R.string.family_v4
        AddressFamily.V6 -> R.string.family_v6
    }

@Composable
fun AddressFamilySelector(
    selected: AddressFamily,
    onSelect: (AddressFamily) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Text(
            stringResource(R.string.label_address_family),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 6.dp),
        )
        SegmentedChoice(
            options = AddressFamily.entries,
            selected = selected,
            label = { stringResource(it.labelRes) },
            onSelect = onSelect,
        )
    }
}

/** Single-choice segmented row for a small set of options. */
@Composable
fun <T> SegmentedChoice(
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    SingleChoiceSegmentedButtonRow(modifier = modifier.fillMaxWidth()) {
        options.forEachIndexed { i, opt ->
            SegmentedButton(
                selected = opt == selected,
                onClick = { onSelect(opt) },
                shape = SegmentedButtonDefaults.itemShape(index = i, count = options.size),
            ) { Text(label(opt)) }
        }
    }
}
