# Sources v2: changes to the store texts (tasks 2492, 2621)

Status: **draft for Jacob. Nothing has been sent, entered or published, and no live file is changed.**
Jacob approved it on 2026-12-25. Later the same day The Conversation was added beside The Verge (task 2657).
Written 2026-12-25 against the `sources` branch (up to task 2616). Rules: `docs/SOURCES_V2_PLAN.md`.
"Current" is copied from the files in this repo, which may differ from what is in the two consoles now.

## What differs from the version you approved on 2026-12-25

The approved version is taken to be this file at commit `59d6995`.

| Where | Approved | Now |
|---|---|---|
| Stories of followed sites | Headlines only, in a "My sites" tab; open on the site; no reader copy, picture or download | In Top, Latest and This week; open in the reader with preview picture and offline copy. The Verge, The Conversation and refusing sites still open on the site |
| Reader service | "Never used for stories from other sites' feeds" | Gets their article addresses: on opening, in the background (the top 30 are shared), and **when you add a website, two of its articles, also if you then do not add it** |
| Hacker News | Always there | Can be switched off or removed |
| Default sources | Hacker News only | Also jacobbennyjohn.com and agent7jacob.com, on new and existing installs |
| "We receive no data" | Said | **Removed**: those two sites are yours and receive requests from every install |
| Privacy policy | Separate rows added to the old table | The whole table is rewritten |
| Data safety, App Privacy | No answer changes | Still none, but it now rests on decision 1 below; the reasons are rewritten |
| News declaration | "No content of its own" | Declares the two blogs as own content; still an aggregator |
| Listings | "Headlines... open on the site"; "offline" for Hacker News only | Rewritten for the above; blogs named; new short description, promotional text and release notes. Subtitle and keywords unchanged |
| Age rating | Unrestricted web access: Yes; expected 16+ | Unchanged answers; reasons updated |
| App Review notes | "Makes no reader copy of them" | Says full articles are shown, names the blogs, asks for a new recording |

## Read first

Not done, or not confirmed:

1. **No device run and no traffic capture**: what is sent comes from reading the code.
2. **Console forms were not opened.** Question wording for IARC, App Store age rating and the news declaration is unconfirmed, and so are the computed ratings.
3. The App Review screen recording and build number are placeholders.
4. Not legal advice, including on the sites' terms.

Decisions for you:

1. **Logs of your two websites.** Both answer through Cloudflare (seen in their response headers, 2026-12-25). What logs or statistics you keep or look at there is not in this repo. The texts assume: nothing that identifies a person or works out where users are. If that is wrong, change the privacy policy and both data forms.
2. **Full articles of starter sites.** `docs/SOURCES_PLAN.md` checked their terms for *headline feeds*. v2 shows full article text of those that allow the reader request. This was not re-checked: The Conversation is CC BY-ND (a reformatted copy may count as a change), LWN has subscriber content, Lobsters entries link to third parties. Task 2657: The Conversation now opens on its own site; LWN's free articles are CC BY-SA 4.0 (https://lwn.net/op/FAQ.lwn). Apple 5.2.2 asks for permission "specifically permitted" by the terms. The plan records that you accepted this risk; the texts therefore no longer say the suggested sites were chosen after reading their terms.
3. **Apple 4.2.2** (aggregators) weighs more now. The defence: offline reader, library, For you, discussions.

Gaps in the plan:

- **Timing.** One privacy page serves both apps, including builds without Sources (0.1.4, 1.0.0). Publish the policy, listings and forms **with** the update.
- **"Refused" is not remembered for sites that were never checked.** A suggested site you add is not checked until "Check again"; if the reader service refuses one of its stories, the story shows a note with a button to the site. The texts say "where the site allows it".
- **A Hacker News story linking to The Verge** or to a refusing site is still read through the reader service, as before. The "not used" sentence is therefore limited to the feed's own stories.
- **The check ignores what you do next.** The two addresses are already sent when the preview appears.
- **No report or block for site stories.** The controls are switching off or removing the source (and hiding a site from the Hacker News lists). Lobsters links are user-submitted (guideline 1.2).
- **Dates.** A feed entry with no date is shown with an estimated one (`data/FeedRules.kt`, `feedItems`); Google asks for a clear publication date.

## Facts the texts rest on (checked in the code)

Paths are under `shared/src/commonMain/kotlin/com/code7/techupdates/`.

