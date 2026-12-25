# Sources: changes to the store texts (task 2492)

Status: **draft for Jacob. Nothing has been sent, entered or published, and no live file is changed.**
Written 2026-12-25 against the `sources` branch (up to task 2491). Rules: `docs/SOURCES_PLAN.md`.
"Current" is copied from the files in this repo, which may differ from what is in the two consoles now.

## Read first

Not done, or not confirmed:

1. **Hide a site (task 2490) is not on the branch yet.** `HiddenSites.hide` has no caller. Sentences marked **[2490]** go in only if it ships.
2. **Google news declaration:** the repo and the Play Console task (927) have no record that it was ever submitted, and there is no current wording. Section 4 is a first draft against the form as Google's help pages describe it, not against the live form.
3. **Console forms were not opened.** Question wording for IARC, App Store age rating and the news declaration is unconfirmed. The computed ratings are not known.
4. No device run and no traffic capture: claims about what is sent come from reading the code.
5. Not legal advice, including on the starter sites' terms.

Gaps in the plan, for Jacob to decide:

- **Timing.** One privacy page serves both apps, including the builds without Sources (0.1.4, 1.0.0). Publish the new policy, listings and forms **with** the update, not before. The policy text below says "from the version that has Sources".
- **Apple guideline 4.2.2** says apps should not primarily be "content aggregators, or a collection of links". My sites is exactly links to other sites. The defence is that reader copies, the library, For you and discussions remain the main app. Risk, not a certain rejection.
- **Apple guideline 5.2.2** requires that display of a third party's content is "specifically permitted" by its terms, with authorization "provided upon request". The plan's terms table is our own reading; keep the term links ready for App Review. It cannot cover sites a user adds.
- **No report or block for feed headlines.** Report, hide and block exist for Hacker News comments only. For a feed the controls are switching it off or removing it (and **[2490]** hiding a site on Hacker News). Lobsters headlines are user-submitted (guideline 1.2).
- **Dates.** Google asks news apps for a clear publication date. A feed entry with no date is shown with the time the app first saw it (`data/FeedRules.kt`, `feedItems`).
- **Background setting's label.** Feeds are refreshed by the job behind "Download articles in the background", whose summary only says "The top 30 stories...". Turning it off also stops background feed refresh. Suggested summary: "The top 30 stories, and your sites' headlines, every few hours".
- **In-app credits** (`settings_attribution`) name only Hacker News, Jina and DuckDuckGo. Suggested addition: "Headlines from other sites come from their public feeds and belong to those sites."
- **Whether Hacker News starts on in My sites** is still open. No text below depends on it.

## Facts the texts rest on (checked in the code)

Paths are under `shared/src/commonMain/kotlin/com/code7/techupdates/`.

| Claim | Code |
|---|---|
| The device asks each site directly, https only. No server of ours | `data/remote/FeedApi.kt` (`refusalOf`, redirects followed only to https) |
| Sent: the address, `User-Agent: Code7TechUpdates/<version> (+https://agent7jacob.com/support/)`, `Accept`, and the site's own `ETag` / `Last-Modified` handed back as `If-None-Match` / `If-Modified-Since`; the IP address as with any request | `FeedApi.kt` (`fetchOnce`), `FeedUrls.kt` (`feedUserAgent`), `AppContainer.kt` |
| No cookies are kept for feed requests | OkHttp is built without a cookie jar (`HttpEngine.android.kt`); Ktor 3.6.2's Darwin engine sets `HTTPCookieStorage` to null (read in Ktor's source, not observed on a device) |
| A feed can redirect, or a page can name a feed, on another host | `FeedApi.kt`, `data/FeedDiscoveryRules.kt` (`advertisedFeeds`) |
| Only sources that are on are fetched: when My sites opens (at most every 30 minutes), on pull to refresh or retry, after adding a site, and in the background job | `data/FeedStoryRepository.kt`, `ui/sources/AddSourceViewModel.kt`, `data/ArticlePrefetcher.kt` |
| The background job follows the article download switch: Wi-Fi unless mobile data is allowed; not on low battery (Android) or in Low Power Mode (iOS) | `app/.../work/BackgroundFetch.kt`, `iosMain/.../work/BgTaskPrefetchScheduler.kt` |
| Adding a website asks that site for the address, then up to 5 feeds the page names and 7 usual feed addresses, before the user confirms | `data/SourceDiscoveryService.kt`, `FeedDiscoveryRules.kt` |
| Feed stories: no reader copy, no Jina request, no preview picture; a tap opens the publisher's page in a Custom Tab (Android) or Safari view (iOS) | `ui/components/StoryRow.kt` ("nothing of it is looked up"), `ArticlePrefetcher.kt` (`isHackerNews`) |
| Hacker News front-page entries in My sites behave as Hacker News stories do today | `data/FeedRules.kt` (`mergeStories`) |
| **DuckDuckGo is asked for the icon of every starter site and of Hacker News when the Sources screen is shown, also for sites that are off**; also for added sites (on or off), **[2490]** hidden sites, a site found in "Add a website" before it is added, and each feed story's source | `ui/sources/SourceRow.kt` (`SiteIcon`), `SourcesScreen.kt`, `AddSourceAnswers.kt`, `ui/feed/FeedUiState.kt` |
| Up to 50 headlines per site are stored, with link, author and time; removing an added site deletes them, switching off does not | `FeedStoryRepository.kt`, `RoomSourceSettings.kt` |

## 1. Privacy policy (one text for both stores)

Live file: `docs/play/privacy-policy.md`, published at https://agent7jacob.com/privacy/techupdates (its effective date matched the repo, 2026-12-22, on 2026-12-25).

#### Header date

Current:

```text
Effective date: 2026-12-22
```

Proposed:

```text
Effective date: <date the update is released>
```

Why: New data flows. In the last sentence of the same paragraph use: "Last updated <date>: added sources (other sites' feeds)."

#### Short version

Current:

```text
There are no accounts, no ads and no analytics or crash-reporting in the app. We run no server and receive no data from the app. To show you stories and articles the app talks directly to a few third-party services, listed below, and those services can see your IP address and the request.
```

