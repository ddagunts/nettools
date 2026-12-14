package com.dima.nettools.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.dima.nettools.R
import com.dima.nettools.core.AddressFamily
import com.dima.nettools.core.Tool
import com.dima.nettools.core.net.NetTarget
import com.dima.nettools.core.net.NetTargets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** Opens [tool] with [prefill] inputs (its params format) and runs it right away. */
fun interface ToolLauncher {
    fun launch(tool: Tool, prefill: Map<String, String>)
}

/** Provided by the app's navigation host; null where tools can't be opened (previews, tests). */
val LocalToolLauncher = staticCompositionLocalOf<ToolLauncher?> { null }

/**
 * A line of output as styled text: IP addresses and host names become tappable links (calling
 * [onTarget]), and [query] matches get a [highlight] background.
 */
fun outputText(
    text: String,
    query: String,
    highlight: Color,
    linkColor: Color,
    onTarget: ((NetTarget) -> Unit)?,
): AnnotatedString {
    val targets = if (onTarget != null) NetTargets.find(text) else emptyList()
    if (query.isBlank() && targets.isEmpty()) return AnnotatedString(text)
    return buildAnnotatedString {
        append(text)
        if (onTarget != null) {
            val linkStyle = TextLinkStyles(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline))
            targets.forEach { t ->
                addLink(LinkAnnotation.Clickable(t.value, linkStyle) { onTarget(t) }, t.start, t.end)
            }
        }
        if (query.isNotBlank()) {
            var from = 0
            while (true) {
                val i = text.indexOf(query, from, ignoreCase = true)
                if (i < 0) break
                addStyle(SpanStyle(background = highlight), i, i + query.length)
                from = i + query.length
            }
        }
    }
}

/**
 * What can be done with an address or host name from the output: copy it, or run a tool on it
 * right away. An IP address has one IP version, so its tools run over that; a name can go either
 * way, so its tools offer IPv4 and IPv6 buttons (tapping the row itself uses the tool's default).
 *
 * Shown as a panel at the bottom of the screen over a dimmed backdrop. It appears and goes away
 * at once (no slide, unlike Material's bottom sheet); Back or a tap outside closes it.
 *
 * [onCopied] gets the confirmation to show, on Android versions that don't show their own.
 */
@Composable
fun AddressActionsSheet(target: NetTarget, onDismiss: () -> Unit, onCopied: (String) -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f))
            .clickable(interactionSource = null, indication = null, onClick = onDismiss),
    ) {
        Popup(
            alignment = Alignment.BottomCenter,
            onDismissRequest = onDismiss,
            properties = PopupProperties(focusable = true),
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                ActionsContent(target, onDismiss, onCopied)
            }
        }
    }
}

@Composable
private fun ActionsContent(target: NetTarget, onDismiss: () -> Unit, onCopied: (String) -> Unit) {
    val clipboard = LocalClipboard.current
    val launcher = LocalToolLauncher.current
    val scope = rememberCoroutineScope()
    val value = target.value
    val copiedMessage = stringResource(if (target.isName) R.string.msg_name_copied else R.string.msg_address_copied)

    Column {
        Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 8.dp)) {
            SelectionContainer {
                Text(value, style = MaterialTheme.typography.titleMedium, fontFamily = FontFamily.Monospace)
            }
            Text(
                stringResource(
                    when (target.family) {
                        AddressFamily.V4 -> R.string.address_v4
                        AddressFamily.V6 -> R.string.address_v6
                        AddressFamily.Auto -> R.string.name_host
                    }
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 8.dp))
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp),
        ) {
            ActionItem(
                Icons.Default.ContentCopy,
                stringResource(if (target.isName) R.string.action_copy_name else R.string.action_copy_address),
            ) {
                scope.launch {
                    clipboard.copyText(value, value)
                    onDismiss()
                    if (needsCopyConfirmation) onCopied(copiedMessage)
                }
            }
            if (launcher != null) {
                val launch = { tool: Tool, prefill: Map<String, String> ->
                    onDismiss()
                    launcher.launch(tool, prefill)
                }
                if (target.isName) NameActions(value, launch) else AddressActions(target, launch)
            }
        }
    }
}

