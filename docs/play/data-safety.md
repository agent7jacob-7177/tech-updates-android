# Data safety: Code7 Tech Updates (`com.code7.techupdates`)

Prepared for Play Console > App content > Data safety. Everything below is derived from the source at `origin/main` of this branch. Path abbreviation: `S/` = `shared/src/commonMain/kotlin/com/code7/techupdates/`, `A/` = `app/src/main/`.

## 0. Headline

The "no accounts, no analytics, no ads" expectation HOLDS. No sign-in, no analytics/crash/ads/billing SDK (searched `gradle/libs.versions.toml`, `app/build.gradle.kts`, `shared/build.gradle.kts` for firebase, crashlytics, admob, gms, analytics, sentry, billing, oauth: no hits; dependency list in `app/build.gradle.kts` dependencies block).

Things that CONTRADICT or qualify a naive "data never leaves the device / nothing is collected" claim, in order of importance:

1. **The app is not a self-contained app: it contacts three fixed third-party hosts and, for article images, arbitrary hosts.** Search text, article URLs and site domains leave the device (section 1). The developer runs no server and receives nothing, but the third parties do see the requests and the user's IP address.
2. **Article images load from arbitrary publisher hosts.** Reader copies are rendered with Markdown + Coil (`S/ui/reader/ReaderMarkdown.kt:57` `Coil3ImageTransformerImpl`), which fetches any image URL in the article text directly from its host (no proxy). The set of hosts is not enumerable from code. Cleartext HTTP is not enabled (no `usesCleartextTraffic` in the merged manifest, target SDK 37), so these are HTTPS only.
3. **Background network activity**: a WorkManager job every 3 h (`A/java/com/code7/techupdates/work/BackgroundFetch.kt:20`), on by default (`S/data/local/SettingsStore.kt:138`), sends the URLs of the current top 30 stories to r.jina.ai without any user action (`S/data/ArticlePrefetcher.kt:77-86`). Wi-Fi only by default (`BackgroundFetch.kt:29-34`).
4. **`android:allowBackup="true"` with no backup rules** (`A/AndroidManifest.xml:9`, merged manifest line 25): Android Auto Backup may copy the on-device database (reading history, saved list, learned-preference events) to the user's Google Drive backup, and restore it on a new device. Not developer-accessible, but it is off-device storage by the OS. UNVERIFIED how Play reviewers treat this; consider `android:allowBackup="false"` or `dataExtractionRules` if you want the "stays on device" statement to be strictly true. (Recommendation only; no app code changed.)
5. **Merged manifest has more permissions than the source manifest** (WorkManager): `WAKE_LOCK`, `ACCESS_NETWORK_STATE`, `RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE` (section 2).
6. **Privacy URL** (fixed in task 1004): the app's Settings links to `https://agent7jacob.com/privacy/techupdates` (`S/AppInfo.kt`), the same URL as the Console. It used to link a GitHub Pages file that returned 404.
7. **Third-party article text is stored on device** (up to 7 days, 20 MB, 300 articles; `S/data/ArticleCache.kt:10-16`). It is the publishers' content, fetched via Jina Reader. Copyright/licence of this: see section 5.

## 1. Network hosts and what is sent