Proposed:

```text
There are no accounts, no ads and no analytics or crash-reporting in the app. We run no server and receive no data from the app. To show you stories and articles the app talks directly to a few third-party services and, from the version that has Sources, to the sites you switch on or add. Each of them can see your IP address and the request.
```

Why: Feeds go to any site the user chooses, not to a fixed list.

#### Table: Algolia

Current:

```text
| Algolia Hacker News Search API (hn.algolia.com) | The words you type in search, plus the words of the topic you select, and the ids of stories whose discussion you open; page and filter parameters; your IP address | To list Hacker News stories and load discussions |
```

Proposed:

```text
| Algolia Hacker News Search API (hn.algolia.com) | The words you type in search, plus the words of the topic you select, and the ids of stories whose discussion you open; page and filter parameters; your IP address | To list Hacker News stories (also its front page in My sites) and load discussions |
```

Why: My sites includes the Hacker News front page.

#### Table: Jina Reader

Current:

```text
| Jina Reader (r.jina.ai) | The web address of an article, when you open it and when the app downloads the top 30 stories in the background; your IP address | To get a readable text copy of the article |
```

Proposed:

```text
| Jina Reader (r.jina.ai) | The web address of an article, when you open it and when the app downloads the top 30 stories in the background; your IP address | To get a readable text copy of the article. Never used for stories from other sites' feeds |
```

Why: Keeps the background claim from being read as covering feed stories.

#### Table: DuckDuckGo

Current:

```text
| DuckDuckGo icon service (icons.duckduckgo.com) | The domain name of each story shown; your IP address | To show a small site icon |
```

Proposed:

```text
| DuckDuckGo icon service (icons.duckduckgo.com) | The domain name of each story or source shown; your IP address. On the Sources screen this includes every suggested site and Hacker News, **also the ones that are switched off**, and every site you added. It also includes a site found while you add it, before you confirm, and sites you have hidden **[2490]** | To show a small site icon |
```

Why: The Sources screen asks for icons of sites that are off.

#### Table: two new rows

Current:

_Nothing: new text._

Proposed:

```text
| The sites you switch on or add (The Verge, Lobsters, LWN, EFF, The Conversation, NASA, or any other) | A request for the site's public feed (RSS or Atom); your IP address; the app's name and version with a link to our support page (User-Agent); and the version markers the site sent last time, so an unchanged feed is not downloaded again. No cookies are kept. When My sites is opened or refreshed, after you add a site, and in the background if "Download articles in the background" is on. A site may pass the request on to another address, such as a feed hosting service | To list that site's headlines |
| A website you add | The address you type, and requests for its page and likely feed addresses, with the same details, before you confirm | To find its feed |
```

Why: The core new flow.

#### Table: browser row

Current:

```text
| Your web browser | A web address, only when you tap Open original, Discuss on Hacker News or a link in Settings | To open the page in your browser |
```

Proposed:

```text
| Your web browser (on iPhone and iPad, the in-app Safari view) | A web address, when you tap a story from a feed, Open original, Discuss on Hacker News or a link in Settings | To open the page. The site sees an ordinary browser visit, including any cookies your browser holds for it |
```

Why: One tap on a feed story now opens the site.

#### Policies of the services (new list item)

Current:

_Nothing: new text._

Proposed:

```text
- The sites you switch on or add: each has its own privacy policy. We do not choose or control the sites you add.
```

Why: They are not a fixed list.

#### What stays on your device

Current:

```text
The app stores the following only in its private storage on your phone: your Read later list and reading history (story titles, links and basic details), what the "For you" feature has learned from what you open, read and save, saved copies of the latest feeds, downloaded article text (kept up to 7 days), the web addresses of story images (kept up to 7 days), a cache of images already shown, and your settings (theme, density, feed and topic, image and background-download switches). The "For you" model runs on the device and is not sent anywhere. We cannot see any of this.
```

Proposed:

```text
The app stores the following only in its private storage on your phone: your Read later list and reading history (story titles, links and basic details), what the "For you" feature has learned from what you open, read and save, saved copies of the latest feeds, the sources you switched on or added (name and address), up to 50 recent headlines from each (title, link, author, time), the sites you hid [2490], downloaded article text (kept up to 7 days), the web addresses of story images (kept up to 7 days), a cache of images already shown, and your settings (theme, density, feed and topic, image and background-download switches). The "For you" model runs on the device and is not sent anywhere. We cannot see any of this.
```

Why: New database tables. The next paragraph (Android Auto Backup) already covers them and needs no change.

#### Choices: new list item

Current:

_Nothing: new text._

Proposed:

```text
- In Settings > Sources you can switch any site off, after which the app stops asking it for its feed, or remove a site you added, which also deletes its stored headlines. Icons on the Sources screen are still asked from DuckDuckGo for sites that are off. Stories you saved to Read later stay until you remove them.
```

Why: New controls, and what they do not stop.

#### Choices: third parties

Current:

```text
- Because we hold no data about you, there is nothing for us to delete on our side. Requests to the third parties above go to them.
```

Proposed:

```text
- Because we hold no data about you, there is nothing for us to delete on our side. Questions about requests received by the third parties or sites above go to them.
```

Why: "Requests ... go to them" is unclear once sites are included.

#### iPhone and iPad: links

Current:

```text
- Links. Open original, Discuss on Hacker News and Settings links open in an in-app Safari view provided by Apple. The page you open there is governed by that site's privacy policy.
```

Proposed:

```text
- Links. Stories from feeds, Open original, Discuss on Hacker News and Settings links open in an in-app Safari view provided by Apple. The page you open there is governed by that site's privacy policy.
```

Why: Same Safari view.

#### iPhone and iPad: background

Current:

```text
- Background downloads. When "Download articles in the background" is on, iOS decides when the app may refresh in the background. The app skips the download in Low Power Mode and on mobile data unless you allowed mobile data. You can also turn off Background App Refresh for the app in iOS Settings.
```

Proposed:

