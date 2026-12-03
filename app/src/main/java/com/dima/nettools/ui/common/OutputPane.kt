package com.dima.nettools.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.dima.nettools.R
import com.dima.nettools.core.result.LineEvent
import com.dima.nettools.core.result.Stat
import com.dima.nettools.core.result.Tone
import com.dima.nettools.ui.theme.OutputTextStyle
import com.dima.nettools.ui.theme.status

/**
 * One line of tool output. Warnings, errors and completion carry a glyph as well as a color, so
 * status never depends on color alone; TalkBack reads the kind before the text.
 */
@Composable
fun OutputRow(
    line: LineEvent,
    wrap: Boolean,
    query: String,
    isCurrentMatch: Boolean,
    modifier: Modifier = Modifier,
) {
    val glyph: String
    val color: Color
    val spokenKind: String?
    when (line) {
        is LineEvent.Warn -> { glyph = "!"; color = MaterialTheme.status.warning; spokenKind = stringResource(R.string.line_warning) }
        is LineEvent.Err -> { glyph = "✕"; color = MaterialTheme.status.error; spokenKind = stringResource(R.string.line_error) }
        is LineEvent.Done -> { glyph = "✓"; color = MaterialTheme.status.success; spokenKind = stringResource(R.string.line_done) }
        is LineEvent.Info -> { glyph = ""; color = MaterialTheme.colorScheme.onSurfaceVariant; spokenKind = null }
        else -> { glyph = ""; color = MaterialTheme.colorScheme.onSurface; spokenKind = null }
    }
    val highlight = MaterialTheme.colorScheme.primaryContainer
    val text = remember(line.text, query, highlight) { highlightMatches(line.text.ifEmpty { " " }, query, highlight) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(if (isCurrentMatch) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surface)
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .then(if (spokenKind != null) Modifier.semantics(mergeDescendants = true) { contentDescription = "$spokenKind: ${line.text}" } else Modifier),
    ) {
        Text(
            glyph,
            style = OutputTextStyle,
            fontWeight = FontWeight.Bold,
            color = color,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(18.dp),
        )
        SelectionContainer(modifier = Modifier.weight(1f)) {
            Text(
                text = text,
                style = OutputTextStyle,
                color = color,
                softWrap = wrap,
                modifier = if (wrap) Modifier else Modifier.horizontalScroll(rememberScrollState()),
            )
        }
    }
}

private fun highlightMatches(text: String, query: String, color: Color): AnnotatedString {
    if (query.isBlank()) return AnnotatedString(text)
    return buildAnnotatedString {
        append(text)
        var from = 0
        while (true) {
            val i = text.indexOf(query, from, ignoreCase = true)
            if (i < 0) break
            addStyle(SpanStyle(background = color), i, i + query.length)
            from = i + query.length
        }
    }
}

/** Bottom cap that closes the output panel's rounded shape. */
@Composable
fun OutputFooter() {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
    ) {
        Column(Modifier.padding(bottom = 10.dp)) {}
    }
}

/** Headline results ("5/5 received · 18.2 ms average · 0% loss") above the raw output. */
@Composable
fun SummaryStrip(stats: List<Stat>, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            stats.forEachIndexed { i, stat ->
                if (i > 0) VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 4.dp).width(1.dp))
                val label = stringResource(stat.label)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp)
                        .semantics(mergeDescendants = true) {},
                ) {
                    Text(
                        stat.value,
                        style = if (stat.value.length > 12) MaterialTheme.typography.bodySmall else MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = toneColor(stat.tone),
                        textAlign = TextAlign.Center,
                    )
                    Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun toneColor(tone: Tone): Color = when (tone) {
    Tone.Neutral -> MaterialTheme.colorScheme.onSurface
    Tone.Good -> MaterialTheme.status.success
    Tone.Warn -> MaterialTheme.status.warning
    Tone.Bad -> MaterialTheme.status.error
}
