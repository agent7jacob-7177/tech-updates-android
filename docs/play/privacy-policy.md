# Privacy Policy: Code7 Tech Updates

Effective date: 2026-12-12

This policy covers the app "Code7 Tech Updates" on Android (package `com.code7.techupdates`) and on iPhone and iPad (App Store, bundle ID `com.code7.techupdates`). It is published at https://agent7jacob.com/privacy/techupdates. Last updated 2026-12-12: added the iPhone and iPad section.

## Who we are

Code7 Tech Updates is made by Jacob Benny John (agent7jacob). Contact: support@agent7jacob.com. Website: https://agent7jacob.com.

## Short version

There are no accounts, no ads and no analytics or crash-reporting in the app. We run no server and receive no data from the app. To show you stories and articles the app talks directly to a few third-party services, listed below, and those services can see your IP address and the request.

## What the app sends, and to whom

| Service | What it receives | Why |
|---|---|---|
| Algolia Hacker News Search API (hn.algolia.com) | The words you type in search, plus the words of the topic you select, and the ids of stories whose discussion you open; page and filter parameters; your IP address | To list Hacker News stories and load discussions |
| Jina Reader (r.jina.ai) | The web address of an article, when you open it and when the app downloads the top 30 stories in the background; your IP address | To get a readable text copy of the article |
| DuckDuckGo icon service (icons.duckduckgo.com) | The domain name of each story shown; your IP address | To show a small site icon |
| Websites that host images inside articles | A normal image request; your IP address | To show images that are part of an article reader copy |
| The websites of the stories you see (and the image hosts they use) | A request for the start of the article page, to find its preview image, and a request for that image; your IP address. This can happen for stories in your lists that you have not opened | To show a small image in the story list and a large one on the article page |
| Your web browser | A web address, only when you tap Open original, Discuss on Hacker News or a link in Settings | To open the page in your browser |

All of these connections use HTTPS. The app does not read your location, contacts, photos or any device or advertising identifier, and it asks for no runtime permissions. We do not control what these services keep. Their policies:

- Algolia: https://www.algolia.com/policies/privacy/
- Jina AI: https://jina.ai/legal/
- DuckDuckGo: https://duckduckgo.com/privacy
- Hacker News (content source, only if you open it in your browser): https://www.ycombinator.com/legal/

The browser you use to open links has its own privacy policy.

## What stays on your device

The app stores the following only in its private storage on your phone: your Read later list and reading history (story titles, links and basic details), what the "For you" feature has learned from what you open, read and save, saved copies of the latest feeds, downloaded article text (kept up to 7 days), the web addresses of story images (kept up to 7 days), a cache of images already shown, and your settings (theme, density, feed and topic, image and background-download switches). The "For you" model runs on the device and is not sent anywhere. We cannot see any of this.

Android Auto Backup is enabled for the app (no exclusions are configured), so if you use Android's backup, Android may include this on-device data in your Google backup. That is handled by Google under your Google account, not by us.

## Your choices and deleting data

- Turn off "Download articles in the background" in Settings to stop the automatic article downloads. They run on Wi-Fi unless you also allow mobile data.
- Turn off "Show images" in Settings and the app stops contacting story websites for preview images. "Only on Wi-Fi" (on by default) limits this to Wi-Fi and other unmetered connections. Neither switch changes images inside an article you open.
- "Reset learning" in Settings clears what For you has learned. "Clear all" in the Read list clears reading history. You can remove Read later items one by one.
- Uninstalling the app, or clearing its storage in Android settings, removes all data the app stores on your device.
- Because we hold no data about you, there is nothing for us to delete on our side. Requests to the third parties above go to them.

## iPhone and iPad
The iOS version (App Store bundle ID `com.code7.techupdates`) works the same way as the Android version and handles your data the same way. Everything above applies to it, with these iOS details:
- Same services. It contacts the same services listed in the table above, for the same reasons, and sends nothing to us.
- Links. Open original, Discuss on Hacker News and Settings links open in an in-app Safari view provided by Apple. The page you open there is governed by that site's privacy policy.
- Background downloads. When "Download articles in the background" is on, iOS decides when the app may refresh in the background. The app skips the download in Low Power Mode and on mobile data unless you allowed mobile data. You can also turn off Background App Refresh for the app in iOS Settings.
- Permissions. The iOS app asks for no permissions (no notifications, location, contacts, photos, camera or microphone).
- No tracking. The app does not use Apple's advertising identifier, does not link anything about you with other companies' data, and does not track you as Apple defines it, so it never shows the "Allow to track" prompt. Its privacy manifest (`PrivacyInfo.xcprivacy`, part of the app) declares that the app does not track and contacts no tracking domains; the only system interfaces it lists are on-device ones that Apple asks apps to declare (reading the app's own settings, file dates inside the app's storage, and the time since the device started, used to measure time inside the app).
- Backups. The app keeps its data in its private storage on your device. If you use iCloud Backup or back up your device to a computer, iOS may include that data in the backup. That is handled by Apple under your Apple Account, and we cannot see it.
- Apple. The App Store and TestFlight are run by Apple, and Apple's privacy policy applies to downloading and updating the app: https://www.apple.com/legal/privacy/. If you turn on "Share With App Developers" in your device's privacy settings, Apple may pass us crash reports and usage statistics; that is Apple's feature, controlled by you, and not code in the app.
- Deleting data. Deleting the app from your iPhone or iPad removes everything it stored on the device.

## Children

The app is not directed at children under 13, and it displays unmoderated public comments and web articles. Do not use it if you are under 13.

## Third-party content

Stories and comments come from Hacker News (not affiliated with or endorsed by Y Combinator). Article text belongs to the publishers of each page. The app is open source under the MIT licence: https://github.com/agent7jacob-7177/tech-updates-android.

## Changes

If this policy changes, the new version will be posted at the address above with a new effective date.

## Contact

support@agent7jacob.com
