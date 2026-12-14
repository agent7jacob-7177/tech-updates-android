package com.code7.techupdates.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.UriHandler

/** Links and sharing, done the platform's way (a seam between the shared UI and the OS). */
interface PlatformActions {
    /** Opens [url] in an in-app browser (Custom Tab / Safari view). Non-http(s) URLs are ignored. */
    fun openInBrowser(url: String)

    /**
     * Opens a `mailto:` link in the mail app. Only the support address is accepted (see `safeMailto`);
     * does nothing when the device has no mail app.
     */
    fun openMail(mailto: String)

    /** Opens [text] (and [subject]) in the system share sheet titled [chooserTitle] (where the OS shows one). */
    fun shareText(
        subject: String,
        text: String,
        chooserTitle: String,
    )
}

/** [PlatformActions] for the current screen. */
@Composable
expect fun rememberPlatformActions(): PlatformActions

/** A [UriHandler] that opens links (Markdown / HTML text) in the in-app browser. */
@Composable
fun rememberCustomTabsUriHandler(): UriHandler {
    val actions = rememberPlatformActions()
    return remember(actions) {
        object : UriHandler {
            override fun openUri(uri: String) = actions.openInBrowser(uri)
        }
    }
}
