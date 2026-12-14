package com.dima.nettools.ui.common

import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.delay

/**
 * Shows [hostState]'s snackbars like Material's SnackbarHost, but without its fade and scale:
 * they appear and disappear at once. Times out the same way (longer when accessibility services
 * ask for it), and TalkBack announces them and can dismiss them.
 */
@Composable
fun InstantSnackbarHost(hostState: SnackbarHostState, modifier: Modifier = Modifier) {
    val data = hostState.currentSnackbarData ?: return
    val accessibility = LocalAccessibilityManager.current
    LaunchedEffect(data) {
        val base = when (data.visuals.duration) {
            SnackbarDuration.Short -> 4_000L
            SnackbarDuration.Long -> 10_000L
            SnackbarDuration.Indefinite -> return@LaunchedEffect
        }
        val timeout = accessibility?.calculateRecommendedTimeoutMillis(
            base,
            containsIcons = true,
            containsText = true,
            containsControls = data.visuals.actionLabel != null,
        ) ?: base
        delay(timeout)
        data.dismiss()
    }
    Snackbar(
        data,
        modifier = modifier.semantics {
            liveRegion = LiveRegionMode.Polite
            dismiss {
                data.dismiss()
                true
            }
        },
    )
}
