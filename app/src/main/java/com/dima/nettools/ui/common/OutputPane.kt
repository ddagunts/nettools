package com.dima.nettools.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dima.nettools.core.result.LineEvent

/** One line of tool output with a colored gutter marking its kind. */
@Composable
fun OutputRow(line: LineEvent, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .fillMaxHeight()
                .background(gutterColor(line)),
        )
        SelectionContainer {
            Text(
                text = line.text.ifEmpty { " " },
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = contentColor(line),
                modifier = Modifier.padding(start = 10.dp, end = 10.dp, top = 1.dp, bottom = 1.dp),
            )
        }
    }
}

@Composable
private fun gutterColor(line: LineEvent): Color = when (line) {
    is LineEvent.Info -> Color.Transparent
    is LineEvent.Warn -> MaterialTheme.colorScheme.tertiary
    is LineEvent.Err -> MaterialTheme.colorScheme.error
    is LineEvent.Done -> MaterialTheme.colorScheme.secondary
    is LineEvent.Output -> MaterialTheme.colorScheme.outlineVariant
}

@Composable
private fun contentColor(line: LineEvent): Color = when (line) {
    is LineEvent.Info -> MaterialTheme.colorScheme.onSurfaceVariant
    is LineEvent.Warn -> MaterialTheme.colorScheme.tertiary
    is LineEvent.Err -> MaterialTheme.colorScheme.error
    is LineEvent.Done -> MaterialTheme.colorScheme.secondary
    is LineEvent.Output -> MaterialTheme.colorScheme.onSurface
}
