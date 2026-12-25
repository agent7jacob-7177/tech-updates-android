package com.code7.techupdates.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.uikit.LocalUIViewController
import com.code7.techupdates.domain.safeMailto
import com.code7.techupdates.domain.safeUrl
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSURL
import platform.Foundation.setValue
import platform.SafariServices.SFSafariViewController
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.UIKit.UIModalPresentationOverFullScreen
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
        val browser = SFSafariViewController(uRL = nsUrl)
        // The default transition pushes the app's own view aside. A list that changes meanwhile (the opened story is
        // marked read) then reports its accessibility frames shifted, and VoiceOver acts on the wrong element.
        browser.modalPresentationStyle = UIModalPresentationOverFullScreen
        presenter().presentViewController(browser, animated = true, completion = null)
    }

    /** Hands the `mailto:` link to the system, which opens the Mail app (or does nothing without a mail account). */
    override fun openMail(mailto: String) {
        val nsUrl = safeMailto(mailto)?.let { NSURL.URLWithString(it) } ?: return
        UIApplication.sharedApplication.openURL(nsUrl, options = emptyMap<Any?, Any>(), completionHandler = null)
    }

    /** iOS's share sheet has no title, so [chooserTitle] is unused; [subject] is the e-mail subject. */
    @OptIn(ExperimentalForeignApi::class)
    override fun shareText(
        subject: String,
        text: String,
        chooserTitle: String,
    ) {
        val sheet = UIActivityViewController(activityItems = listOf(text), applicationActivities = null)
        sheet.setValue(subject, forKey = "subject")
        val presenter = presenter()
        // iPad shows the sheet as a popover, which needs an anchor: the middle of the screen, no arrow.
        sheet.popoverPresentationController?.let { popover ->
            popover.sourceView = presenter.view
            popover.sourceRect =
                presenter.view.bounds.useContents { CGRectMake(size.width / 2, size.height / 2, 0.0, 0.0) }
            popover.permittedArrowDirections = 0uL
        }
        presenter.presentViewController(sheet, animated = true, completion = null)
    }

    /** The view controller on top, so a sheet opened over another sheet still appears. */
    private fun presenter(): UIViewController {
        var top = host
        while (true) top = top.presentedViewController ?: return top
    }
}