| Host | Code | Sent | When |
|---|---|---|---|
| `hn.algolia.com` (Algolia HN Search API, HTTPS) | `S/data/remote/HnApi.kt:59` base; `:43` search; `:54` `items/{id}` | GET params: `hitsPerPage`, `page`, `tags`, `numericFilters`, and **`query` = the user's search text plus the selected topic's search words** (`S/domain/FeedQuery.kt:22,52`). Item requests send a story id (opening discussion/reader). Plus normal HTTP metadata (IP, User-Agent from OkHttp). | Opening/refreshing a feed, searching, loading more, opening a story; background job refreshes the three feeds (`ArticlePrefetcher.kt:74`). |
| `r.jina.ai` (Jina Reader, HTTPS) | `S/data/remote/ReaderApi.kt:130` base; `:100` `client.get(baseUrl + url)` | **The full URL of the article page**, appended to the path. No cookies, no account. IP and User-Agent as above. | When the user opens an article without a cached copy; background prefetch of top 30 (`ArticlePrefetcher.kt:77-86`). |
| `icons.duckduckgo.com` (HTTPS) | `S/ui/feed/FeedUiState.kt:39`, `S/ui/reader/ReaderUiState.kt:47`; loaded in `S/ui/components/Favicon.kt:58` | The **domain** of each displayed story (`/ip3/<domain>.ico`). | Whenever a story row, reader header or discussion header is shown. |
| Arbitrary article image hosts (HTTPS) | `S/ui/reader/ReaderMarkdown.kt:57` | Standard image GET (IP, User-Agent, Referer-less) | When a reader copy contains images. |
| Story websites and their image hosts (HTTPS only) | `S/data/remote/PageImageApi.kt` (start of the page, up to `</head>` or 512 KB), `S/ui/components/StoryRowPicture.kt`, `S/ui/reader/ReaderHero.kt` (the picture) | Plain GETs of the article page and of its `og:image` / `twitter:image` picture (IP, User-Agent). No cookies kept, no identifiers | **For each story row on screen in Comfortable density, also stories the user never opens**, and on the article page. Only while "Show images" is on and, with "Only on Wi-Fi" (default on), on an unmetered network. Never in the background. |
| Browser (Chrome Custom Tab or any browser) | `shared/src/androidMain/kotlin/com/code7/techupdates/ui/common/PlatformActions.android.kt:27-34` | Opens http(s) URLs only (`safeUrl`), in the user's browser, on explicit tap ("Open original", "Discuss on HN", Settings links). Leaves the app; the browser's own privacy rules apply. | User tap. |
| Share sheet | `PlatformActions.android.kt:45-60` | `ACTION_SEND` text of a story to an app the user picks. | User tap. |
| Deep link (inbound only) | `A/AndroidManifest.xml:24-37` | Receives `https://agent7jacob-7177.github.io/code7/#story/<id>`; sends nothing. | External tap. |

No other URLs exist in non-test code (`grep -rE "https?://"` over `app/src/main` and `shared/src/{commonMain,androidMain}`: only HN/Algolia, Jina, DuckDuckGo, the repo/privacy links, `anthropic.com`/`rust-lang.org`/`example.com` inside preview-only sample data). No WebView (grep). No device identifiers (no ANDROID_ID, advertising ID, IMEI) are read or sent: none appear in the source. No location, contacts, camera, microphone, storage access.

The user's HN reading is not linked to an account anywhere; the only identifier visible to those hosts is the IP address and the request itself. The app sets no custom headers or tokens (Ktor clients in `HnApi.kt:28-37` and `ReaderApi.kt:123-131` install only timeout and JSON plugins).

## 2. Permissions (merged release manifest)

Source: `A/AndroidManifest.xml:5` declares only INTERNET. The merged manifest was built with `./gradlew :app:processReleaseManifest --offline` and read at `app/build/intermediates/merged_manifests/release/processReleaseManifest/AndroidManifest.xml:11-21`:

| Permission | From | Why |
|---|---|---|
| `android.permission.INTERNET` | app manifest | Fetch stories, articles, icons. |
| `android.permission.ACCESS_NETWORK_STATE` | WorkManager | Lets WorkManager apply the "unmetered network" constraint (`BackgroundFetch.kt:32`). |
| `android.permission.WAKE_LOCK` | WorkManager | Keeps the CPU awake while the background job runs. |
| `android.permission.RECEIVE_BOOT_COMPLETED` | WorkManager | Re-schedules the periodic job after reboot. |
| `android.permission.FOREGROUND_SERVICE` | WorkManager | Declared by WorkManager's `SystemForegroundService` (`enabled=@bool/enable_system_foreground_service_default`, no `foregroundServiceType`). The app never starts foreground/expedited work (`BackgroundFetch.kt` uses a plain periodic request). UNVERIFIED: whether Play's foreground-service declaration form is requested for this app; it is normally only for type-specific permissions (`FOREGROUND_SERVICE_*`), none present. |
| `com.code7.techupdates.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` | AndroidX core | Internal signature-level permission protecting dynamically registered receivers. Not user-visible. |

No runtime ("dangerous") permissions. No notifications permission and no notification code (grep `Notification` in `app/src/main`, `shared/src/*Main`: none). Exported components: only `MainActivity` (launcher + the https deep link, `autoVerify="false"`, so not a verified App Link).

## 3. What is stored on device

All in the app's private storage.