```text
- Background downloads. When "Download articles in the background" is on, iOS decides when the app may refresh in the background. The same refresh fetches the feeds of the sites you switched on. The app skips both in Low Power Mode and on mobile data unless you allowed mobile data. You can also turn off Background App Refresh for the app in iOS Settings.
```

Why: The feed refresh runs in the same task.

#### Children

Current:

```text
The app is not directed at children under 13, and it displays unmoderated public comments and web articles. Do not use it if you are under 13.
```

Proposed:

```text
The app is not directed at children under 13, and it displays unmoderated public comments, web articles and headlines from sites you choose. Do not use it if you are under 13.
```

Why: More open content.

#### Third-party content

Current:

```text
Stories and comments come from Hacker News (not affiliated with or endorsed by Y Combinator). Article text belongs to the publishers of each page. The app is open source under the MIT licence: https://github.com/agent7jacob-7177/tech-updates-android.
```

Proposed:

```text
Stories and comments come from Hacker News (not affiliated with or endorsed by Y Combinator). Headlines from other sites come from their public feeds, are shown unchanged with the site's name, and open on the site. Article text and headlines belong to their publishers; no site endorses the app. The app is open source under the MIT licence: https://github.com/agent7jacob-7177/tech-updates-android.
```

Why: Attribution rule of the plan; NASA must not appear to endorse.

## 2. Data safety (Play) and App Privacy (Apple)

**Proposed: no answer changes in either console, and no change to `PrivacyInfo.xcprivacy`.** Search history and web browsing history are already declared as collected, not shared (Apple: not linked, not used for tracking).