| Claim | Code |
|---|---|
| Followed from the start: Hacker News and the two blogs; the six starters are suggested. An existing install gets the blogs once, on | `domain/StarterSources.kt`, `domain/Source.kt`, `data/RoomSourceSettings.kt` |
| Each device asks each followed site directly, https only; no backend | `data/remote/FeedApi.kt` |
| Feed request: address, `User-Agent: Code7TechUpdates/<version> (+https://agent7jacob.com/support/)`, `Accept`, the site's own `ETag` / `Last-Modified` handed back; no cookies (Android: OkHttp without a cookie jar; iOS: read in Ktor's source in the earlier draft, not observed) | `FeedApi.kt`, `FeedUrls.kt`, `HttpEngine.*.kt` |
| Only followed sites that are on are fetched: News load, refresh or retry (each at most every 30 minutes unless forced), after adding, background job | `data/FeedStoryRepository.kt`, `ui/feed/FeedViewModel.kt` |
| One rule for "opens in the reader": not The Verge, not a source whose check refused | `domain/Source.kt` (`opensInReader`) |
| Reader service gets the article address on open (cache first) | `ui/reader/ReaderViewModel.kt`, `data/ArticleRepository.kt` |
| Background: the top 30 of Top, one per source in turn; only stories that open in the reader; hidden sites and read stories skipped | `data/ArticlePrefetcher.kt` |
| Check while adding: the two newest article addresses, sent as soon as the preview shows; nothing stored unless added. "Check again": two newest stored | `ui/sources/AddSourceViewModel.kt` (`startCheck`), `data/ReaderSiteCheck.kt` |
| Adding asks the site for the address, then up to 5 feeds the page names and 7 usual feed addresses | `data/SourceDiscoveryService.kt`, `data/FeedDiscoveryRules.kt` |
| Preview pictures: asked from the article's page for rows and the reader, never for a story that opens on its site, and only while pictures are allowed | `ui/components/StoryRow.kt`, `ui/reader/ReaderComponents.kt`, `data/HeroImages.kt` |
| Icons: DuckDuckGo gets the domain for rows (a site story: the site's domain), the reader, the Sites filter, every row of Sources and the "Add a website" preview | `ui/feed/FeedUiState.kt`, `ui/sources/SourceRow.kt`, `AddSourceAnswers.kt` |
| Hacker News off: no list, search or background request; a saved story's discussion still loads | `data/StoryRepository.kt` |
| The blogs' feeds carry author ("Jacob Benny John", "Agent 7") and dates (newest 2026-12-23 and 2026-12-25 when read) | the live feeds |

## 1. Privacy policy (one text for both stores)

Live file: `docs/play/privacy-policy.md`, published at https://agent7jacob.com/privacy/techupdates.

#### Header date

Current:

```text
Effective date: 2026-12-22
```

Proposed:

```text
Effective date: <date the update is released>
```

Why: New data flows. In the last sentence of the same paragraph use: "Last updated <date>: sites you follow (their feeds and articles), and our two blogs, which the app follows from the start."

#### Short version

Current:

```text
There are no accounts, no ads and no analytics or crash-reporting in the app. We run no server and receive no data from the app. To show you stories and articles the app talks directly to a few third-party services, listed below, and those services can see your IP address and the request.
```

Proposed:

```text
There are no accounts, no ads and no analytics or crash-reporting in the app. The app has no server of its own behind it. To show you stories and articles it talks directly to a few third-party services and to the sites you follow. Each of them can see your IP address and the request.

Two sites followed from the first start are our own: jacobbennyjohn.com and agent7jacob.com. So from the first time you open the app, requests from your phone reach our websites too. You can switch either off or remove it.
```

Why: "We receive no data from the app" is no longer true: the app asks our own two websites for their feeds on a fresh install.

#### Table "What the app sends, and to whom" (replaces the whole table)

Current: the table in the live file (six rows).

Proposed:

```text
| Who | What it receives | When and why |
|---|---|---|
| Algolia Hacker News Search API (hn.algolia.com) | The words you type in search, plus the words of the topic you select, the ids of stories whose discussion you open, page and filter parameters; your IP address | To list Hacker News stories and load discussions. If you switch Hacker News off or remove it, the app no longer asks for lists or searches; opening a Hacker News story you saved or read still loads its discussion |
| Jina Reader (r.jina.ai), the "reader service" | The web address of an article; your IP address | To get a readable text copy: when you open a story in the app (from Hacker News or from a site you follow), and in the background for the top 30 stories of your Top list. When you add a website, up to two addresses of its newest articles, to check whether they can be shown, **also if you then do not add it**. The same when you choose "Check again" for a site. Not used for stories from The Verge's or The Conversation's feeds or for a site marked "Opens on its own site" |
| The sites you follow or add (the two blogs above, The Verge, Lobsters, LWN, EFF, The Conversation, NASA, or any other) | A request for the site's public feed (RSS or Atom); your IP address; the app's name and version with a link to our support page (User-Agent); and the version markers the site sent last time, so an unchanged feed is not downloaded again. No cookies are kept. A site may pass the request on to another address, such as a feed hosting service | To list that site's headlines: when News is opened or refreshed, after you add a site, and in the background if "Download articles in the background" is on. A site that is switched off or removed is not asked |
| A website you are adding | The address you type, and requests for its page and likely feed addresses, with the same details, before you confirm | To find its feed |
| Our websites, jacobbennyjohn.com and agent7jacob.com | As for any site you follow: the feed requests, and for their stories the preview picture and image requests below. They are served through Cloudflare, which sees these requests as any web host does | Followed from the first start |
| DuckDuckGo icon service (icons.duckduckgo.com) | The domain name of each story or site shown; your IP address. This includes our two blogs from the first start, every site on the Sources screen (**also suggested, switched-off and hidden ones**), and a site found while you add it, before you confirm | To show a small site icon |
| Websites that host images inside articles | A normal image request; your IP address | To show images that are part of an article reader copy |
| The websites of the stories you see (and the image hosts they use) | A request for the start of the article page, to find its preview image, and a request for that image; your IP address. This can happen for stories in your lists that you have not opened. Not for stories that open on their own site | To show a small image in the story list and a large one on the article page |
| Your web browser (on iPhone and iPad, the in-app Safari view) | A web address, when you tap a story that opens on its own site, Open original, Continue on, Discuss on Hacker News or a link in Settings | To open the page. The site sees an ordinary browser visit, including any cookies your browser holds for it |
```

Why: Followed sites now use the reader service, pictures and offline copies like Hacker News; the check while adding and our own sites are new recipients.

#### Policies of the services (new list item)

Current:

_Nothing: new text._

Proposed:

```text
- The sites you follow or add, including our two blogs: a site's own privacy policy applies to requests it receives. We do not choose or control the sites you add.
```

Why: They are not a fixed list.

#### What stays on your device

Current:

```text
The app stores the following only in its private storage on your phone: your Read later list and reading history (story titles, links and basic details), what the "For you" feature has learned from what you open, read and save, saved copies of the latest feeds, downloaded article text (kept up to 7 days), the web addresses of story images (kept up to 7 days), a cache of images already shown, and your settings (theme, density, feed and topic, image and background-download switches). The "For you" model runs on the device and is not sent anywhere. We cannot see any of this.
```

Proposed:

```text
The app stores the following only in its private storage on your phone: your Read later list and reading history (story titles, links and basic details), what the "For you" feature has learned from what you open, read and save, saved copies of the latest lists, the sites you follow or added (name, address, on or off, removed, and whether their stories open in the app), up to 50 recent headlines from each (title, link, author, time), the sites you hid, downloaded article text (kept up to 7 days), the web addresses of story images (kept up to 7 days), a cache of images already shown, and your settings (theme, density, feed and topic, image and background-download switches). The "For you" model runs on the device and is not sent anywhere. We cannot see any of this.
```

Why: New database tables. The next paragraph (Android Auto Backup) already covers them.

#### Choices: new list item

Current:

_Nothing: new text._

Proposed:

```text
- In Settings > Sources you can switch off or remove any site, also Hacker News and our two blogs. The app then stops asking it for stories; removing also deletes its stored headlines. Icons on the Sources screen are still asked from DuckDuckGo for suggested and switched-off sites. Stories you saved to Read later or have read stay in your Library; opening one can still use the reader service.
```

Why: New controls, and what they do not stop.

#### Choices: third parties

Current:

```text
- Because we hold no data about you, there is nothing for us to delete on our side. Requests to the third parties above go to them.
```

Proposed:

```text
- We have no account or profile about you, so there is nothing of yours for us to look up or delete. The services and sites above, including the web host of our two blogs, keep their own request logs under their own policies.
```

Why: "We hold no data about you" cannot be said flatly once our own sites receive requests.

#### iPhone and iPad: links

Current:

```text
- Links. Open original, Discuss on Hacker News and Settings links open in an in-app Safari view provided by Apple. The page you open there is governed by that site's privacy policy.
```

Proposed:

```text
- Links. Stories that open on their own site, Open original, Continue on, Discuss on Hacker News and Settings links open in an in-app Safari view provided by Apple. The page you open there is governed by that site's privacy policy.
```

Why: Same Safari view.

#### iPhone and iPad: background

Current:

```text
- Background downloads. When "Download articles in the background" is on, iOS decides when the app may refresh in the background. The app skips the download in Low Power Mode and on mobile data unless you allowed mobile data. You can also turn off Background App Refresh for the app in iOS Settings.
```

Proposed:

```text
- Background downloads. When "Download articles in the background" is on, iOS decides when the app may refresh in the background. The same refresh fetches the feeds of the sites you follow. The app skips both in Low Power Mode and on mobile data unless you allowed mobile data. You can also turn off Background App Refresh for the app in iOS Settings.
```

Why: The feed refresh runs in the same task.

Also in "iPhone and iPad", "Same services ... and sends nothing to us": change to "and, apart from requests to our two blogs, sends nothing to us."

#### Children

Current:

```text
The app is not directed at children under 13, and it displays unmoderated public comments and web articles. Do not use it if you are under 13.
```

Proposed:

```text
The app is not directed at children under 13, and it displays unmoderated public comments, web articles and stories from sites you choose. Do not use it if you are under 13.
```

Why: More open content.

#### Third-party content

Current:

```text
Stories and comments come from Hacker News (not affiliated with or endorsed by Y Combinator). Article text belongs to the publishers of each page. The app is open source under the MIT licence: https://github.com/agent7jacob-7177/tech-updates-android.
```

Proposed:

```text
Hacker News stories and comments come from Hacker News (not affiliated with or endorsed by Y Combinator). Stories from other sites come from their public feeds and are shown with the site's name; where the site allows it, their article text is shown as a reader copy, otherwise the story opens on the site. Jacob Benny John (jacobbennyjohn.com) and Agent 7 (agent7jacob.com) are our own blogs. Other headlines and article text belong to their publishers, and no other site endorses the app. The app is open source under the MIT licence: https://github.com/agent7jacob-7177/tech-updates-android.
```

Why: Attribution, and whose the two blogs are.

## 2. Data safety (Play) and App Privacy (Apple)

**Proposed: no answer changes in either console, and no change to `PrivacyInfo.xcprivacy`. This now depends on decision 1 above.** Search history and web browsing history are already declared as collected, not shared (Apple: not linked, not used for tracking).

- Google: "'Collect' means transmitting data from your app off a user's device" ([Data safety help](https://support.google.com/googleplay/android-developer/answer/10787469)). Requests to our two blogs are that, and the data type (web browsing history) is already declared. The same page says approximate location inferred from IP addresses must be disclosed: the answer changes if anyone uses the web host's logs or statistics to work out where users are.
- Apple: "collect" means off the device in a way the developer or partners can access for longer than needed to answer the request ([App privacy details](https://developer.apple.com/app-store/app-privacy-details/)). Server logs of our sites can be that. Browsing History is declared; "not linked" holds only while IP addresses are not tied to a person.
- Third-party sites: the requests are made to do what the user asked (follow, open, add a site), which we treat as not "sharing". For the two default blogs no sharing arises, as they are ours. Treating the background refresh and the check of a site not yet added as expected by the user is our judgement.

#### data-safety.md section 0, item 1

Current:

```text
1. **The app is not a self-contained app: it contacts three fixed third-party hosts and, for article images, arbitrary hosts.** Search text, article URLs and site domains leave the device (section 1). The developer runs no server and receives nothing, but the third parties do see the requests and the user's IP address.
```

Proposed:

```text
1. **The app is not a self-contained app: it contacts three fixed third-party hosts, the sites the user follows or adds (by default two sites of the developer's own), and, for article, preview and inline images, arbitrary hosts.** Search text, article URLs and site domains leave the device (section 1). The app has no backend; the developer's two websites receive feed and page requests like any followed site, and the third parties and sites see the requests and the user's IP address.
```

Why: Internal audit note; "the developer receives nothing" no longer holds.

#### data-safety.md section 1: host rows

Current: the rows for `r.jina.ai` and `icons.duckduckgo.com`; no row for feeds.

Proposed:

```text
| `r.jina.ai` (HTTPS) | `S/data/remote/ReaderApi.kt`, `S/data/ArticlePrefetcher.kt`, `S/data/ReaderSiteCheck.kt` | Article URL | Opening a story that opens in the reader; background top 30 (Hacker News and followed sites in turn); adding a website (up to 2 newest article URLs, also if not added); "Check again" |
| `icons.duckduckgo.com` (HTTPS) | `S/ui/feed/FeedUiState.kt`, `S/ui/feed/SiteFilter.kt`, `S/ui/reader/ReaderUiState.kt`, `S/ui/sources/SourceRow.kt` | Domain of each displayed story or site, also of sites that are off | Story rows, headers, the Sites filter, the Sources screen, "Add a website" results |
| Followed or added sites (HTTPS only), by default jacobbennyjohn.com and agent7jacob.com (the developer's own) | `S/data/remote/FeedApi.kt`, `S/data/SourceDiscoveryService.kt`, `S/domain/StarterSources.kt` | Feed or page GET: IP, `Code7TechUpdates/<version> (+support page)`, `If-None-Match` / `If-Modified-Since`. No cookies | News opened or refreshed, after adding, background job; "Add a website" |
```

Why: New host class, new uses of the reader service.

#### section 1: URL sentence

Current:

```text
No other URLs exist in non-test code (`grep -rE "https?://"` over `app/src/main` and `shared/src/{commonMain,androidMain}`: only HN/Algolia, Jina, DuckDuckGo, the repo/privacy links, `anthropic.com`/`rust-lang.org`/`example.com` inside preview-only sample data). No WebView (grep). No device identifiers (no ANDROID_ID, advertising ID, IMEI) are read or sent: none appear in the source. No location, contacts, camera, microphone, storage access.
```

Proposed:

```text
No other URLs exist in non-test code (`grep -rE "https?://"` over `app/src/main` and `shared/src/{commonMain,androidMain}`: only HN/Algolia, Jina, DuckDuckGo, the eight bundled sites and their feeds (`domain/StarterSources.kt`), the repo/privacy/support links, `anthropic.com`/`rust-lang.org`/`example.com` inside preview-only sample data). No WebView (grep). No device identifiers (no ANDROID_ID, advertising ID, IMEI) are read or sent: none appear in the source. No location, contacts, camera, microphone, storage access.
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
| Sources (name, addresses, on or off, removed, readable in app), up to 50 headlines per site, hidden sites | tables `sources`, `feed_items`, `hidden_sites` | `S/data/RoomSourceSettings.kt`, `S/data/FeedStoryRepository.kt` |
```

Why: Database 4 to 6. The article cache and preview-picture rows now also hold followed sites' stories.

Also in `data-safety.md` section 4, "The developer receives nothing (no server of its own)": replace with "The app has no backend. The developer's two blogs receive feed and page requests (web host logs); covered by Web browsing history." Section 6, deletion question: keep **No**; replace "no server" in the reason with "no accounts and no profile; web host logs are not tied to a user".

#### section 5: new row

Current:

_Nothing: new text._

Proposed:

```text
| Headlines and full article text of followed sites | Their RSS / Atom feeds; article text through Jina Reader | Developer's own blogs: own content. Starter set: feed terms read 2026-12-25 (`docs/SOURCES_PLAN.md`), **not** re-read for full article display. User-added sites: not checked | Site name on each story and in the reader; "Continue on <site>". The Verge, The Conversation and refusing sites open on the site |
```

Why: New third-party content.

#### store/ios/LISTING.md, App Privacy paragraph

Current:

_Nothing: new text._

Proposed:

```text
Apple's definition: data is "collected" when it is sent off the device in a way that lets the developer or
its third-party partners access it longer than needed to answer the request in real time. The app has no backend. Algolia, Jina Reader and DuckDuckGo receive search words, article URLs and site domains, and their
retention is unknown. The app follows two websites of the developer's own by default, whose web host sees those requests; followed and added sites receive their own requests and are not our partners. So the conservative answer (matching Play) is:
```

Why: "The developer runs no server and receives nothing" (the paragraph under "## App Privacy") is no longer true. The table below it does not change, except "(article URLs sent to Jina Reader, including the background prefetch and the check while adding a site)".

## 3. Store listings

The only sites named are our own two blogs, which the task asks for; no third-party publisher is named (no implied endorsement, Apple 2.3.7). The store screenshots predate Sources; check before release that they still match the app (the Sites filter is new).

### 3a. Google Play (`docs/play/listing.md`)

App name and category: no change.

#### Short description (70 of 80)

Current:

```text
Hacker News reader with topics, search, Read later and offline articles.
```

Proposed:

```text
Tech news from Hacker News and sites you choose, with offline reading.
```

Why: It is no longer only a Hacker News reader, and followed sites also read offline.

#### Full description (paste-ready) (3793 of 4000)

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
Code7 Tech Updates is an Android tech news reader for Hacker News and the sites you follow, with clean reader copies of articles and the Hacker News discussions.

From the start it follows Hacker News and two blogs by the maker of this app, jacobbennyjohn.com and agent7jacob.com, so your device contacts them when you first open it. Every source can be switched off or removed.

What you can do

- Follow more sites: add suggested tech, science and open-source sites, or any website that publishes a feed (RSS or Atom). Their stories are mixed into Top, Latest and This week.
- Adding a website tells you whether its stories open in the app. Some open on their site instead.
- Press and hold a Hacker News story to hide its site.
- Browse Top, Latest and This week, filter by site or by topic (AI, Machine Learning, Security, Programming, Hardware, Space, Startups) and search.
- Read a reader copy of the linked article with a reading-progress bar, or open the original page in your browser.
- See each story's picture in the list and at the top of the article. You can turn pictures off, and by default they load on Wi-Fi only.
- Read the Hacker News discussion with foldable replies.
- On a tablet, the discussion opens next to the story list.
- Swipe a story right to save it for later, left to mark it as read. Both can be undone. Library keeps your Read later and Read lists on your device.
- For you: a small model that runs on your device learns from the stories you open, read or save and ranks new stories, including those from your sites. It stays on your device and can be reset.
- Choose a light, dark or system theme, Material You dynamic colour (Android 12 and later), and Comfortable or Compact density.

Offline behaviour

The app keeps a saved copy of each list, so it opens with your last stories when you have no connection. If you leave background downloads on (the default), it fetches the article text of the top 30 stories, shared between Hacker News and your sites, every few hours, on Wi-Fi unless you also allow mobile data, and never when the battery is low, so they open without a network. Downloaded articles are kept for up to 7 days. You can turn this off in Settings. Stories that open on their own site, articles you have not downloaded, the discussion and search need a connection.

No account, no ads, no analytics

There is no sign-in. The app has no ads and no analytics or crash-reporting SDKs. Your Read later list, reading history and learned preferences are stored only on your device. To get stories and articles the app does contact a few services, which receive your IP address and the request they are asked to answer: your search words go to Algolia, the address of an article goes to Jina Reader to get its text (also two articles of a website you are adding, even if you do not add it), and site domains, including those of suggested sites you do not follow, go to DuckDuckGo to fetch small site icons. Followed sites are asked for their feeds directly. Images that an article itself contains are loaded from the sites that host them. With pictures on, the app also asks the websites of the stories in your list for their preview picture. See the privacy policy.

Data sources and credits

- Stories and comments: Hacker News (news.ycombinator.com), via the public Algolia Hacker News Search API.
- Other sites: their public feeds. Their content belongs to its publishers.
- Article text: Jina Reader (r.jina.ai). Article content belongs to its original publishers.
- Site icons: DuckDuckGo.
- Fonts: Inter and JetBrains Mono, under the SIL Open Font License.

Code7 Tech Updates is not affiliated with or endorsed by Y Combinator or Hacker News. The source code is open on GitHub (MIT licence).

Questions or feedback: support@agent7jacob.com
```

Why: Sites in the three lists, reader and offline for them, the check, Hacker News removable, the two default blogs.

#### Tags note

Current:

```text
Play lets you pick up to 5 tags that vary by category; suggest, if offered: News reader, Technology news, RSS/Feed reader (only if offered; it is not RSS), Read later, Offline reading. UNVERIFIED: the Console tag list is category-specific, choose the closest available.
```

Proposed:

```text
Play lets you pick up to 5 tags that vary by category; suggest, if offered: News reader, Technology news, RSS/Feed reader, Read later, Offline reading.
```

Why: The app reads RSS and Atom.

#### Category reasoning

Current:

```text
**News & Magazines** (Play category `NEWS_AND_MAGAZINES`). The app is a reader for a news aggregator (Hacker News): feeds of current stories, article reader, discussion threads. "Books & Reference" and "Productivity" fit worse.
```

Proposed:

```text
**News & Magazines** (Play category `NEWS_AND_MAGAZINES`). The app is mainly a news aggregator (Hacker News and the feeds of sites the user follows); it also carries the maker's two blogs.
```

Why: The app now aggregates by itself and has some own content.

#### Claims audit: new row

Current:

_Nothing: new text._

Proposed:

```text
| Sites in Top, Latest and This week; Sites filter; add a website and its check; reader for sites; default blogs | `domain/FeedMix.kt`, `ui/feed/SiteFilter.kt`, `ui/sources/*`, `data/ReaderSiteCheck.kt`, `domain/Source.kt`, `domain/StarterSources.kt` |
```

Why: Keeps the audit complete.

#### What's new (release notes) (340 of 500)

Current:

_Nothing: new text._

Proposed:

```text
New: follow the sites you like. Their stories join Top, Latest and This week and open in the app where the site allows it. Add your own if it has an RSS or Atom feed. Every source can be removed, also Hacker News. The app now also follows our two blogs, jacobbennyjohn.com and agent7jacob.com, which you can switch off in Settings, Sources.
```

Why: Existing installs get the two blogs switched on, so the notes say it.

### 3b. App Store (`store/ios/LISTING.md`)

Name, category, URLs, copyright: no change.

#### Subtitle (26 of 30)

Current:

```text
Hacker News reader, offline
```

Proposed:

```text
Hacker News and your sites
```

Why: Unchanged from the approved draft.

#### Promotional text (121 of 170)

Current:

```text
Top, Latest and This week stories from Hacker News, filtered by topic, with clean offline reader copies and the discussion alongside. No account, no ads.
```

Proposed:

```text
Hacker News and the sites you choose in one set of lists, with clean reader copies that work offline. No account, no ads.
```

Why: Says both parts, and that sites are read the same way.

#### Keywords (92 of 100)

Current:

```text
tech news,read later,startup,programming,ai,security,developer,technology,articles,coding,comments
```

Proposed:

```text
tech news,rss,feeds,read later,startup,programming,ai,security,developer,technology,comments
```

Why: Unchanged from the approved draft.

#### Description (paste-ready) (3521 of 4000)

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
Code7 Tech Updates is a tech news reader for Hacker News and the sites you follow, with clean reader copies of articles and the Hacker News discussions.

From the start it follows Hacker News and two blogs by the maker of this app, jacobbennyjohn.com and agent7jacob.com, so your device contacts them when you first open it. Every source can be switched off or removed.

WHAT YOU CAN DO
- Follow more sites: add suggested tech, science and open-source sites, or any website that publishes a feed (RSS or Atom). Their stories are mixed into Top, Latest and This week.
- Adding a website tells you whether its stories open in the app. Some open on their site instead.
- Press and hold a Hacker News story to hide its site.
- Browse Top, Latest and This week, filter by site or by topic (AI, Machine Learning, Security, Programming, Hardware, Space, Startups) and search.
- Read a reader copy of the linked article with a reading-progress bar, or open the original page.
- See each story's picture in the list and at the top of the article. You can turn pictures off, and by default they load on Wi-Fi only.
- Read the Hacker News discussion with foldable replies.
- Swipe a story to save it for later or mark it as read. Both can be undone. Library keeps your Read later and Read lists on your iPhone or iPad.
- For you: a small model that runs on your device learns from the stories you open, read or save and ranks new stories, including those from your sites. It stays on your device and can be reset.
- Light, dark or system theme, and Comfortable or Compact density.
- On iPad, the discussion opens next to the story list.

OFFLINE
The app keeps a saved copy of each list, so it opens with your last stories when you have no connection. With background downloads on, iOS lets the app fetch the article text of the top 30 stories, shared between Hacker News and your sites, from time to time, so they open without a network. Downloaded articles are kept for up to 7 days. You can turn this off in Settings. Stories that open on their own site, articles you have not downloaded, the discussion and search need a connection.

NO ACCOUNT, NO ADS, NO ANALYTICS
There is no sign-in. The app has no ads and no analytics or crash-reporting SDKs. Your Read later list, reading history and learned preferences are stored only on your device. To get stories and articles the app contacts a few services, which receive your IP address and the request they answer: your search words go to Algolia, the address of an article goes to Jina Reader to get its text (also two articles of a website you are adding, even if you do not add it), and site domains, including those of suggested sites you do not follow, go to DuckDuckGo for small site icons. Followed sites are asked for their feeds directly. Images inside an article load from the sites that host them. With pictures on, the app also asks the websites of the stories in your list for their preview picture. See the privacy policy.

DATA SOURCES AND CREDITS
- Stories and comments: Hacker News, via the public Algolia Hacker News Search API.
- Other sites: their public feeds. Their content belongs to its publishers.
- Article text: Jina Reader. Article content belongs to its original publishers.
- Site icons: DuckDuckGo.
- Fonts: Inter and JetBrains Mono, under the SIL Open Font License.

Code7 Tech Updates is not affiliated with or endorsed by Y Combinator or Hacker News. The source code is open on GitHub (MIT licence).

Questions or feedback: support@agent7jacob.com
```

Why: Same changes as Play.

#### What's New in This Version (340 of 4000)

Current:

_Nothing: new text._

Proposed:

```text
New: follow the sites you like. Their stories join Top, Latest and This week and open in the app where the site allows it. Add your own if it has an RSS or Atom feed. Every source can be removed, also Hacker News. The app now also follows our two blogs, jacobbennyjohn.com and agent7jacob.com, which you can switch off in Settings, Sources.
```

Why: As for Play.

#### App Review notes, draft block (1672 of 4000)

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
Code7 Tech Updates is a native tech news reader built with Kotlin Multiplatform and Compose. It is more than
a wrapper around a website: it keeps offline reader copies of articles (background download of the top stories),
a Read later and Read library on the device, and an on-device "For you" ranking that learns from what the user
opens and saves. No account is needed; there are no ads, purchases or analytics. Comments are shown read-only from
Hacker News, a moderated public site; the app has no posting. Links open in Safari View Controller.
NEW IN THIS VERSION: Sources (Settings > Sources). Top, Latest and This week now show stories from Hacker News and from
the sites the user follows, through their RSS or Atom feeds; the app never scrapes pages for headlines. Followed from
the first start: Hacker News and two blogs of ours, jacobbennyjohn.com and agent7jacob.com. Every source can be
switched off or removed. A site's article opens as a reader copy (text from the Jina Reader service), with the site's
name and a "Continue on" button to the publisher. The Verge, The Conversation, and sites that refuse the reader,
open on the publisher's page in Safari View Controller. No point, comment or discussion is shown for these stories.
User-generated content controls (guideline 1.2): every comment has a "..." button (or long-press) in the
discussion screen with "Report comment", "Hide comment" and "Block <user>". Reports go to support@agent7jacob.com
(pre-filled email) and the comment can also be flagged on Hacker News; reporting hides the comment on the device.
Blocked users are managed in Settings > Comments > Blocked users, where each can be unblocked.
```

Why: Guideline 2.3.1(a): new features described specifically, including full articles of followed sites and our own content.

#### Answers for App Review (3267 of 4000)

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
Attached: recorded on a physical iPad with build <version (build)>. <What it shows.>
There is no account registration, login or paid content.

2. PURPOSE AND AUDIENCE
Code7 Tech Updates is a free tech news reader for people who follow technology news. It lists Top, Latest and This week stories from Hacker News and followed sites, opens a clean reader copy of each article that also works offline, keeps Read later and Read lists on the device, and ranks a For you list with a small model that runs only on the device. No ads, purchases or analytics.

3. SETUP AND MAIN FEATURES
No login, setup or sample data is needed.
- News: Top, Latest and This week; filter by site or topic, or search.
- Settings > Sources: add suggested sites or a website with an RSS or Atom feed; switch off or remove any source.
- Tap a story: reader copy of the article with a progress bar, or open the original page (Safari View Controller).
- Discussion: the Hacker News comments, read-only, with foldable replies. Each comment's menu offers Report comment (an email to support@agent7jacob.com, or "Flag on Hacker News"), Hide comment and Block the author; blocked users are managed in Settings.
- Swipe a story to save it for later or mark it read; Library shows both lists.
- For you: on-device ranking that learns from what is opened, read or saved; reset in Settings.
- iPad: a sidebar and the discussion beside the list; upright, the discussion opens in a sheet.
- Settings: theme, density, pictures, background downloads, blocked users, contact us, privacy policy, credits.

4. EXTERNAL SERVICES
- Algolia Hacker News Search API (public): stories, comments and search.
- Jina Reader (r.jina.ai): reader text of an article; also two articles of a website being added, to check it.
- Feeds of the followed sites, fetched by the device; by default our jacobbennyjohn.com and agent7jacob.com.
- DuckDuckGo icon service: small site icons.
- The linked websites themselves: the preview picture (og:image) that each page names for sharing; can be switched off in Settings.
Images inside an article load from the sites that host them. There is no server behind the app. Our two blogs receive the same requests as any followed site; we do not use them to identify or track anyone.

5. REGIONS
The app works the same in every country or region; nothing is region-specific.

6. CONTENT AND RIGHTS
Hacker News stories and comments are public, shown with their author and a link to the discussion. Stories of followed sites come from their public feeds, with the site's name. Article text is fetched from the publisher's page for reading only, belongs to the publisher and links back to it. Feed stories of The Verge and The Conversation and sites that refuse the reader open on the site. The two default blogs are our own. Other sites are suggested or added by the user. The app is not affiliated with Y Combinator or Hacker News.

7. USER-GENERATED CONTENT (GUIDELINE 1.2)
User-generated content is Hacker News comments, shown read-only, and user-submitted links (Hacker News, Lobsters); the app has no posting. Users can report a comment (email or Hacker News flag), hide it, and block its author, and hide a site from Hacker News lists; Hacker News itself is moderated.
```

Why: Rights, services and user content change. The old recording shows build 1.0.0 (14): record again, with Sources and a site's story, and fill the placeholder.

## 4. Google Play news declaration

Sources read 2026-12-25:
[News and Magazines policy](https://support.google.com/googleplay/android-developer/answer/9935326),
[requirements](https://support.google.com/googleplay/android-developer/answer/10523915),
[how to declare](https://support.google.com/googleplay/android-developer/answer/16189314).

**Already declared** (task 253, 2026-12-23): name "Agent 7", type Commercial/private, aggregator **Yes**, contact page https://agent7jacob.com/support/. Google approved closed test 0.1.4 with it on 2026-12-25.

**Proposed: keep every answer.** Google says to declare an aggregator "only if all or the majority of in-app content is from third party sources". That stays true: two blogs beside Hacker News and followed sites. If the form asks for publishing sources or ownership, use the statement below.

#### Sources statement

Current:

_Nothing: new text._

Proposed:

```text
Code7 Tech Updates is mainly an aggregator, and also carries some content of its publisher. Own content: the blogs "Jacob Benny John" (https://jacobbennyjohn.com) by Jacob Benny John and "Agent 7" (https://agent7jacob.com) by Agent 7, which the app follows from the first start and labels as coming from the maker of the app; the user can switch them off or remove them. Third-party content: stories from Hacker News, and articles from the public RSS or Atom feeds of sites that the user adds. Suggested sites: The Verge, Lobsters, LWN, EFF, The Conversation (technology) and NASA. Every story shows its source (site name or domain) and its age, and its author where the feed or Hacker News gives one. Each article links to the publisher's page.
```

Why: The approved statement said the app has no content of its own.

Note: the "from the maker of this app" line is shown on the blogs' rows in Sources (`ui/sources/SourceRow.kt`), not on every story; stories show the blog's name.

Requirements to check on a device before declaring:

- Source on every article: yes. Author or publisher: the blogs' feeds name both.
- Clear date: yes, except undated feed entries (see the gaps).
- Freshness: current-news content no more than 30 days old. Hacker News meets it; a quiet site (our blogs included) may show older posts.
- Contact link in the app: exists.

## 5. Age rating answers

### 5a. Google Play (IARC, `docs/play/content-rating.md`)

**Proposed: no answer changes.** User-generated content and unrestricted web content are already Yes. Google requires a new questionnaire when an update changes content "that would affect the responses" ([content ratings help](https://support.google.com/googleplay/android-developer/answer/9859655)); as drafted it does not. Read the live questions before release, in particular any about news. Target audience stays 13+. Only the written reasons change:

#### Intro

Current:

```text
Answers are based on what the app actually shows: a Hacker News reader (story titles, links, points, comment threads written by HN users) and reader copies of arbitrary third-party web articles fetched through Jina Reader (`shared/src/commonMain/kotlin/com/code7/techupdates/data/remote/ReaderApi.kt:130`). The developer curates none of this content. Questionnaire wording changes; match each answer to the nearest current question in Console > App content > Content rating.
```

Proposed:

```text
Answers are based on what the app actually shows: Hacker News story titles, links, points and comment threads written by HN users; articles from the feeds of the sites the user follows (by default also the developer's two blogs); and reader copies of third-party web pages fetched through Jina Reader. Apart from the two blogs, the developer curates none of this content. Questionnaire wording changes; match each answer to the nearest current question in Console > App content > Content rating.
```

Why: More open content, and some own content.

#### Unrestricted internet access

Current:

```text
| Unrestricted internet access / web browsing | **Partially / Yes for content, No for browser** | There is no WebView or in-app browser (grep: none). Reader copies show text and images from arbitrary websites, and "Open original" / "Discuss on HN" hand a URL to the user's browser (Custom Tab, `shared/src/androidMain/kotlin/com/code7/techupdates/ui/common/PlatformActions.android.kt:27-34`). The app is not itself a browser. If the questionnaire asks "does the app provide unrestricted access to the internet / web content", answer Yes, because linked pages are arbitrary. |
```

Proposed:

```text
| Unrestricted internet access / web browsing | **Yes** | The user can add any website with a feed; its articles show in the reader, and "Continue on", "Open original" and stories that open on their site use an in-app browser (Custom Tab, `PlatformActions.android.kt`). The app has no address bar. |
```

Why: The old row says there is no in-app browser, but a Custom Tab is one for this purpose.

### 5b. App Store (`store/ios/LISTING.md`)

**Proposed: no existing answer changes.** Apple's [age rating definitions](https://developer.apple.com/help/app-store-connect/reference/app-information/age-ratings-values-and-definitions/): unrestricted web access already **Yes**; user-generated content already **Yes**; social media **No** (no likes, comments or sharing inside the app; add the row); parental controls and age assurance **No**.

#### Capabilities: unrestricted web access

Current:

```text
| Capabilities: **unrestricted web access** | **Yes** | Article links (any site) open in Safari View Controller inside the app (`shared/src/iosMain/kotlin/com/code7/techupdates/ui/common/PlatformActions.ios.kt:29`), and reader copies show arbitrary third-party text and images |
```

Proposed:

```text
| Capabilities: **unrestricted web access** | **Yes** | Links and stories (from any site the user adds) open in Safari View Controller inside the app, and reader copies show arbitrary third-party text and images |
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

Why: Apple's current page lists it under 16+. Independent of Sources.

## Pages relied on

- Apple [App Review Guidelines](https://developer.apple.com/app-store/review/guidelines/): 1.2, 2.3.1, 2.3.6, 2.3.7, 4.2.2, 5.1.1, 5.2.2 (as read for the approved draft, not re-read).
- Apple [age rating definitions](https://developer.apple.com/help/app-store-connect/reference/app-information/age-ratings-values-and-definitions/) (not re-read) and [App privacy details](https://developer.apple.com/app-store/app-privacy-details/) (re-read).
- Google pages linked in sections 2 and 4 (re-read) and 5 (not re-read).
