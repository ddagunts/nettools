package com.dima.nettools.ui.common

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard

suspend fun Clipboard.copyText(label: String, text: String) {
    setClipEntry(ClipEntry(ClipData.newPlainText(label, text)))
}

/** Android 13+ shows its own "Copied" confirmation; older versions need ours. */
val needsCopyConfirmation: Boolean get() = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU

fun Context.shareText(subject: String, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    startActivity(Intent.createChooser(intent, subject))
}