@Composable
private fun AddressActions(target: NetTarget, launch: (Tool, Map<String, String>) -> Unit) {
    val ip = target.value
    // Whois and reverse DNS know nothing of a link-local scope id (fe80::1%wlan0).
    val bare = ip.substringBefore('%')
    val version = target.family.label
    val onFamily = mapOf("host" to ip, "family" to target.family.name)
    ActionItem(Tool.Ping.icon, stringResource(R.string.address_ping, version)) { launch(Tool.Ping, onFamily) }
    ActionItem(Tool.Traceroute.icon, stringResource(R.string.address_traceroute, version)) { launch(Tool.Traceroute, onFamily) }
    ActionItem(Tool.Port.icon, stringResource(R.string.address_ports, version)) { launch(Tool.Port, onFamily) }
    ActionItem(Tool.Dns.icon, stringResource(R.string.address_ptr)) { launch(Tool.Dns, mapOf("host" to bare, "type" to "PTR")) }
    ActionItem(Tool.Whois.icon, stringResource(R.string.tool_whois)) { launch(Tool.Whois, mapOf("query" to bare)) }
}

@Composable
private fun NameActions(name: String, launch: (Tool, Map<String, String>) -> Unit) {
    // Whois answers for the registered domain (example.co.uk), not for www.example.co.uk.
    val whoisName by produceState(initialValue = name, name) {
        value = withContext(Dispatchers.IO) { registrableDomain(name) }
    }
    FamilyToolItem(Tool.Ping, stringResource(R.string.tool_ping), name, launch)
    FamilyToolItem(Tool.Traceroute, stringResource(R.string.tool_traceroute), name, launch)
    FamilyToolItem(Tool.Port, stringResource(R.string.name_ports), name, launch)
    val dnsLabel = stringResource(R.string.name_dns)
    val dnsTypes = listOf("A", "AAAA")
    ActionItem(
        icon = Tool.Dns.icon,
        label = dnsLabel,
        choices = dnsTypes.map { it to stringResource(R.string.name_dns_type, dnsLabel, it) },
        onChoice = { i -> launch(Tool.Dns, mapOf("host" to name, "type" to dnsTypes[i])) },
    ) { launch(Tool.Dns, mapOf("host" to name)) }
    ActionItem(Tool.Http.icon, stringResource(R.string.name_https)) { launch(Tool.Http, mapOf("url" to "https://$name/")) }
    ActionItem(Tool.Whois.icon, stringResource(R.string.name_whois, whoisName)) { launch(Tool.Whois, mapOf("query" to whoisName)) }
}

/** A tool that resolves [name] itself: IPv4 and IPv6 buttons force the IP version. */
@Composable
private fun FamilyToolItem(tool: Tool, label: String, name: String, launch: (Tool, Map<String, String>) -> Unit) {
    val families = listOf(AddressFamily.V4, AddressFamily.V6)
    ActionItem(
        icon = tool.icon,
        label = label,
        choices = families.map { it.label to stringResource(R.string.name_action_over, label, it.label) },
        onChoice = { i -> launch(tool, mapOf("host" to name, "family" to families[i].name)) },
    ) { launch(tool, mapOf("host" to name)) }
}

/** The registered domain of [name] per the public suffix list (bundled with OkHttp), else [name]. */
private fun registrableDomain(name: String): String =
    runCatching { "https://$name/".toHttpUrlOrNull()?.topPrivateDomain() }.getOrNull() ?: name

/**
 * One action. [choices], if any, are small buttons after the label (button text to spoken label,
 * e.g. "IPv6" to "Ping over IPv6") that run the action with that choice; tapping the row itself
 * runs it with the tool's own default.
 */
@Composable
private fun ActionItem(
    icon: ImageVector,
    label: String,
    choices: List<Pair<String, String>> = emptyList(),
    onChoice: (Int) -> Unit = {},
    onClick: () -> Unit,
) {
    ListItem(
        headlineContent = { Text(label) },
        leadingContent = { Icon(icon, contentDescription = null) },
        trailingContent = choices.takeIf { it.isNotEmpty() }?.let { list ->
            @Composable {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    list.forEachIndexed { i, (text, spoken) ->
                        FilledTonalButton(
                            onClick = { onChoice(i) },
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            modifier = Modifier.semantics { contentDescription = spoken },
                        ) { Text(text) }
                    }
                }
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable(onClick = onClick).padding(horizontal = 8.dp),
    )
}