- Google defines collect as "transmitting data from your app off a user's device" and web browsing history as "Information about the websites a user has visited" ([Data safety help](https://support.google.com/googleplay/android-developer/answer/10787469)). A typed site address and the feed requests go only to the site the user chose: a user-initiated transfer, which that page exempts from "sharing" when the user reasonably expects it. Treating the background refresh as expected too is our judgement.
- Apple counts data as collected when the developer or its third-party partners can access it beyond answering the request, and lists external vendors and SDKs as partners ([App privacy details](https://developer.apple.com/app-store/app-privacy-details/)). Sites a user picks are neither, as we read it; browsing history is declared anyway.

#### data-safety.md section 0, item 1

Current:

```text
1. **The app is not a self-contained app: it contacts three fixed third-party hosts and, for article images, arbitrary hosts.** Search text, article URLs and site domains leave the device (section 1). The developer runs no server and receives nothing, but the third parties do see the requests and the user's IP address.
```

Proposed:

```text
1. **The app is not a self-contained app: it contacts three fixed third-party hosts, the sites the user switches on or adds, and, for article and preview images, arbitrary hosts.** Search text, article URLs and site domains leave the device (section 1). The developer runs no server and receives nothing, but the third parties and sites see the requests and the user's IP address.
```

Why: Internal audit note.

#### section 1: DuckDuckGo row

Current:

```text
| `icons.duckduckgo.com` (HTTPS) | `S/ui/feed/FeedUiState.kt:39`, `S/ui/reader/ReaderUiState.kt:47`; loaded in `S/ui/components/Favicon.kt:58` | The **domain** of each displayed story (`/ip3/<domain>.ico`). | Whenever a story row, reader header or discussion header is shown. |
```

Proposed:

```text
| `icons.duckduckgo.com` (HTTPS) | `S/ui/feed/FeedUiState.kt`, `S/ui/reader/ReaderUiState.kt`, `S/ui/sources/SourceRow.kt`; loaded in `S/ui/components/Favicon.kt` | The **domain** of each displayed story or source (`/ip3/<domain>.ico`), including sources that are switched off | Story rows, headers, the Sources screen, "Add a website" results |
```

Why: As above.

#### section 1: new row

Current:

_Nothing: new text._

Proposed:

```text
| Sites switched on or added (starter set or user's own; HTTPS only) | `S/data/remote/FeedApi.kt`, `S/data/SourceDiscoveryService.kt` | Feed or page GET: IP, `Code7TechUpdates/<version> (+support page)`, `If-None-Match` / `If-Modified-Since`. No cookies | My sites opened or refreshed, after adding, background job; "Add a website" |
```

Why: New host class.

#### section 1: URL sentence

Current:

```text
No other URLs exist in non-test code (`grep -rE "https?://"` over `app/src/main` and `shared/src/{commonMain,androidMain}`: only HN/Algolia, Jina, DuckDuckGo, the repo/privacy links, `anthropic.com`/`rust-lang.org`/`example.com` inside preview-only sample data). No WebView (grep). No device identifiers (no ANDROID_ID, advertising ID, IMEI) are read or sent: none appear in the source. No location, contacts, camera, microphone, storage access.
```

Proposed:

```text
No other URLs exist in non-test code (`grep -rE "https?://"` over `app/src/main` and `shared/src/{commonMain,androidMain}`: only HN/Algolia, Jina, DuckDuckGo, the six starter sites and their feeds (`domain/StarterSources.kt`), the repo/privacy links, `anthropic.com`/`rust-lang.org`/`example.com` inside preview-only sample data). No WebView (grep). No device identifiers (no ANDROID_ID, advertising ID, IMEI) are read or sent: none appear in the source. No location, contacts, camera, microphone, storage access.
```

Why: No longer true without it.

#### section 1: headers sentence

Current:

```text
The user's HN reading is not linked to an account anywhere; the only identifier visible to those hosts is the IP address and the request itself. The app sets no custom headers or tokens (Ktor clients in `HnApi.kt:28-37` and `ReaderApi.kt:123-131` install only timeout and JSON plugins).
```

Proposed:

```text
The user's HN reading is not linked to an account anywhere; the only identifier visible to those hosts is the IP address and the request itself. The Hacker News and reader clients set no custom headers or tokens; the feed client sets `User-Agent`, `Accept` and the cache validators.
```

Why: The feed client does set headers.

#### section 3: new row

Current:

_Nothing: new text._

Proposed:

```text
| Sources (name, addresses, on or off), up to 50 headlines per site, hidden sites [2490] | tables `sources`, `feed_items`, `hidden_sites` | `S/data/RoomSourceSettings.kt`, `S/data/FeedStoryRepository.kt` |
```

Why: Database 4 to 5.

#### section 5: new row

Current:

_Nothing: new text._

Proposed:

```text
| Headlines, links, authors from site feeds | The sites' own RSS / Atom feeds | Starter set: terms read 2026-12-25 (`docs/SOURCES_PLAN.md`). User-added sites: not checked | Site name on each story; opens on the site |
```

Why: New third-party content.

#### store/ios/LISTING.md, App Privacy paragraph: add a sentence

Current:

_Nothing: new text._

Proposed:

```text
Feeds (Sources) are fetched by the device from sites the user chose; they are not our partners, and the label and privacy manifest do not change.
```

Why: Records the decision.

## 3. Store listings

No publisher is named in either listing: it avoids implying endorsement and trademark packing (Apple 2.3.7). Google's [metadata policy](https://support.google.com/googleplay/android-developer/answer/9898842) has no specific rule on naming publishers that I found. Current text is from the repo files. Screenshots show no Sources screen; no change is required, a new one is optional.

### 3a. Google Play (`docs/play/listing.md`)

App name and category: no change.

#### Short description (72 -> 72 of 80)

Current:

```text
Hacker News reader with topics, search, Read later and offline articles.
```

Proposed:

```text
Hacker News with offline articles, plus headlines from sites you choose.
```

Why: It is no longer only a Hacker News reader. "Offline" stays tied to Hacker News.

#### Full description (paste-ready) (3014 -> 3670 of 4000)

Current:

```text
Code7 Tech Updates is an Android reader for Hacker News. It shows the current Top, Latest and This week stories, lets you filter them by topic or search them, and opens a clean reader copy of each article with the Hacker News discussion alongside.

What you can do

- Browse Top, Latest and This week stories, filter by topic (AI, Machine Learning, Security, Programming, Hardware, Space, Startups) and search.
- Read a reader copy of the linked article with a reading-progress bar, or open the original page in your browser.
- See each story's picture in the list and at the top of the article. You can turn pictures off, and by default they load on Wi-Fi only.
- Read the Hacker News discussion with foldable replies.
- On a tablet, the discussion opens next to the story list.
- Swipe a story right to save it for later, left to mark it as read. Both can be undone. Library keeps your Read later and Read lists on your device.
- For you: a small model that runs on your device learns from the stories you open, read or save and ranks new stories. It is not sent anywhere, and you can reset it in Settings.
- Choose a light, dark or system theme, Material You dynamic colour (Android 12 and later), and Comfortable or Compact density.

Offline behaviour

The app keeps a saved copy of each feed, so it opens with your last stories when you have no connection. If you leave background downloads on (the default), it fetches the article text of the top 30 stories every few hours, on Wi-Fi unless you also allow mobile data, and never when the battery is low, so they open without a network. Downloaded articles are kept for up to 7 days. You can turn this off in Settings. Articles you have not downloaded, the discussion and search need a connection.

No account, no ads, no analytics

There is no sign-in. The app has no ads and no analytics or crash-reporting SDKs. Your Read later list, reading history and learned preferences are stored only on your device. To get stories and articles the app does contact a few services, which receive your IP address and the request they are asked to answer: your search words go to the Algolia Hacker News API, the address of an article goes to the Jina Reader service to get its text, and site domains go to DuckDuckGo to fetch small site icons. Images that an article itself contains are loaded from the sites that host them. With pictures on, the app also asks the websites of the stories in your list for their preview picture. Details are in the privacy policy.

Data sources and credits

- Stories and comments: Hacker News (news.ycombinator.com), via the public Algolia Hacker News Search API.
- Article text: Jina Reader (r.jina.ai). Article content belongs to its original publishers.
- Site icons: DuckDuckGo.
- Fonts: Inter and JetBrains Mono, under the SIL Open Font License.

Code7 Tech Updates is not affiliated with or endorsed by Y Combinator or Hacker News. The source code is open on GitHub (MIT licence).

Questions or feedback: support@agent7jacob.com
```

Proposed:

```text
Code7 Tech Updates is an Android tech news reader, built around Hacker News. It shows the current Top, Latest and This week stories, lets you filter them by topic or search them, and opens a clean reader copy of each article with the Hacker News discussion alongside. You can also follow other sites.

What you can do

- My sites: switch on suggested tech, science and open-source sites, or add a website that publishes a feed (RSS or Atom). Their headlines are listed newest first, together with the Hacker News front page if you like, and open on the site itself.
- Browse Top, Latest and This week stories, filter by topic (AI, Machine Learning, Security, Programming, Hardware, Space, Startups) and search.
- Read a reader copy of the linked article with a reading-progress bar, or open the original page in your browser.
- See each story's picture in the list and at the top of the article. You can turn pictures off, and by default they load on Wi-Fi only.
- Read the Hacker News discussion with foldable replies.
- On a tablet, the discussion opens next to the story list.
- Swipe a story right to save it for later, left to mark it as read. Both can be undone. Library keeps your Read later and Read lists on your device.
- For you: a small model that runs on your device learns from the stories you open, read or save and ranks new stories, including those from your sites. It is not sent anywhere, and you can reset it in Settings.
- Choose a light, dark or system theme, Material You dynamic colour (Android 12 and later), and Comfortable or Compact density.

Offline behaviour

The app keeps a saved copy of each list, so it opens with your last stories when you have no connection. If you leave background downloads on (the default), it fetches the article text of the top 30 Hacker News stories, and new headlines from your sites, every few hours, on Wi-Fi unless you also allow mobile data, and never when the battery is low, so they open without a network. Downloaded articles are kept for up to 7 days. You can turn this off in Settings. Articles you have not downloaded, stories from your sites, the discussion and search need a connection.

No account, no ads, no analytics

There is no sign-in. The app has no ads and no analytics or crash-reporting SDKs. Your Read later list, reading history and learned preferences are stored only on your device. To get stories and articles the app does contact a few services, which receive your IP address and the request they are asked to answer: your search words go to the Algolia Hacker News API, the address of an article goes to the Jina Reader service to get its text, and site domains, including those of suggested sites you have not switched on, go to DuckDuckGo to fetch small site icons. Each site you switch on or add is asked for its feed directly from your device. Images that an article itself contains are loaded from the sites that host them. With pictures on, the app also asks the websites of the stories in your list for their preview picture. Details are in the privacy policy.

Data sources and credits

- Stories and comments: Hacker News (news.ycombinator.com), via the public Algolia Hacker News Search API.
- Other sites: their own public feeds. Headlines belong to their publishers, and no site endorses this app.
- Article text: Jina Reader (r.jina.ai). Article content belongs to its original publishers.
- Site icons: DuckDuckGo.
- Fonts: Inter and JetBrains Mono, under the SIL Open Font License.

Code7 Tech Updates is not affiliated with or endorsed by Y Combinator or Hacker News. The source code is open on GitHub (MIT licence).

Questions or feedback: support@agent7jacob.com
```

Why: Adds My sites, what goes where, and limits "reader copy" and "offline" to Hacker News.

#### Tags note

Current:

```text
Play lets you pick up to 5 tags that vary by category; suggest, if offered: News reader, Technology news, RSS/Feed reader (only if offered; it is not RSS), Read later, Offline reading. UNVERIFIED: the Console tag list is category-specific, choose the closest available.
```

Proposed:

```text
Play lets you pick up to 5 tags that vary by category; suggest, if offered: News reader, Technology news, RSS/Feed reader, Read later, Offline reading.
```

Why: The plan's "not RSS" wording is now wrong: the app reads RSS and Atom.

#### Category reasoning

Current:

```text
**News & Magazines** (Play category `NEWS_AND_MAGAZINES`). The app is a reader for a news aggregator (Hacker News): feeds of current stories, article reader, discussion threads. "Books & Reference" and "Productivity" fit worse.
```

Proposed:

```text
**News & Magazines** (Play category `NEWS_AND_MAGAZINES`). The app is a news aggregator: Hacker News stories, plus headlines from the feeds of sites the user switches on or adds.
```

Why: The app now aggregates by itself. The "UNVERIFIED" note after it is answered in section 4.

#### Claims audit: new row

Current:

_Nothing: new text._

Proposed:

```text
| My sites, add a website, opens on site | `ui/feed/MySites.kt`, `ui/sources/*`, `data/SourceDiscoveryService.kt`, `ui/components/StoryRowOnSite.kt` |
```

Why: Keeps the audit complete.

#### What's new (release notes)

Current:

_Nothing: new text._

Proposed:

```text
New: Sources. Follow more sites in the My sites tab, or add your own if it has an RSS or Atom feed. Their stories open on the site.
```

Why: No release notes text exists in the repo. Under 500 characters. Add "Hide a site from Hacker News lists." [2490]

### 3b. App Store (`store/ios/LISTING.md`)

Name, category, URLs, copyright: no change.

#### Subtitle (27 -> 26 of 30)

Current:

```text
Hacker News reader, offline
```

Proposed:

```text
Hacker News and your sites
```

Why: Covers Sources. "Hacker News" stays descriptive, as approved before.

#### Promotional text (153 -> 117 of 170)

Current:

```text
Top, Latest and This week stories from Hacker News, filtered by topic, with clean offline reader copies and the discussion alongside. No account, no ads.
```

Proposed:

```text
Hacker News with offline reader copies and discussions, plus headlines from the sites you choose. No account, no ads.
```

Why: Says both parts.

#### Keywords (98 -> 92 of 100)

Current:

```text
tech news,read later,startup,programming,ai,security,developer,technology,articles,coding,comments
```

Proposed:

```text
tech news,rss,feeds,read later,startup,programming,ai,security,developer,technology,comments
```

Why: Adds rss and feeds; drops coding and articles to fit.

#### Description (paste-ready) (2742 -> 3388 of 4000)

Current:

```text
Code7 Tech Updates is a reader for Hacker News. It shows the current Top, Latest and This week stories, lets you filter them by topic or search them, and opens a clean reader copy of each article with the Hacker News discussion alongside.

WHAT YOU CAN DO
- Browse Top, Latest and This week stories, filter by topic (AI, Machine Learning, Security, Programming, Hardware, Space, Startups) and search.
- Read a reader copy of the linked article with a reading-progress bar, or open the original page.
- See each story's picture in the list and at the top of the article. You can turn pictures off, and by default they load on Wi-Fi only.
- Read the Hacker News discussion with foldable replies.
- Swipe a story to save it for later or mark it as read. Both can be undone. Library keeps your Read later and Read lists on your iPhone or iPad.
- For you: a small model that runs on your device learns from the stories you open, read or save and ranks new stories. It is not sent anywhere, and you can reset it in Settings.
- Light, dark or system theme, and Comfortable or Compact density.
- On iPad, the discussion opens next to the story list.

OFFLINE
The app keeps a saved copy of each feed, so it opens with your last stories when you have no connection. With background downloads on, iOS lets the app fetch the article text of the top 30 stories from time to time, so they open without a network. Downloaded articles are kept for up to 7 days. You can turn this off in Settings. Articles you have not downloaded, the discussion and search need a connection.

NO ACCOUNT, NO ADS, NO ANALYTICS
There is no sign-in. The app has no ads and no analytics or crash-reporting SDKs. Your Read later list, reading history and learned preferences are stored only on your device. To get stories and articles the app contacts a few services, which receive your IP address and the request they answer: your search words go to the Algolia Hacker News API, the address of an article goes to the Jina Reader service to get its text, and site domains go to DuckDuckGo for small site icons. Images inside an article load from the sites that host them. With pictures on, the app also asks the websites of the stories in your list for their preview picture. Details are in the privacy policy.

DATA SOURCES AND CREDITS
- Stories and comments: Hacker News, via the public Algolia Hacker News Search API.
- Article text: Jina Reader. Article content belongs to its original publishers.
- Site icons: DuckDuckGo.
- Fonts: Inter and JetBrains Mono, under the SIL Open Font License.

Code7 Tech Updates is not affiliated with or endorsed by Y Combinator or Hacker News. The source code is open on GitHub (MIT licence).

Questions or feedback: support@agent7jacob.com
```

Proposed:

```text
Code7 Tech Updates is a tech news reader built around Hacker News. It shows the current Top, Latest and This week stories, lets you filter them by topic or search them, and opens a clean reader copy of each article with the Hacker News discussion alongside. You can also follow other sites.

WHAT YOU CAN DO
- My sites: switch on suggested tech, science and open-source sites, or add a website that publishes a feed (RSS or Atom). Their headlines are listed newest first, with the Hacker News front page if you like, and open on the site itself.
- Browse Top, Latest and This week stories, filter by topic (AI, Machine Learning, Security, Programming, Hardware, Space, Startups) and search.
- Read a reader copy of the linked article with a reading-progress bar, or open the original page.
- See each story's picture in the list and at the top of the article. You can turn pictures off, and by default they load on Wi-Fi only.
- Read the Hacker News discussion with foldable replies.
- Swipe a story to save it for later or mark it as read. Both can be undone. Library keeps your Read later and Read lists on your iPhone or iPad.
- For you: a small model that runs on your device learns from the stories you open, read or save and ranks new stories, including those from your sites. It is not sent anywhere, and you can reset it in Settings.
- Light, dark or system theme, and Comfortable or Compact density.
- On iPad, the discussion opens next to the story list.

OFFLINE
The app keeps a saved copy of each list, so it opens with your last stories when you have no connection. With background downloads on, iOS lets the app fetch the article text of the top 30 Hacker News stories, and new headlines from your sites, from time to time, so they open without a network. Downloaded articles are kept for up to 7 days. You can turn this off in Settings. Articles you have not downloaded, stories from your sites, the discussion and search need a connection.

NO ACCOUNT, NO ADS, NO ANALYTICS
There is no sign-in. The app has no ads and no analytics or crash-reporting SDKs. Your Read later list, reading history and learned preferences are stored only on your device. To get stories and articles the app contacts a few services, which receive your IP address and the request they answer: your search words go to the Algolia Hacker News API, the address of an article goes to the Jina Reader service to get its text, and site domains, including those of suggested sites you have not switched on, go to DuckDuckGo for small site icons. Each site you switch on or add is asked for its feed directly from your device. Images inside an article load from the sites that host them. With pictures on, the app also asks the websites of the stories in your list for their preview picture. Details are in the privacy policy.

DATA SOURCES AND CREDITS
- Stories and comments: Hacker News, via the public Algolia Hacker News Search API.
- Other sites: their own public feeds. Headlines belong to their publishers, and no site endorses this app.
- Article text: Jina Reader. Article content belongs to its original publishers.
- Site icons: DuckDuckGo.
- Fonts: Inter and JetBrains Mono, under the SIL Open Font License.

Code7 Tech Updates is not affiliated with or endorsed by Y Combinator or Hacker News. The source code is open on GitHub (MIT licence).

Questions or feedback: support@agent7jacob.com
```

Why: Same changes as Play.

#### What's New in This Version

Current:

_Nothing: new text._

Proposed:

```text
New: Sources. Follow more sites in the My sites tab, or add your own if it has an RSS or Atom feed. Their stories open on the site.
```

Why: Needed for an update. Add the hide-a-site sentence only with [2490].

#### App Review notes, draft block (981 -> 1370 of 4000)

Current:

```text
Code7 Tech Updates is a native reader for Hacker News built with Kotlin Multiplatform and Compose. It is more than
a wrapper around a website: it keeps offline reader copies of articles (background download of the top stories),
a Read later and Read library on the device, and an on-device "For you" ranking that learns from what the user
opens and saves. No account is needed; there are no ads, purchases or analytics. Comments are shown read-only from
Hacker News, a moderated public site; the app has no posting. Links open in Safari View Controller.
User-generated content controls (guideline 1.2): every comment has a "..." button (or long-press) in the
discussion screen with "Report comment", "Hide comment" and "Block <user>". Reports go to support@agent7jacob.com
(pre-filled email) and the comment can also be flagged on Hacker News; reporting hides the comment on the device.
Blocked users are managed in Settings > Comments > Blocked users, where each can be unblocked.
```

Proposed:

```text
Code7 Tech Updates is a native tech news reader, built around Hacker News, made with Kotlin Multiplatform and Compose. It is more than
a wrapper around a website: it keeps offline reader copies of articles (background download of the top stories),
a Read later and Read library on the device, and an on-device "For you" ranking that learns from what the user
opens and saves. No account is needed; there are no ads, purchases or analytics. Comments are shown read-only from
Hacker News, a moderated public site; the app has no posting. Links open in Safari View Controller.
NEW IN THIS VERSION: Sources (Settings > Sources). Users switch on suggested sites or add a website with an RSS or
Atom feed; headlines appear in News > My sites, unchanged, with the site's name, and open on the publisher's page in
Safari View Controller. The app makes no reader copy of them and never scrapes pages. A site can be switched off or
removed at any time.
User-generated content controls (guideline 1.2): every comment has a "..." button (or long-press) in the
discussion screen with "Report comment", "Hide comment" and "Block <user>". Reports go to support@agent7jacob.com
(pre-filled email) and the comment can also be flagged on Hacker News; reporting hides the comment on the device.
Blocked users are managed in Settings > Comments > Blocked users, where each can be unblocked.
```

Why: Guideline 2.3.1(a): new features must be described specifically in the notes.

#### Answers for App Review (3032 -> 3653 of 4000)

Current:

```text
1. SCREEN RECORDING
Attached: recorded on a physical iPad with build 1.0.0 (14) from TestFlight. It shows browsing the feed, opening Hacker News discussions, saving a story for later and marking one read, the Library, For you and Settings.
Not in the recording, and how to reach it:
- Search: the magnifying glass above the story list.
- Reader copy of an article: open a story, then tap "Read article".
- Report, Hide and Block: the three-dot button beside any comment. Blocked users are listed in Settings > Blocked users.
There is no account registration, login or paid content.

2. PURPOSE AND AUDIENCE
Code7 Tech Updates is a free reader for Hacker News for people who follow technology news. It lists the current Top, Latest and This week stories, opens a clean reader copy of each article that also works offline, keeps Read later and Read lists on the device, and ranks a For you list with a small model that runs only on the device. No ads, purchases or analytics.

3. SETUP AND MAIN FEATURES
No login, setup or sample data is needed.
- News: Top, Latest and This week stories; filter by topic or search.
- Tap a story: reader copy of the article with a progress bar, or open the original page (Safari View Controller).
- Discussion: the Hacker News comments, read-only, with foldable replies. Each comment's menu offers Report comment (an email to support@agent7jacob.com, or "Flag on Hacker News"), Hide comment and Block the author; blocked users are managed in Settings.
- Swipe a story to save it for later or mark it read; Library shows both lists.
- For you: on-device ranking that learns from what is opened, read or saved; reset in Settings.
- iPad: a sidebar and the discussion beside the list; upright, the discussion opens in a sheet.
- Settings: theme, density, pictures, background downloads, blocked users, contact us, privacy policy, credits.

4. EXTERNAL SERVICES
- Algolia Hacker News Search API (public): stories, comments and search.
- Jina Reader (r.jina.ai): reader text of the linked article.
- DuckDuckGo icon service: small site icons.
- The linked websites themselves: the preview picture (og:image) that each page names for sharing; can be switched off in Settings.
Images inside an article load from the sites that host them. The developer runs no server and receives no user data.

5. REGIONS
The app works the same in every country or region; nothing is region-specific.

6. CONTENT AND RIGHTS
Stories and comments are public Hacker News content, shown with their author and a link to the original discussion; article text is fetched on demand from the publisher's page for reading only and belongs to its publisher. The app is not affiliated with Y Combinator or Hacker News; credits are in the description and in Settings > About.

7. USER-GENERATED CONTENT (GUIDELINE 1.2)
The only user-generated content is Hacker News comments, shown read-only; the app has no posting. Users can report a comment (email or Hacker News flag), hide it, and block its author; Hacker News itself is moderated.
```

Proposed:

```text
1. SCREEN RECORDING
Attached: recorded on a physical iPad with build 1.0.0 (14) from TestFlight. It shows browsing the feed, opening Hacker News discussions, saving a story for later and marking one read, the Library, For you and Settings.
Not in the recording, and how to reach it:
- Search: the magnifying glass above the story list.
- Reader copy of an article: open a story, then tap "Read article".
- Report, Hide and Block: the three-dot button beside any comment. Blocked users are listed in Settings > Blocked users.
There is no account registration, login or paid content.

2. PURPOSE AND AUDIENCE
Code7 Tech Updates is a free tech news reader, built around Hacker News, for people who follow technology news. It lists the current Top, Latest and This week stories, opens a clean reader copy of each article that also works offline, keeps Read later and Read lists on the device, and ranks a For you list with a small model that runs only on the device. No ads, purchases or analytics.

3. SETUP AND MAIN FEATURES
No login, setup or sample data is needed.
- News: Top, Latest and This week stories; filter by topic or search.
- Tap a story: reader copy of the article with a progress bar, or open the original page (Safari View Controller).
- Discussion: the Hacker News comments, read-only, with foldable replies. Each comment's menu offers Report comment (an email to support@agent7jacob.com, or "Flag on Hacker News"), Hide comment and Block the author; blocked users are managed in Settings.
- Settings > Sources: switch on suggested sites or add a website with an RSS or Atom feed. News > My sites lists their headlines; a tap opens the publisher's page. No reader copy is made of them.
- Swipe a story to save it for later or mark it read; Library shows both lists.
- For you: on-device ranking that learns from what is opened, read or saved; reset in Settings.
- iPad: a sidebar and the discussion beside the list; upright, the discussion opens in a sheet.
- Settings: theme, density, pictures, background downloads, blocked users, contact us, privacy policy, credits.

4. EXTERNAL SERVICES
- Algolia Hacker News Search API (public): stories, comments and search.
- Jina Reader (r.jina.ai): reader text of the linked article.
- DuckDuckGo icon service: small site icons.
- The public feeds of the sites the user switches on or adds, fetched by the device.
- The linked websites themselves: the preview picture (og:image) that each page names for sharing; can be switched off in Settings.
Images inside an article load from the sites that host them. The developer runs no server and receives no user data.

5. REGIONS
The app works the same in every country or region; nothing is region-specific.

6. CONTENT AND RIGHTS
Stories and comments are public Hacker News content, shown with their author and a link to the original discussion; article text of Hacker News stories is fetched from the publisher's page for reading only and belongs to its publisher. Headlines from other sites come from their public feeds, are shown unchanged with attribution and link straight to the publisher. Suggested sites were chosen after reading their terms; other sites are added by the user. The app is not affiliated with Y Combinator or Hacker News; credits are in the description and in Settings > About.

7. USER-GENERATED CONTENT (GUIDELINE 1.2)
User-generated content is Hacker News comments, shown read-only, and headlines of user-submitted links (Hacker News, Lobsters); the app has no posting. There is no posting in the app. Users can report a comment (email or Hacker News flag), hide it, and block its author; Hacker News itself is moderated.
```

Why: Rights and user content questions change. The screen recording in section 1 of that block shows the old build: record again, including Sources, and update the build number.

## 4. Google Play news declaration

Sources read 2026-12-25:
[News and Magazines policy](https://support.google.com/googleplay/android-developer/answer/9935326),
[requirements](https://support.google.com/googleplay/android-developer/answer/10523915),
[how to declare](https://support.google.com/googleplay/android-developer/answer/16189314).

**In scope** as we read it: the app is listed under News and Magazines, and aggregators are named as covered. Google says in-scope apps without a declaration cannot send updates for review. So check Console first; this applies with or without Sources.

Current wording: **none on record.**

| Form item (wording unconfirmed) | Proposed answer | Why |
|---|---|---|
| Is this a news or magazine app? | Yes, News | Play category is News & Magazines |
| Aggregator? | **Yes** | Google: only if "all or the majority of in-app content is from third party sources". All of ours is |
| Contact information URL | `https://agent7jacob.com/support/` | Required, and also reachable in the app (Settings > Contact us) |
| Parent entity and its type | Jacob Benny John (agent7jacob). Type: "Other: individual developer" (**Jacob to decide**; the choices are Public/state, Commercial/private, Community/not-for-profit, Other) | |
| Main content focus | Science and technology; News and current affairs | |
| Editorial guidelines, memberships, awards, initiatives, YouTube | None | None exist |
| Publishing sources, if asked for text | See below | Aggregators must "provide users with clear information about the publishing sources of third-party content" |


#### Sources statement

Current:

_Nothing: new text._

Proposed:

```text
Code7 Tech Updates has no content of its own. It lists stories from Hacker News and headlines from the public RSS or Atom feeds of sites that the user switches on or adds. Suggested sites: The Verge, Lobsters, LWN, EFF, The Conversation (technology) and NASA. Every story shows its source (site name or domain), its age and, where the feed or Hacker News gives one, its author. Headlines from feeds are unchanged and open on the publisher's site.
```

Why: States the publishing sources. Rows show the author (`ui/components/StoryRow.kt`).

Requirements to check on a device before declaring:

- Source on every article: yes in the rows. Clear date: yes, except undated feed entries (see the gaps).
- Freshness: Google expects current-news content to be no more than 30 days old. Hacker News meets it; a quiet site a user added may show older items.
- Contact link in the app: exists.

## 5. Age rating answers

### 5a. Google Play (IARC, `docs/play/content-rating.md`)

**Proposed: no answer changes.** User-generated content and unrestricted web content are already Yes. Google requires a new questionnaire when an update changes content "that would affect the responses" ([content ratings help](https://support.google.com/googleplay/android-developer/answer/9859655)); as drafted it does not. Read the live questions once before release, in particular any about news. Target audience stays 13+. Only the written reasons change:

#### Intro

Current:

```text
Answers are based on what the app actually shows: a Hacker News reader (story titles, links, points, comment threads written by HN users) and reader copies of arbitrary third-party web articles fetched through Jina Reader (`shared/src/commonMain/kotlin/com/code7/techupdates/data/remote/ReaderApi.kt:130`). The developer curates none of this content. Questionnaire wording changes; match each answer to the nearest current question in Console > App content > Content rating.
```

Proposed:

```text
Answers are based on what the app actually shows: a Hacker News reader (story titles, links, points, comment threads written by HN users) reader copies of arbitrary third-party web articles fetched through Jina Reader, and headlines from the feeds of sites the user switches on or adds, which open on those sites (`shared/src/commonMain/kotlin/com/code7/techupdates/data/remote/ReaderApi.kt:130`). The developer curates none of this content. Questionnaire wording changes; match each answer to the nearest current question in Console > App content > Content rating.
```

Why: More open content.

#### Unrestricted internet access

Current:

```text
| Unrestricted internet access / web browsing | **Partially / Yes for content, No for browser** | There is no WebView or in-app browser (grep: none). Reader copies show text and images from arbitrary websites, and "Open original" / "Discuss on HN" hand a URL to the user's browser (Custom Tab, `shared/src/androidMain/kotlin/com/code7/techupdates/ui/common/PlatformActions.android.kt:27-34`). The app is not itself a browser. If the questionnaire asks "does the app provide unrestricted access to the internet / web content", answer Yes, because linked pages are arbitrary. |
```

Proposed:

```text
| Unrestricted internet access / web browsing | **Yes** | The user can add any website with a feed; its stories open that site in an in-app browser (Custom Tab, `PlatformActions.android.kt`), as "Open original" and "Discuss on HN" already do. The app has no address bar. |
```

Why: The old row says there is no in-app browser, but a Custom Tab is one for this purpose, and iOS already answers Yes.


### 5b. App Store (`store/ios/LISTING.md`)

**Proposed: no existing answer changes.** Apple's [age rating definitions](https://developer.apple.com/help/app-store-connect/reference/app-information/age-ratings-values-and-definitions/):

- Unrestricted web access ("Users can navigate to any webpage within the app or freely browse the web"): already **Yes**.
- User-generated content: already **Yes**.
- Social Media (redistribution or interaction through a feed that "visibly spreads content to many users"): **No**. The app has no likes, comments or sharing inside the app. This item is missing from our table; add it, and answer "Social media disabled for users under 13" as No / not applicable.
- Parental controls, age assurance: No. Switching a source off is not a parental control.

#### Capabilities: unrestricted web access

Current:

```text
| Capabilities: **unrestricted web access** | **Yes** | Article links (any site) open in Safari View Controller inside the app (`shared/src/iosMain/kotlin/com/code7/techupdates/ui/common/PlatformActions.ios.kt:29`), and reader copies show arbitrary third-party text and images |
```

Proposed:

```text
| Capabilities: **unrestricted web access** | **Yes** | Article links and stories from feeds (any site the user adds) open in Safari View Controller inside the app, and reader copies show arbitrary third-party text and images |
```

Why: Reason only.

#### Capabilities: social media (new row)

Current:

_Nothing: new text._

Proposed:

```text
| Capabilities: social media | No | No interaction with or amplification of user content in the app |
```

Why: New row for a capability Apple lists.

#### Expected result

Current:

```text
Expected result: **18+** is likely because of unrestricted web access (it was 17+ in the old scheme).
```

Proposed:

```text
Expected result: **16+** in most regions (Apple lists unrestricted web access under 16+; 17+ is shown on older OS versions). Regional ratings differ. Confirm with the rating App Store Connect shows.
```

Why: Apple's current page lists it under 16+, not 18+. Independent of Sources.

## Pages relied on

- Apple [App Review Guidelines](https://developer.apple.com/app-store/review/guidelines/) (page dated October 16, 2026): 1.2, 2.3.1, 2.3.6, 2.3.7, 4.2.2, 5.1.1, 5.2.2.
- Apple [age rating definitions](https://developer.apple.com/help/app-store-connect/reference/app-information/age-ratings-values-and-definitions/) and [App privacy details](https://developer.apple.com/app-store/app-privacy-details/).
- Google pages linked in sections 2 to 5. None of the news pages says anything about user-added feeds or about content licensing.