| What | Where | Code |
|---|---|---|
| Read later list (story snapshot: title, url, author, points, comment count, time, first 4000 chars of story text, saved-at) | Room DB `tech-updates.db`, table `read_later` | `S/data/local/Entities.kt:41`, `AppDatabase.kt:36` |
| Reading history (same snapshot + read-at + how it was marked) | table `read_history` | `Entities.kt:49` |
| Learner events (kind, story snapshot, time) and impressions (which stories were shown, count, time) used by the For you model | tables `learner_events`, `impressions` | `Entities.kt:58,71`; reset: `S/data/RoomLearnerStore.kt:67` |
| Article reader copies (Markdown, 7-day freshness, <=300 entries, <=20 MB) | table `article_cache` | `Entities.kt:83`, `S/data/ArticleCache.kt:10-16` |
| Preview picture addresses (article URL, picture URL or none, time; 7 days, or 24 h for none; at most 1000) | table `article_images` | `Entities.kt`, `S/data/HeroImages.kt` |
| Last feed pages for offline start | `files/feed_pages` | `A/java/com/code7/techupdates/AndroidAppContainer.kt:29` |
| Settings: selected feed, topic, theme, dynamic colour, density, background-download switches | DataStore `settings` | `S/data/local/SettingsStore.kt:145-151` |
| Image cache for icons/article images | Coil default in-memory and disk cache (no custom ImageLoader in code) | `Favicon.kt:58` |

Deleting: "Reset learning" clears events and impressions (`RoomLearnerStore.kt:67-72`); Library "Clear all" clears the Read list (`S/data/local/ReadDao.kt:40`); Read later items can be removed individually; all of it is removed by uninstalling or Android's Clear storage. There is no in-app "delete everything" button and no one-tap clear for article cache (`ArticleCache.clear()` exists at `ArticleCache.kt:62` but a grep finds no caller in app/shared main code, so users cannot clear the article cache in-app; it ages out after 7 days or via Android's Clear storage).

Accounts/login: none. Analytics/crash reporting: none. Ads: none. In-app purchases: none (no billing library).

## 4. Does device-only processing count?

Google's Data safety guidance (https://support.google.com/googleplay/android-developer/answer/10787469) defines, as retrieved on 2026-12-11 (text came through a summarising fetch tool, so the wording below is close but NOT guaranteed verbatim; re-read the page before submitting):

- "Collect" means transmitting data from your app off a user's device.
- "Sharing" refers to transferring user data collected from your app to a third party.
- On-device processing: "User data accessed by your app that is only processed locally on the user's device and not sent off device" need not be disclosed as collected. This covers the Read later list, reading history, learned model, settings, caches: none of it is sent off device by the app, so none of it is "collected".
- Ephemeral processing (data only held in memory and not retained longer than needed for the request) is exempt.
- User-initiated action: transferring data to a third party based on a specific user-initiated action where the user reasonably expects it is not "sharing".
- Service provider: an entity that processes user data on behalf of the developer and based on the developer's instructions; transfers to one are not "sharing".
- Search history type: "Information about what a user has searched for in your app." Web browsing history: "Information about the websites a user has visited."
- IP addresses: disclose based on how you use them.

### Assessment of the third-party traffic

By the definition above, "collect" is about transmission off the device, not about who receives it, so a search term sent to hn.algolia.com is data transmitted off device. The ephemeral exemption is written about the developer's own processing and cannot be claimed for what Algolia or Jina do with requests (their retention is UNVERIFIED: check https://www.algolia.com/policies/privacy and https://jina.ai/legal). Therefore the conservative reading, which this pack adopts, is:

- Search text (+ topic words) to Algolia counts as **In-app search history**, collected.
- Article URLs of stories the user opens (and the top-30 prefetch) to Jina, and story domains to DuckDuckGo, count as **Web browsing history**, collected. (Prefetched URLs are public top stories not chosen by the user, and the domain requests are for displayed stories; one can argue these are not "websites a user has visited". Declaring is the safer reading. Judgement call for the owner.)
- It is **not "shared"** under Google's terms in the recommended answers: the transfer is made to perform the function the user asked for (search, open an article), which the user reasonably expects, and the services are called as API providers for that purpose. UNVERIFIED: Google may regard Jina/DuckDuckGo as third parties rather than "service providers on behalf of the developer"; the user-initiated exemption does not cleanly cover background prefetch and icon requests. If you want the strictest posture, mark Web browsing history as also **shared** (purpose: App functionality). Section 6 notes this alternative.
- **IP address**: every request reveals it to the hosts. The app does not use it (no geolocation, no profiling), so no data type is declared for it; mention in the privacy policy (done).
- The developer receives nothing (no server of its own), so "ephemeral" is also true for the developer side, but that does not change the form answers.

Declaring "no data collected" would be the least defensible choice given the above.

## 5. Third-party content and attribution

