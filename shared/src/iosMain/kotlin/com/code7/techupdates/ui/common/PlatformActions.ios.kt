package com.code7.techupdates.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.uikit.LocalUIViewController
import com.code7.techupdates.domain.safeUrl
import platform.Foundation.NSURL
import platform.Foundation.setValue
import platform.SafariServices.SFSafariViewController
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIViewController
import platform.UIKit.popoverPresentationController

/** Links open in an in-app Safari view (iOS's Custom Tabs); sharing uses the system share sheet. */
@Composable
actual fun rememberPlatformActions(): PlatformActions {
    val host = LocalUIViewController.current
    return remember(host) { IosPlatformActions(host) }
}

private class IosPlatformActions(
    private val host: UIViewController,
) : PlatformActions {
    override fun openInBrowser(url: String) {
        val nsUrl = safeUrl(url)?.let { NSURL.URLWithString(it) } ?: return
        presenter().presentViewController(SFSafariViewController(uRL = nsUrl), animated = true, completion = null)
    }

    /** iOS's share sheet has no title, so [chooserTitle] is unused; [subject] is the e-mail subject. */
    override fun shareText(
        subject: String,
        text: String,
        chooserTitle: String,
    ) {
        val sheet = UIActivityViewController(activityItems = listOf(text), applicationActivities = null)
        sheet.setValue(subject, forKey = "subject")
        val presenter = presenter()
        // iPad shows the sheet as a popover, which needs an anchor.
        sheet.popoverPresentationController?.sourceView = presenter.view
        presenter.presentViewController(sheet, animated = true, completion = null)
    }

    /** The view controller on top, so a sheet opened over another sheet still appears. */
    private fun presenter(): UIViewController {
        var top = host
        while (true) top = top.presentedViewController ?: return top
    }
}
