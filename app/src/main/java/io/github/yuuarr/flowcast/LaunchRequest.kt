package io.github.yuuarr.flowcast

import android.content.Intent
import android.net.Uri
import android.os.Build

/**
 * Where an outside intent wants the app to go: the widget buttons, the reminder notification, or
 * "Bagikan ke Flowcast" from another app (a receipt photo, a DANA screenshot or a line of text).
 */
data class LaunchRequest(val route: String, val text: String? = null, val image: Uri? = null) {
    companion object {
        const val ACTION_QUICK_ADD = "io.github.yuuarr.flowcast.QUICK_ADD"
        const val ACTION_NEW_EXPENSE = "io.github.yuuarr.flowcast.NEW_EXPENSE"
        const val ACTION_OPEN_PLAN = "io.github.yuuarr.flowcast.OPEN_PLAN"
        const val MAX_SHARED_TEXT = 1_000

        fun from(intent: Intent?): LaunchRequest? = when (intent?.action) {
            ACTION_QUICK_ADD -> LaunchRequest("entry")
            ACTION_NEW_EXPENSE -> LaunchRequest("tx/new?type=EXPENSE")
            ACTION_OPEN_PLAN -> LaunchRequest("plan")
            Intent.ACTION_SEND -> {
                val image = if (intent.type?.startsWith("image/") == true) intent.stream()?.takeIf(::fromAnotherApp) else null
                val text = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim()?.take(MAX_SHARED_TEXT)?.ifBlank { null }
                if (image == null && text == null) null else LaunchRequest("entry", text, image)
            }
            else -> null
        }

        /**
         * Only `content://` images that another app serves. A `file://` path, or a URI of Flowcast's own
         * provider, would be read with Flowcast's permissions (its database, its private files).
         */
        private fun fromAnotherApp(uri: Uri): Boolean =
            uri.scheme == "content" && uri.authority?.startsWith(BuildConfig.APPLICATION_ID) != true

        private fun Intent.stream(): Uri? =
            if (Build.VERSION.SDK_INT >= 33) getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            else @Suppress("DEPRECATION") (getParcelableExtra(Intent.EXTRA_STREAM) as? Uri)
    }
}