| Content | Source | Licence / terms | Attribution in app |
|---|---|---|---|
| Story titles, links, points, comments, authors | Hacker News via Algolia HN Search API | UNVERIFIED: no explicit content licence located in the repo; check https://github.com/HackerNews/API and Algolia's API terms for permitted use | "Stories from Hacker News via the Algolia API ... Not affiliated with Y Combinator." (`shared/src/commonMain/composeResources/values/strings.xml:142`) |
| Article text (Markdown) | Jina Reader `r.jina.ai` of each publisher's page | Copyright remains with publishers; app shows it as a reader copy and caches it 7 days. UNVERIFIED: Jina's terms and whether caching reader copies is acceptable for a Play listing | "Article text via Jina Reader" (same string); reader note "This is a reader copy of the article" (`strings.xml:78` `reader_continue_note`) |
| Site icons | DuckDuckGo icon service | DuckDuckGo terms, UNVERIFIED | "Site icons via DuckDuckGo" |
| Fonts | Inter, JetBrains Mono | SIL OFL 1.1 (`docs/licenses/OFL-Inter.txt`, `OFL-JetBrainsMono.txt`) | Licence files in repo; UNVERIFIED whether an in-app licence screen exists (none seen in Settings) |
| Wikipedia / Wikidata / Commons / YouTube | Not used by this app | n/a | n/a |
| App code | MIT (`LICENSE`) | | `AppInfo.kt:11` |

Play "User Generated Content" policy: the app displays HN comments (third-party UGC) but has no posting, so UGC moderation/report features (required for apps where users create content) do not apply to the app itself; users can leave to Hacker News. UNVERIFIED how Play reviewers classify a read-only comment viewer.

## 6. Play Console Data safety form, question by question

### Data collection and security

| Question | Answer | Basis |
|---|---|---|
| Does your app collect or share any of the required user data types? | **Yes** | Sections 1 and 4: search text and article URLs/domains are transmitted off device. |
| Is all of the user data collected by your app encrypted in transit? | **Yes** | All hosts are HTTPS constants (`HnApi.kt:59`, `ReaderApi.kt:130`, `FeedUiState.kt:39`); no cleartext traffic allowed (no `usesCleartextTraffic`, target SDK 37). |
| Do you provide a way for users to request that their data be deleted? | **No** | The developer holds no user data (no server, no accounts); on-device data is deleted by the user in-app (reset learning, clear history, remove items) or by uninstalling. The third parties' logs are outside the developer's control. If Console requires a URL for a deletion mechanism, none exists; do not claim one. |
| Account creation methods | n/a: the app has no accounts | Section 0. |
| Has your app been independently validated against a global security standard (optional) | No | Nothing in repo indicates otherwise. |
| Committed to Play Families Policy | No | Not designed for children; see privacy policy. |

### Data types

For every type not listed: **Not collected, not shared.**

| Category > Type | Collected | Shared | Ephemeral | Required or optional | Purposes |
|---|---|---|---|---|---|
| App activity > **In-app search history** | Yes | No | No (third-party retention unknown) | Required (search is not skippable when used; the user chooses whether to search) | App functionality |
| Web browsing > **Web browsing history** | Yes | No (see section 4 for the stricter alternative: Yes) | No | Required (article opening and the default-on prefetch; prefetch can be switched off in Settings). Since task 2106 also the preview images: the app asks the websites of listed stories directly, default on, "Show images" switches it off. Same data type, so the form's answers do not change | App functionality |
| App activity > App interactions, Other user-generated content, Other actions | No | No | n/a | n/a | n/a. Opens, saves, read marks stay in the on-device Room DB (`Entities.kt`), never transmitted. |
| Device or other IDs | No | No | n/a | n/a | No identifier is read or sent. |
| Location (approximate/precise) | No | No | n/a | n/a | No permission, no geolocation code. IP address is not used to derive location. |
| Personal info, Financial info, Health and fitness, Messages, Photos and videos, Audio, Files and docs, Calendar, Contacts | No | No | n/a | n/a | No access, no permission. |
| App info and performance (crash logs, diagnostics, other) | No | No | n/a | n/a | No crash/analytics SDK. |

Optional on-device claim to add in the store listing/privacy policy: "Your Read later list, reading history and learned preferences are stored on your device." (True per section 3, subject to the Auto Backup caveat in section 0.4.)

### Things to re-check before submitting

1. Re-read the Google page above (quotes UNVERIFIED verbatim).
2. Decide on the Web browsing history "shared" alternative.
3. Decide on `allowBackup` (section 0.4) and align privacy URLs (section 0.6).
4. Confirm the retention policies of Algolia, Jina and DuckDuckGo and link them (done in privacy-policy.md).
