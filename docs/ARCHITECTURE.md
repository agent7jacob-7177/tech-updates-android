# Architecture & conventions

Native Kotlin/Compose port of the Code7 Tech Updates web app. The web app is
the behavioural spec: `docs/reference/web-index.html` (single file, JS at the
bottom). When in doubt, match what it does.

## Stack
- Kotlin, Jetpack Compose + Material 3, Navigation Compose
- Coroutines + Flow; ViewModels expose `StateFlow<UiState>`
- Networking: Ktor client (OkHttp engine) + kotlinx-serialization (`ignoreUnknownKeys = true`)
- Persistence: Room (KSP) for library/learner data, DataStore (preferences) for settings
- Images: Coil 3
- Background work: WorkManager (one periodic job, see "Background fetch")
- DI: **manual** — `AppContainer` created in `TechUpdatesApp : Application`; no Hilt/Koin
- Tests: JUnit4, kotlinx-coroutines-test, Turbine, Ktor `MockEngine`, Room in-memory DB via Robolectric,
  WorkManager's `work-testing`

## Packages (`com.code7.techupdates`)
```
data/remote/     HnApi (Algolia), ReaderApi (Jina), PageImageApi (article page head), DTOs
data/local/      Room DB, entities, DAOs (incl. the article cache); DataStore settings
data/            repositories (StoryRepository + PageSnapshots, LibraryRepository, ArticleRepository +
                 ArticleCache), HeroImageRepository + HeroImageParser (preview pictures),
                 ArticlePrefetcher (one background prefetch run)
work/            WorkManager glue: PrefetchWorker + factory, scheduling (BackgroundFetch)
domain/          (:shared commonMain) pure Kotlin models + logic (Story, Comment, Topic, FeedQuery, timeAgo, domainOf)
recommender/     (:shared commonMain) "For you" model — pure Kotlin, no Android deps (port of the JS Learner)
ui/theme/        colours, type, extra colour tokens, density mode (see DESIGN_SYSTEM.md)
ui/components/   shared building blocks: StoryRow, SwipeActions, SegmentedControl, TopicChips, TopicTag,
                 Favicon, HeatBar, CountLine, AppBottomBar, Motion (riseIn, reduce-motion), HeroImage (LocalHeroImages,
                 rememberHeroImage: the preview picture of an article, provided once by `App` from the container;
                 `HeroImages` also remembers its answers per URL so a row scrolled back into view starts from them;
                 StoryRowPicture: the list thumbnail of task 2109)
ui/feed/  ui/foryou/  ui/library/  ui/settings/   the four tabs
ui/reader/  ui/comments/                            full-screen, opened from a story (the reader's top picture:
                 ReaderHero.kt; `domain/HeroImageDedupe.kt` drops the article's own copy of it; swiping between
                 articles: ReadingOrder.kt, ReaderPager.kt, LoadAhead.kt, see "Swiping between articles")
ui/common/       message states, browser helper
ui/AppRoot.kt, ui/Routes.kt                         navigation
```

## Data layer
- Repositories in `data/` wrap the remote APIs and the Room DAOs; ViewModels see them through small
  interfaces (`StoryLookup`, `ReaderLibrary`, `ArticleSource`, `LearnerStore`) so tests can use fakes.
- Room database `AppDatabase` (`tech-updates.db`): library (`read_later`, `read_history`), the For you
  model's data (`learner_events`, `impressions`), the article cache (`article_cache`), the preview picture
  lookups (`article_images`) and the sources (`sources`, `feed_items`, `hidden_sites`). Schemas are
  exported to `shared/schemas`; each version bump adds a migration (version 2 adds `article_cache` with an
  auto-migration, version 4 adds `article_images`, version 5 adds the sources tables and `source_id` on the story
  snapshots, version 7 adds `article_cache.menus_checked`) and a case in `data/local/MigrationTest.kt`, which builds the old version from its
  exported JSON and opens it with the current database.
- **Article cache** (`ArticleCache`, `ArticleRepository`): reader copies from the Jina reader are kept in
  `article_cache` (URL, Markdown, fetch time, size), so a story opens without waiting for the network.
  - `ArticleRepository.article(url)` reads the cache first and serves an entry younger than 7 days;
    otherwise it fetches (through `ReaderApi`, which keeps its own 20-article in-memory LRU) and stores
    a successful result. Failures are never cached.
  - **Menus** (task 3194): for some sites the reader copies the whole page. When a copy has 10 or more links (not
    images) before its first line with 25 or more words outside links (`data/remote/PageCopy`), `ReaderApi` asks
    once more with `X-Target-Selector: article`. That copy is used when the answer is 2xx with at least 100 words;
    otherwise (422 without an `<article>`, 429, timeout, short text) the whole page is kept and no error is shown.
    The header is never sent first: it fails on pages without an `<article>` and loses text on others.
    `ReaderApi.page` (the site check) never sends it.
  - Copies saved before this have `menus_checked = 0`. One that starts with menus is not served by `cached(url)`;
    `article(url)` fetches it anew and serves the saved copy when that fails. The same holds for a whole page saved
    while the second request was throttled, timed out or lost its connection. Any other whole page is a final answer
    and is not refetched for its menus.
  - Limits are in `ArticleCachePolicy`: 7 days, 300 articles, 20 MB of Markdown. Every write deletes
    expired entries and then the oldest ones beyond either cap.
  - Database errors count as a cache miss; the cache never breaks the reader.
  - `cached(url)` (no network) lets `ReaderViewModel` show a cached article together with the story, with
    no Loading state. `isCached(url)` and `prefetch(url)` are used by the background prefetch (#332), and
    `prefetch(url)` also by the reader to load the next article ahead.
- **Hero images** (task 2106; used by the article page and by Comfortable story rows): `AppContainer.heroImages: HeroImageSource` finds the preview
  picture of an article, `find(url)` (may use the network) and `cached(url)` (`Unknown`, `None`, `Found(url)`;
  never the network). `HeroImageRepository` implements it.
  - `PageImageApi` fetches the article page with GET over https only (an http article URL is `None`, no request),
    10 s for the whole fetch. The body is read as a stream and dropped at `</head>` or after 512 KB. Only
    `text/html` and `application/xhtml+xml`. Redirects are followed by hand (at most 5) and must stay on https.
  - `HeroImageParser` reads the `<meta>` tags `og:image`, `og:image:url`, `og:image:secure_url` (property or
    name, any attribute order, quotes and case), then `twitter:image`, `twitter:image:src`. The first non-empty
    value of the first family that has one is used: it is HTML-unescaped, resolved against the final page URL,
    upgraded to https, and is `None` for other schemes, `data:` URIs, values with spaces or brackets, `.svg`
    and the generic pictures in `GenericHeroImages` (arxiv.org static logos, bearblog, claude.ai, w3.org).
  - Remembered in `article_images` (page URL, nullable image URL, `checked_at`): found for 7 days, definite
    "no picture" (no tags, HTTP 4xx, not HTML, redirect off https) for 24 hours; limits in `HeroImagePolicy`.
    Network errors, timeouts, HTTP 408/429/5xx are not stored, but are not retried for 10 minutes (memory only).
    At most 1000 rows, oldest first, enforced on every write and by `cleanup()`, which the prefetch run calls
    next to `ArticleCache.cleanup()`. The prefetcher itself makes no lookups. SQLite errors count as a miss.
  - At most 4 pages are fetched at once. Callers for the same URL share one request, which runs in the
    repository's own scope: cancelling one caller does not fail the others; the request is cancelled when the
    last caller leaves.
- **Saved feed pages** (`PageSnapshots`, `FilePageSnapshots`): the first page of each feed and topic
  without a search is saved as JSON in `files/feed_pages/` after every successful load. When the network
  fails, `StoryRepository.feed` falls back to the in-memory page, then to this saved copy, and the feed
  shows its "Offline" banner with the time the page was fetched. So the feed also opens offline after the
  app was closed.

## Background fetch
- `work/PrefetchWorker` runs `data/ArticlePrefetcher` as one unique periodic WorkManager job
  (`article-prefetch`, every 3 h; Android may run it later in Doze). Each run refreshes the Top, Latest
  and This week feeds (also refreshing their saved copies), then downloads the reader copy of the first
  30 stories of Top (`PrefetchPolicy.TOP_STORIES`, counted without hidden sites) into the article cache, skipping self
  posts, stories already read and articles already cached. It ends with `ArticleCache.cleanup()`.
- Sources (tasks 2491, 2616): the same run calls `FeedStories.refresh()` (not forced, so the 30 minute age and
  `Retry-After` count) while the feeds above load, and waits for it before choosing; a feed failure never fails the
  run. It does nothing while no website is on. The 30 are the start of Top (`FeedMix`, without the learned order):
  one story per source in turn, Hacker News first, and site stories older than 7 days only if places are left. Only
  site stories that open in the reader take part (`readableBySite`); hidden sites are left out of both. If Hacker
  News cannot be reached the stored site stories are still downloaded. Wi-Fi and battery rules are the job's.
- Pacing for the free, keyless Jina reader: one request at a time with 1.5 s between requests
  (`PrefetchPolicy.PAUSE_MILLIS`), also before the second, article-only request of a copy that starts with menus.
  An HTTP 429, on either request, stops the run at once: the worker returns `Result.retry()`
  (exponential backoff from 15 min, at most 3 retries) when the next backoff is at least the response's
  `Retry-After`; otherwise it waits for the next regular run. Three network or server failures in a row
  also end the run. Nothing else retries, so errors never loop.
- **Battery and data:** at most 3 Hacker News feed requests and 30 article requests every 3 hours, usually far
  fewer because cached and read stories are skipped (with a website on, also one request per enabled feed, at most
  3 MB each, and one more for the front page); an article is typically tens of KB of Markdown, so a run
  is roughly 1-2 MB at most. By default the job runs only on an unmetered network (Wi-Fi) and never when
  the battery is low.
- **Settings › Downloads:** "Download articles in the background" (on by default) turns the job on or
  off; "Also on mobile data" (off by default) lets it run on any connected network. `MainActivity` runs
  `syncBackgroundFetch`, which applies the stored switches at start and on every change through
  `WorkManagerPrefetchScheduler`: enqueue with `ExistingPeriodicWorkPolicy.UPDATE` (keeps the schedule,
  swaps the constraints) or `cancelUniqueWork`.
- WorkManager starts on demand with `TechUpdatesApp`'s `Configuration` (its startup initializer is removed
  in the manifest), so `PrefetchWorkerFactory` can hand the worker the container's `ArticlePrefetcher`.
  Tests that launch the app pass `createPrefetchScheduler` and `createPageSnapshots` fakes to
  `AppContainer`.

## Images settings and network check
- **Settings › Images** (`SettingsStore`, `ImageSettings`): "Show images" and "Only on Wi-Fi", both on by
  default, read together as `ImagePrefs`. "Only on Wi-Fi" is disabled while "Show images" is off.
- `data/NetworkStatus` (commonMain): `unmetered: Flow<Boolean>`. Android: `AndroidNetworkStatus` (`:app`,
  default network callback, `NET_CAPABILITY_NOT_METERED`, needs `ACCESS_NETWORK_STATE`). iOS:
  `IosNetworkStatus` (NWPathMonitor: satisfied, not expensive, not constrained). Both register their
  listener when the flow is collected and unregister when collection ends. Platforms pass it to
  `AppContainer(createNetworkStatus = ...)`.
- `AppContainer.imagesAllowed: Flow<Boolean>` = show && (!wifiOnly || unmetered), distinct
  (`imagesAllowedFlow`). The network is only watched while both switches make it matter. Nothing draws
  pictures yet; later hero-image tasks read `imagesAllowed`.

## Sources (contract)
Approved plan and product rules: `docs/SOURCES_V2_PLAN.md`, and `docs/SOURCES_PLAN.md` where v2 says nothing else
(their rules win over this section). Lands on the `sources` branch only. v2 tasks V1 (data and rules, task 2614),
V2 (mixed lists, task 2615, "v2: mixed lists" below), V3 (reader, pictures and offline, task 2616), V4 (the check
while adding a website, task 2617), V5 (News screens, task 2618, "v2: News screens" below) and V7 (For you, task 2620)
are done, and V9 (the regression, task 2622: `docs/REGRESSION.md`). What they build on is under "v2: interfaces and file ownership" below. v1: S1 (types, catalogue,
interfaces), S2 (download and parser), S3 (database) and S4 (repository, refresh, merge), S5 (Settings row and Sources
screen), S6 (My sites, removed again by V5), S7 (add a website) and S9 (For you, Library, background)
and S8 (hiding a site) are done. The store and privacy texts for all of this are drafted in
`docs/play/SOURCES_STORE_CHANGES.md` (task 2621); they describe what is sent to whom, so change them with the code.

### Types and rules
- `domain/Source.kt`: `Source(id, name, siteUrl, feedUrl, kind: SourceKind {HN, STARTER, CUSTOM}, enabled)`,
  `readsInApp: Boolean?`, `Source.HackerNews`, `Source.HN_ID = "hn"`, `Source.VERGE_ID`,
  `Source.CONVERSATION_ID`; `List<Source>.showsMySites()`,
  `List<Source>.hackerNewsOn`;
  `isHackerNews(storyId)` (digits only), `feedStoryId(sourceId, guidOrLink)` = `f:<sourceId>:<16 hex>`,
  `sourceIdOfStory(storyId): String?`, `customSourceId(feedUrl)` = `c-<16 hex>`. Hash: FNV-1a 64; ids are stored,
  so it never changes.
- `domain/StarterSources.kt`: `StarterSources.all`, the six starter sites, off; `StarterSources.makers`: the maker's two
  blogs (kind STARTER), on.
- **The maker's blogs** (task 2624): without a row they are followed and on, so a fresh install and an update both
  show them once, with no migration; `remove` leaves a row with `removed`, which keeps them away. `FeedStoryRepository`
  stores the row of a bundled source before its first fetch. A CUSTOM row with the same feed address (`addressKey`)
  stands in for the bundled one while that has no row, and removing it stores the bundled one as removed. So a fresh
  install has the "Sites" filter, and refreshes these two feeds with News and in the background run.
- **Hacker News starts on** (v2, replacing task 2564), the starters off. A `sources` row overrides the default, so a
  stored choice is kept. With none on, the Settings row says "Choose sites to follow". The Hacker News row in Sources
  reads "Stories with points and comments".
- **Followed and suggested** (v2): bundled means Hacker News, the maker's blogs and the starters. A bundled source
  without a row is followed if it is on by default (Hacker News, the maker's blogs) and suggested otherwise. So a starter the user switched on, or on and off
  again, stays followed. `remove` works for every source (a bundled one keeps its row with `removed`), `restore`
  brings a bundled one back, switched on. Added sites are always followed.
- **Opens in the reader** (v2), one rule: `Story.opensInReader(source)`; `Source.storiesOpenInReader` is the same for
  a source's row. Hacker News yes; The Verge and The Conversation no
  (one list of source ids and domains in `domain/Source.kt`; subdomains too, also in feeds the user added); a source
  with `readsInApp == false` no; else yes. `source` is null for a saved story of a removed site.
  `Story.isFeedStory` says only where a story is from. Rows and taps read `StoryCardUi.opensInReader`.
- `Story.sourceId` defaults to `hn`. A feed story has `points = 0`, `numComments = 0`, `storyText = null`,
  `url` = the entry's https link, `author` possibly "", and `createdAtEpochSec` = the entry's date, else the time it
  was first seen (kept on later refreshes).
- **Check before Hacker News**: `fetchStory`, `discussion`, the discussion panel and sheet, `DeepLink.storyUrl` and
  `hnLink` are only for `isHackerNews(id)`. A feed story has no points, comment button or discussion anywhere.
- **Reader for a feed story** (task 2616): found by id in the in-memory stories, then `FeedStories.story(id)`, then
  the library, so it also opens after process death; a story that is in none of them (dropped by its feed, never
  saved or read) says so, with no Hacker News button. The top bar has the source's name and icon, the byline no
  points, the dock no comments; "Continue on" and share use the article's address (for an aggregator such as
  Lobsters the linked article, which is the entry's link). Article text, cache and preview picture are as for
  Hacker News. With `opensInReader` false (the rule changed, or a link by id) the reader asks for no copy and no
  picture and shows the BLOCKED note with the button to the site.
- A refused copy (HTTP 451, or 403 "domain blocked") shows that same note, also for Hacker News stories.
- In the panel and sheet layouts a tap on a feed story that opens in the reader clears the panel and opens the
  reader full screen, since there is no discussion to show.
- A feed story that does not open in the reader opens `url` in the in-app browser, with no screen in between, and is
  never passed to `ArticleSource`, `HeroImageSource` / `rememberHeroImage` (pass null) or the prefetcher.
- **Read**: opening a story in the reader only records `OPEN`; it becomes read when the reader reaches the end, on
  "Continue on <site>" or with "Mark read". Opening a story on its site is that "Continue": `OPEN` plus
  `markRead(story, ReadHow.CONTINUE)`, with the usual Undo, and the panel is cleared.
- **Names** (task 2491): News, For you and Library show the source's name, also while it is off. A saved story of
  a removed site shows the article's domain (no name is kept with it).
- **For you** (tasks 2491, 2620): the stored stories of the websites that are on (`FeedStories.siteStories`) are
  candidates beside the Hacker News pool; one at the address of a pool story, or of another site's, is left out.
  Loading For you fetches no feed. Hidden sites are left out of the Hacker News pool. Feed stories older than 14 days
  are not candidates, so a site that posts less often can have none. Without a site candidate the pool is ranked by
  `Ranking.rank` with the Hacker News points, as the web app does.
- **For you over several sources** (task 2620, `ui/foryou/ForYouMix.kt`, pure): popularity is a story's place inside
  its own source (Hacker News by points, a site newest first), from 1 down to nearly 0. `Ranking.rank` scores each
  source on its own; the `recommender` package is unchanged. While too little is learned the sources take turns, one
  pick each per round, Hacker News first, then the sites in source order. With a model every other pick is the best
  score of any source and the picks between go to the sources in turn, so a source the user reads gets more places
  and each of N sources keeps at least one place in 2N while it has stories. Reasons ("you read about") come from the
  model and apply to site stories as to Hacker News ones. The maker's blogs get neither kind of pick while they have
  to wait (`MakerSpacing`, "v2: mixed lists" below), so the guarantee of one place in 2N is not theirs. Resetting the learning clears the events and impressions of
  every source. The interest searches go through `candidates`, which asks Hacker News only while it is on.
- **Hide a site** (task 2490): a press and hold on a row in Top, Latest, This week or For you opens a menu (Read
  later, Share, "Hide stories from <site>"; no hide item for feed stories and posts without a link). The stories leave
  those lists and their search results at once. Read later and Read keep them. Settings, Sources shows the site again.
- Hacker News switched off or removed: see "v2: mixed lists" below.

### v2: mixed lists (task 2615)
- `domain/FeedMix.kt` is pure: `mix(MixInput, address, affinity)` builds Top, Latest and This week from the loaded
  Hacker News pages and one list of stored headlines per site; `matches` is the sites' search and topic filter.
  With no site story it returns the pages as they came (repeated ids dropped), so Hacker News alone is as before
  (`HackerNewsOnlyGoldenTest` compares requests and order with the repository driven without sources).
  - Top: one story per source per round, Hacker News first, then the sites in source order. Site stories older than
    7 days (`RESERVED_MAX_AGE_SEC`) take no turn: they follow the whole mix, newest first. A source that runs out
    drops out.
  - This week: the same rounds; Hacker News in the API's order (points), site stories of the last 7 days only.
  - Latest: newest first.
  - **The maker's blogs stand lower** (task 2655, `domain/MakerSpacing.kt`, shared with For you): the k-th story of
    `StarterSources.makers`, both counted together, stands at place 5k or later (5, 10, 15 ...) in Top, This week
    and For you while another source has a story to list. The newest post of either blog is next. A waiting blog misses its turn, the other lanes keep their
    order; once the others have run out, its stories follow. While Hacker News has a page to load, the list stops
    there rather than fill up with them. In Top "run out" is about the rounds: the older site stories after the mix
    come after these too, and an older maker story among them keeps its place there. Latest, a list narrowed to one
    site and one with only these blogs on hold nothing back. By source id, whatever was learned: a CUSTOM entry of
    the same blog is an ordinary source. A maker post shown as its Hacker News entry still counts as theirs in Top
    and This week, so a later page moves no place.
  - Learned interest (3 or more engaged stories, `Ranking.MIN_SIGNALS`): each source's stories are reordered by
    affinity within windows of 10 (`LEARNED_WINDOW`), in Top (all sources) and This week (sites only). Whose turn
    it is does not change. Not with Hacker News alone, and not in Latest.
  - One entry per address (`addressKey`); the Hacker News entry wins. One found on a later page takes the place the
    site story already had. Two Hacker News posts of one link stay two.
  - Paging only adds at the end: the rounds (and Latest) stop where the next Hacker News story is needed and its
    page is not loaded.
- `FeedViewModel` takes the site headlines and the learned model when a list loads and keeps them while paging.
  `FeedStories.refreshSites` (never asks Hacker News) runs beside the Hacker News request; what it brings is taken
  only while the list is on its first page. A change of which sources are on builds the list again. The pick of
  `selectSource` narrows the lists to one source; hidden sites are taken out of the Hacker News pages only.
- A failed Hacker News request with stored site headlines shows those, without its own error. The "Offline" banner
  is the saved page's, or, without a Hacker News page, the sites' last success when every one of them fails.
- **Hacker News off or removed**: `StoryRepository.feed` and `candidates` answer empty without a request (the lists,
  For you and the background run all go through them). `fetchStory` and `discussion` still load, so saved and read
  stories keep their discussions.

### v2: News screens (task 2618)
- News has three tabs; "My sites" (`FeedTab.MY_SITES`, `MySites`, its chips) is gone. A saved tab id `sites` reads as
  Top (`FeedTab.fromId`), and `SettingsStore.FEEDS` still accepts it.
- `ui/feed/SiteFilter.kt`: the "Sites" filter, the first chip of the chip row (alone on Expanded windows, where the
  sidebar holds the topics), shown from two sources that are on (`FeedUiState.showSiteFilter`). It opens a sheet with
  "All sites" and those sources; the chip then shows the picked name. The pick holds across the three tabs, is not
  saved, and is forgotten when its source goes off or the filter does.
- Ranks and the heat bar are drawn only while Hacker News alone is listed (`FeedUiState.ranked`); the count line says
  "sorted by points" only then, and "last 7 days" for This week, or for Top when `ranked`.
- Without stories, `FeedScreen` says which case it is: no source on (`noSource`), sites without a stored headline
  (`noStoriesYet`), both with a "Sources" button; else everything read, or nothing matching.
- Coming to News calls `FeedViewModel.onShown`, which refreshes the sites that are due.
- The "Sites" chip and refreshed stories arrive after the first frame, in front of what is shown. A lazy list would
  keep its old first item in place and leave them out of sight, so the chip row and the News list, while at their
  start, stay there (`ui/common/StayAtStart.kt`, task 2622).

### Interfaces
Fetch and parse, `data/remote/Feeds.kt`:
```kotlin
interface FeedFetcher { suspend fun fetch(url: String, validators: FeedValidators = FeedValidators()): FeedResponse }
interface FeedParser { fun parse(body: ByteArray, contentType: String?, baseUrl: String): ParsedFeed? }
data class FeedValidators(val etag: String? = null, val lastModified: String? = null)
sealed interface FeedResponse   // Fetched(url, body, contentType, validators), NotModified,
                                // RateLimited(retryAfterSec), Failed(reason: FeedFailure, status: Int? = null)
enum class FeedFailure { NOT_HTTPS, NOT_PUBLIC, HTTP_STATUS, TOO_LARGE, TIMEOUT, NETWORK }
data class FeedEntry(val guid: String?, val title: String, val link: String, val author: String, val publishedAtEpochSec: Long?)
data class ParsedFeed(val title: String, val siteUrl: String?, val entries: List<FeedEntry>)
object FeedLimits   // MAX_BYTES 3 MB, TIMEOUT_MILLIS 20 s, MAX_REDIRECTS 5, MAX_STORIES_PER_SITE 50
```
- S2 implements them as `class FeedApi(engine: HttpClientEngine = defaultHttpEngine()) : FeedFetcher` (`FeedApi.kt`)
  and `class XmlFeedParser : FeedParser` (`FeedParser.kt`).
- Only https addresses of public website names are asked, redirects included: IP addresses, one-word names and local
  endings (`.local`, `.lan`, `.internal` …) are refused (`NOT_PUBLIC`). What a public name resolves to is not checked.
- Redirects stay on https. No DTDs or external entities. Titles and authors are decoded to plain text. Entries without
  a title or without an https link are dropped; http links are not rewritten.

#### Feed parser: our own, not RSS-Parser (task 2484, 2026-12-25)
Compared with `com.prof18.rssparser:rssparser` 6.2.0: its source, and `RssParser().parse` run on the iOS simulator
(iOS workflow run 51813289762) over the six starter feeds and a few edge cases. It read the six feeds' titles, links
and dates, but:
- No author for Lobsters (RSS `author`), and only the last of EFF's two `dc:creator`s.
- No guid for RSS 1.0 (`rdf:about`), relative Atom links left as written, `&amp;#8217;` left as `&#8217;`.
- A prefixed Atom feed (`<a:feed>`) fails to parse.
- It is `suspend` only and takes a `String`: `FeedParser.parse` is not suspending, and we would still decode the bytes.
  Dates stay text, so date parsing is ours either way.
- It parses with NSXMLParser on iOS and XmlPullParser on Android, so the platforms can differ and our Android host
  tests would not cover iOS.

`XmlFeedParser` is one common-code tokenizer (`XmlReader`), so both platforms behave the same and `FeedParserTest`
(in `commonTest`) runs on the simulator in CI. The price is that the XML handling is ours to maintain:
- Lenient: undeclared HTML entities and stray `&` or `<` are accepted. A root element that never closes is not a feed.
- DOCTYPEs are skipped unread.
- Encodings: UTF-8, UTF-16, windows-1252 (also for ISO-8859-1 and ASCII); anything else is read as UTF-8.
- A field is cut at 4096 characters, more than 256 nested elements is not a feed, and at most 100 namespace prefixes
  are kept. No regex with two unbounded repeats on feed text: feeds are untrusted, and it can hang on a small one. No look-behind either:
  Kotlin/Native rescans the text for each match (4,000 attributes took 33 s on the iOS simulator, 4 ms on the JVM).
- All entries are returned in feed order; keeping the 50 newest is the repository's job.

Repository side, `data/Sources.kt`:
```kotlin
interface SourceSettings {
    val sources: Flow<List<Source>>                 // every one: HN, maker's blogs, starters in catalogue order, added oldest first
    val followed: Flow<List<Source>>                // on or off; same order
    val suggested: Flow<List<Source>>               // bundled and not followed; fresh install: the six starters
    val statuses: Flow<Map<String, SourceStatus>>   // SourceStatus(lastSuccessAtEpochSec: Long?, failing: Boolean)
    suspend fun setEnabled(sourceId: String, enabled: Boolean)   // on follows a suggested one; off does nothing to it
    suspend fun add(source: Source): AddSourceResult   // ADDED, ALREADY_ADDED (same id or feed URL), LIMIT_REACHED
    suspend fun rename(sourceId: String, name: String)
    suspend fun remove(sourceId: String)            // any source; drops its stored stories, not saved or read ones
    suspend fun restore(sourceId: String)           // a suggested bundled one: followed and on
    suspend fun setReadsInApp(sourceId: String, readsInApp: Boolean?)   // null = not checked
}
enum class SiteCheckResult { READABLE, REFUSED, UNKNOWN }
interface SiteCheck {                               // ReaderSiteCheck; see "The site check"
    suspend fun check(storyUrls: List<String>): SiteCheckResult   // newest first, at most two tried; stores nothing
    suspend fun recheck(sourceId: String): SiteCheckResult        // stored stories; UNKNOWN keeps the old value
interface FeedStories {
    val stories: Flow<List<Story>>                  // every source merged, newest first
    suspend fun refresh(force: Boolean = false): Result<Unit>
    val siteStories: Flow<List<Story>>              // websites that are on, newest first, repeats kept
    suspend fun refreshSites(force: Boolean = false): Result<Unit>   // websites only
    suspend fun story(id: String): Story?           // feed stories only
}
interface SourceDiscovery { suspend fun discover(input: String): Discovery }
    // Found(source, storyCount, latest), NoFeed(host, unusableFeed), InvalidAddress, Failed(reason), RateLimited(retryAfterSec)
interface HiddenSites { val hidden: Flow<List<String>>; suspend fun hide(domain: String); suspend fun show(domain: String) }
```
- S4: `FeedStoryRepository` implements `SourceSettings`, `FeedStories` and `HiddenSites`; `AppContainer` exposes them
  as `sourceSettings`, `feedStories`, `hiddenSites`, with a `createFeedApi: () -> FeedFetcher` seam. It needs the
  Hacker News front page from `FeedSource.feed(FeedQuery(FeedType.TOP))`.
- "Same address" for de-duplication: scheme and fragment ignored, host without `www.` in lower case, no trailing `/`,
  query kept.
- One failing site never blocks the others and keeps its last stories. After `RateLimited` a site is left alone until
  `Retry-After` has passed (30 minutes without one), also when forced. At most 50 newest stories are kept per site.
- S7: `SourceDiscoveryService(fetcher, parser)` implements `SourceDiscovery`, trying the address, then the page's
  `<link rel="alternate">` feeds, then `/feed`, `/rss`, `/feed.xml`, `/rss.xml`, `/atom.xml`, `/index.xml`,
  `/feed.atom`. `Found.source` has `id = customSourceId(feedUrl)`, `kind = CUSTOM`, `enabled = true`. It is exposed
  as `AppContainer.sourceDiscovery`.
  - It reads at most five advertised feeds (comment feeds last), takes one only if it has an entry with a title and an
    https link (else `NoFeed(unusableFeed = true)` when nothing better turns up), gives the whole search 60 s, and
    does not ask a host again before its `Retry-After` has passed.
  - HTML tags are read by `data/HtmlTag.kt`, shared with the preview pictures.
  - `ui/sources/AddSource*` is the screen (`settings/sources/add`). It says when the site is already under Your sites
    (the same feed address or home page as a followed one), and
    after adding starts `FeedStories.refresh()` on `AppContainer.backgroundScope`.
  - Source names are at most `Source.MAX_NAME_CHARS` (60), from the feed and in Rename.
- **The site check** (task 2617): `data/ReaderSiteCheck.kt`, exposed as `AppContainer.siteCheck`.
  - It asks the reader for the two newest stories at once, within 20 s in all. It reads `ReaderApi.page` (the whole
    answer, no memory cache) and writes nothing to the article cache. Addresses of The Verge and The Conversation are never
    asked for.
  - `READABLE`: one of them is an article (the other is not waited for). `REFUSED`: every one asked for is kept
    from the reader. `UNKNOWN`: anything else (offline, timeout, 5xx, 429, a missing page, no story).
  - Kept from the reader (`data/ReaderPage.kt`): HTTP 403 (the service's "domain blocked") or 451; a 2xx answer
    whose header warns of target error 401, 403 or 451 or of a CAPTCHA; a bot check (a known phrase and under
    2,000 characters of text); a consent wall (a known phrase and under 400 characters outside the paragraphs about
    cookies, consent, partners or privacy); under 100 characters of text. From 100 to 400 characters say nothing
    (`UNKNOWN`): a short post looks like a teaser. "Text" is the lines of at least 40
    characters that are not mostly links, without pictures. Any other target error says nothing (`UNKNOWN`).
  - After a 429 the service is not asked before its `Retry-After` (1 minute without one, at most 1 hour).
  - Add a website: the check starts with the preview and runs on `backgroundScope`, so "Add" works at once and the
    answer is stored when it arrives (`UNKNOWN` stores nothing). Another address, or leaving without adding, stops it.
  - "Check again" (V6) is `siteCheck.recheck(sourceId)`: the newest stored stories; it stores `READABLE` or
    `REFUSED`. It answers `UNKNOWN` without asking for Hacker News, The Verge, The Conversation and a source with
    no stored story.
  - The reader itself does not use this rule: there a 403 is still `ReaderFailure.SERVER`.
- Refresh: a source is due 30 minutes after it was last tried. `refresh()` does nothing while no feed source is on.
  Six downloads run at a time; each gets 20 s for download and parse. Feeds are read through
  `uncachedHttpEngine()` (no NSURLSession cache) with the User-Agent `Code7TechUpdates/<version> (+support page)`.
  `Retry-After` counts for at most 24 h. A fetch result is applied in one transaction that re-reads the source and
  stores nothing for one that was removed or switched off meanwhile.
- Times of feed stories (`data/FeedRules.kt`): a stored story keeps its time unless the feed now dates it earlier; a
  future date becomes the time first seen; on the first fetch of a site an undated entry counts as a day old, in feed
  order; later, a new undated entry listed below a known one goes right under the entry above it.
- A hidden site matches a story when `domainOf(story.url)` equals it or ends with `.` + it. Only Hacker News stories
  are filtered; posts without a link never are.

Test fakes (`shared/src/androidHostTest/fixtures`, `SourceFakes.kt`, also visible to `:app` tests):
`FakeFeedFetcher`, `FakeFeedParser`, `FakeSourceSettings`, `FakeFeedStories`, `FakeSourceDiscovery`, `FakeSiteCheck`, `FakeHiddenSites`.

### Database 4 -> 5 (S3)
Additive auto-migration, with a case in `MigrationTest`. `main` must not use version 5 for anything else while
sources is off it, and a build of `main` (version 4) does not open a version 5 database: uninstall first.

| Table | Entity | Columns (primary key first) |
|---|---|---|
| `sources` | `SourceEntity` | `id`, `name`, `site_url`, `feed_url`, `kind`, `enabled`, `added_at`, `etag`?, `last_modified`?, `last_attempt_at`?, `last_success_at`?, `retry_after_until`? |
| `feed_items` | `FeedItemEntity` | `story_id`, `source_id` (indexed), `title`, `url`, `author`, `published_at` |
| `hidden_sites` | `HiddenSiteEntity` | `domain`, `hidden_at` |

Times are epoch seconds. A starter has a row only once it was switched, removed or checked (a maker's blog also once fetched); its name and URLs come from the
catalogue. Hacker News may have a row for `enabled`.

```kotlin
interface SourceDao {     // database.sourceDao()
    fun observeAll(): Flow<List<SourceEntity>>
    suspend fun get(id: String): SourceEntity?
    suspend fun upsert(source: SourceEntity)
    suspend fun delete(id: String)
}
interface FeedItemDao {   // database.feedItemDao()
    fun observeAll(): Flow<List<FeedItemEntity>>
    suspend fun get(storyId: String): FeedItemEntity?
    suspend fun replaceForSource(sourceId: String, items: List<FeedItemEntity>)   // one transaction
    suspend fun deleteForSource(sourceId: String)
}
interface HiddenSiteDao { // database.hiddenSiteDao()
    fun observeAll(): Flow<List<HiddenSiteEntity>>   // newest first
    suspend fun upsert(site: HiddenSiteEntity)
    suspend fun delete(domain: String)
}
```
`StorySnapshot` gets `@ColumnInfo(name = "source_id", defaultValue = "hn") val sourceId: String`, carried by
`toSnapshot()` and `toStory(id)`; this covers `read_later`, `read_history`, `learner_events` and `impressions`.

### Database 5 -> 6 (v2 V1)
Additive auto-migration: `sources.removed` (integer, default 0) and `sources.reads_in_app` (nullable; null = not
checked). `MigrationTest` covers 4 to 6 and 5 to 6. `main` must use neither 5 nor 6 for anything else.

### v2: interfaces and file ownership
**V2, mixed lists.** The News screens (V5) read only `FeedUiState` and call `FeedViewModel`:
- `sites`: the sources that are on, for the "Sites" filter. `sourceId` is the picked one ("" = all) and
  `selectSource(id)` picks.
- `noSource`, `noStoriesYet`, `ranked`: see "v2: News screens".
- `content` stays `FeedContent`, every card built with `toCard(saved, source)` (`sourceName`, `opensInReader`).
- `FeedStories.stories` (newest first, repeated addresses dropped) and `refresh(force)` are unchanged for V3 and V7.
  The News lists use `siteStories` and `refreshSites`.

**V3, reader** (task 2616, done): see "Reader for a feed story" above.

**V4, check.** Implements `SiteCheck` in `data/SiteCheck.kt`, exposes `AppContainer.siteCheck`, and adds
`Found.source.copy(readsInApp = ...)` (`add` keeps it; UNKNOWN is null). An address that matches a `suggested` source
is `restore`d, not reported as already there.

**V6, Sources screen** (done, task 2619). "Your sites" lists `followed`, each with a switch and a menu: Rename (added
sites), Remove (every site, asks first) and "Check again" (not for Hacker News, The Verge or The Conversation); "Suggested sites" lists
`suggested` with "Add" (`restore`, then `FeedStories.refresh()` on `backgroundScope`). A site with
`!storiesOpenInReader` says it opens on its own site. "Check again" calls `SiteCheck.recheck(id)`.
`SourcesViewModel.Factory` passes `container.siteCheck`; without a check the menu item is hidden.

**V7, learning.** Uses `FeedStories.stories`, `SourceSettings.sources` and `hackerNewsOn` (no Hacker News search
otherwise). Per-source popularity and the fair share live in `ui/foryou/`; `recommender/` does not change.

Paths are under `shared/src/commonMain/kotlin/com/code7/techupdates/`; each task owns its new tests. A file that is
not listed, or a change in another task's file, waits for that task to merge.

| Task | Files |
|---|---|
| V2 #2615 | `domain/FeedMix.kt` (new), `data/FeedStoryRepository.kt`, `data/FeedRules.kt`, `data/StoryRepository.kt`, `ui/feed/FeedViewModel.kt`, `FeedUiState.kt`, `MySites.kt` |
| V3 #2616 | `ui/reader/*`, `ui/library/*`, `ui/components/StoryRow*.kt`, `StoryMenu.kt`, `HeroImage.kt`, `ui/discussion/*`, `ui/AppRoot.kt`, `ui/ListRoutes.kt`, `ui/ShellPanel.kt`, `ui/Routes.kt`, `data/ArticlePrefetcher.kt`, `data/HeroImage*.kt`, `work/*`, `strings_reader.xml`, `strings_components.xml` |
| V4 #2617 | `data/SiteCheck.kt` (new), `data/SourceDiscoveryService.kt`, `ui/sources/AddSource*`, `strings_add_source.xml` |
| V5 #2618 | `ui/feed/*` except V2's three files, `ui/components/TopicChips.kt` and a new filter component, `ui/sidebar/*`, `ui/ShellLayout.kt`, `strings_feed.xml`, `strings_mysites.xml` |
| V6 #2619 | `ui/sources/Source*`, `ui/settings/*`, `strings_sources.xml`, `strings_hidden_sites.xml`, `strings_settings.xml` |
| V7 #2620 | `ui/foryou/*`, `strings_foryou.xml` |
| V8 #2621 | store and privacy texts (`docs/`, `store/`) |
| V9 #2622 | `.maestro/*`, `docs/REGRESSION.md` |

Known overlaps:
- V3 changed a few lines of `FeedViewModel.kt` (V2), `FeedScreen.kt` (V5), `ForYouScreen.kt` and
  `ForYouBrowseViewModel.kt` (V7): `onOpen` now takes the card's `opensInReader`. Whoever is second rebases.
- V3 and V4 both add to `AppContainer.kt`; the second to merge rebases.
- A task that changes a screen also updates that screen's goldens in `app/src/test/screenshots`.

### Who owns which files (v1)
A task edits only its own files; `S2`/`S3` and `S5`/`S6` can then run side by side. Paths are under
`shared/src/commonMain/kotlin/com/code7/techupdates/` unless they say otherwise; each task owns its new tests.

| Task | Files |
|---|---|
| S2 #2484 | `data/remote/FeedApi.kt`, `FeedParser.kt`; parser fixtures; a parser library in `gradle/libs.versions.toml` and `shared/build.gradle.kts` if chosen |
| S3 #2485 | `data/local/*` except `SettingsStore.kt`; `shared/schemas`; `MigrationTest.kt` |
| S4 #2486 | `data/FeedStoryRepository.kt`; `AppContainer.kt` |
| S5 #2487 | `ui/settings/*`, `ui/sources/*` (new), `ui/AppRoot.kt`, `ui/Routes.kt`, `composeResources/values/strings_sources.xml` (includes the starter descriptions) |
| S6 #2488 | `ui/feed/*`, `ui/components/*`, `ui/sidebar/*`, `ui/ListRoutes.kt`, `ui/ShellLayout.kt`, `ui/ShellPanel.kt`, `ui/discussion/*`, `ui/reader/*`, `data/local/SettingsStore.kt` (feed id `sites`), `strings_mysites.xml` |
| S7 #2489 | `data/SourceDiscoveryService.kt`, `ui/sources/*` (after S5), `AppContainer.kt`, `ui/AppRoot.kt`, `ui/Routes.kt`, `strings_add_source.xml` |
| S8 #2490 | `ui/feed/*`, `ui/components/*` (after S6: long-press menu, filter in Top, Latest, This week and search), `strings_hidden_sites.xml` |
| S9 #2491 | `ui/foryou/*` (including the hidden-site filter there), `ui/library/*`, `data/ArticlePrefetcher.kt`, `work/*`, `recommender/*` only if needed |

S5 keeps `AppRoot.kt` and `Routes.kt` to itself while S6 runs; if S6 needs a change there, it waits for S5 to merge.
Two overlaps remain for S7-S9: S7 and S9 both edit `AppContainer.kt` (discovery; the prefetcher's feed refresh), so
the second to merge rebases; and S8's long-press menu in For you and Library is wired by S9 if S8 merges first, else
by S8.

## Navigation
- One `NavHost` in `AppRoot.kt`; routes are constants in `Routes.kt`.
- Four top-level destinations: `news`, `foryou`, `library`, `settings`. Each keeps its own state when you switch.
  They are the bottom bar, the icon strip at Tall size, or the sidebar at Expanded size (below).
- Window size class: `windowSizeClass(width, height)` in `ui/common/WindowSizeClass.kt` is the one pure rule
  (Compact < 600 dp wide; Medium from 600 dp; **Tall from 700 dp wide and 800 dp high**; **Expanded from 1080 dp wide
  and 600 dp high**, which wins over Tall), provided by `WithWindowSizeClass` at the top of `AppRoot` as
  `LocalWindowSizeClass`, with the window's size as `LocalWindowWidth` and `LocalWindowHeight`. A big phone on its side
  (915x412) is Medium and keeps the bottom bar, as do 673x841 and 1024x768; tablets on their side (1133x744 and up) are
  Expanded; upright tablets (744x1133, 834x1194, 1032x1376) are Tall.
- The Tall layout: `IconStrip` (`ui/sidebar/IconStrip.kt`, 56 dp plus the start inset) replaces the bottom bar and has
  no feeds, lists or topics, so the screens keep their own controls (`isExpandedWindow` is false). It shares
  `NavDestinations` with the sidebar (order, `nav-<route>` tags, selection, tap), and has the same tab role and selected
  style. `AppRoot`'s tree is `Column { Row { sidebar | strip; content; panel? }; sheet? }` for every size class, with the
  content at the same place, so turning between Tall, Expanded and the phone layout rebuilds nothing.
- The sidebar (`ui/sidebar/AppSidebar.kt`, 280 dp) belongs to the shell, not to a screen. At Expanded it replaces the
  bottom bar on the four top-level screens and is not shown in the reader and the full-screen discussion. `AppRoot`
  keeps one tree for both layouts (`Row { sidebar?; Scaffold { NavHost } }`, the content always at the same place),
  so turning between Expanded and the phone layout does not rebuild the screens and keeps scroll, search text,
  feed and topic.
- The sidebar owns no state. Feed, topic and library list are the view models' (`FeedViewModel`,
  `ForYouBrowseViewModel`, `LibraryViewModel`), which `AppRoot` scopes to the News back stack entry (the start
  destination, never popped by top-level navigation) so the shell and the screens share the same instances.
  `sidebarSelection(...)` says what is highlighted for the open screen; choosing a feed from another screen goes to
  News, a library list to Library, a topic to For you when it is open and otherwise to News.
  At Expanded the screens leave out what the sidebar has (wordmark, feed control, topic chips, library tabs); News
  shows a header with the feed name and its story count instead.
- The discussion panel (`ui/discussion/`) is the third zone of the Expanded layout: after the sidebar and the content,
  `AppRoot` adds `DiscussionPanelHost` at the right of News, For you and Library (not Settings, the reader or the
  full-screen discussion). Width: `discussionPanelWidth` = 420 dp, or 360 dp when the list would keep less than 440 dp
  beside it (1133 dp wide iPad mini); the list is never narrower than 360 dp. The panel is the discussion screen's
  content, not a copy: `CommentsList` (the thread, states and report dialog) and `rememberCommentsActions` are shared
  with `CommentsScreen`, and the model is a `CommentsViewModel` kept in the News entry's store under the key
  `discussion-<storyId>`, one per story, so folded threads survive the reader and a change of story starts from its own
  model (the old thread cannot show under the new title). Picks are `DiscussionPicksViewModel` (route -> story id, also
  in the News entry): every tab has its own and a pick lives until the panel is closed or another story is picked,
  whatever happens to the list. `PanelBridge` hands each route a `DiscussionPanelHandle` (null without panel); the
  list routes then make a row or comments tap call `onPick` (recording what a comments tap does today, never an
  OPEN; the reader records the OPEN when the article is opened from the panel) and provide `LocalPickedStory` so
  `StoryRow` marks the picked row selected. The panel comes after the content in the same `Row`, so the content does
  not move when it appears: turning to the phone layout drops the panel and keeps the list, turning back shows it with the
  same story. Back (`BackHandler` registered after the content) and Escape (`Modifier.closeOnEscape`, when the focus is
  inside the window) close it first. Focus and reading order: sidebar, list, panel.
- The discussion sheet is the Tall counterpart of the panel (`DiscussionSheetSlot` in `ShellPanel.kt`): below the row,
  over the full window width, `DiscussionSheetSpec.HeightShare` (45 %) of the window's height, docked rather than modal
  (no scrim; the row above it is shorter, so the list ends at the sheet's top edge). It is the same
  `DiscussionPanelHost` with `PanelLayout.Sheet`: the same thread, actions and `CommentsViewModel`, with a compact
  header (site and numbers on one line, title at most 2 lines, "Read article", share and close in one row). Picks, the
  list wiring (`PanelBridge`, `DiscussionPanelHandle.docked`), Back and Escape are the panel's, so a story picked in
  one layout is in the other after a turn. It shows only with a pick (no empty state), animates with
  `expandVertically`/`shrinkVertically` unless `rememberReduceMotion()`, and is there from the first frame after a turn or
  the reader. While it is open the row consumes the window's bottom insets (the sheet pads its own content), and
  `KeepPickedRowVisible` scrolls the list so that the picked row is not under the sheet (it follows the viewport as it
  shrinks). "Read post" replaces "Read article" for a story without a link, in panel and sheet.
- Bottom edge: with no bottom bar (Tall, Expanded) the screens' Scaffolds would pad the lists above the gesture bar and
  leave a blank strip. `BottomEdgeContent` (`ui/common/BottomEdge.kt`) passes the Scaffold's bottom padding on as
  `LocalBottomEdge`, which the lists (News, For you, Library, Settings) use as content padding: they draw to the window's
  edge and the last row still scrolls clear. It is zero on phones, and while the sheet is open. Snackbars stay above
  the bar (the Scaffold places them by its bottom inset) and above the sheet.
- `story/{id}` (reader) and `comments/{id}` (discussion) are full screen, without the bottom bar. They
  also open from deep links, so Back falls back to News when nothing is below them.
- The reader can close itself: pulling up past the end of the article (or the "Mark read and close"
  accessibility action) marks the story read and calls `onClose(receipt)`. `AppRoot` pops the reader
  and hands the receipt to the list below (`ReadFromReaderEffect`), which shows its usual "Marked as
  read" snackbar with Undo. Below the discussion there is no snackbar, so the receipt is dropped.
- The discussion's story header goes back to the reader it came from (the article that reader shows now, also after a
  swipe), or opens a reader when it was opened from a list (`openReaderFromComments`).

### Swiping between articles
The rules are in [SOUNDS_AND_SWIPE.md](SOUNDS_AND_SWIPE.md), section 2; this is how they are built (task 3118).
- **Reading order** (`ui/reader/ReadingOrder.kt`). `AppRoot` holds one `ReadingOrders`. News, For you and Library each
  call `ReportReadingOrder(cards)`: an effect keyed on the ids, so scrolling costs nothing. `openReader(storyId, order)`
  puts a copy (`readingOrder`: 50 each way, only stories that open in the reader) in the `SavedStateHandle` of the
  reader's back stack entry (`Routes.KEY_ORDER`). The panel and the sheet use the order of the list beside them. Every
  other way into the reader has no order.
- **One story or many.** `ReaderRoute(storyId, order, ...)` composes `ReaderScreen` for one story, and for an order
  `ReaderPagerRoute`: a `HorizontalPager` inside the reader's one scaffold (`ReaderScaffold`). The top bar, progress and
  dock get the state of the settled page. Both show an article with `ReaderPage`.
- **View models.** One `ReaderViewModel` per page, by story id. `prepare()` runs when the page is composed: the story and
  its cached text, no network. `onSettled()` does what waits for the page to rest: `OPEN`, the mark-as-read clock and
  the fetch. `onLeft()` ends it, so the end of an article counts only on the settled page. `ReaderPagesViewModel` holds
  what the pages share: which one is settled, load-ahead and the hint.
- **A settled page change is known in one place**, `SettledPageEffect` in `ReaderPager.kt`. Settled is the pager's
  `settledPage` once it is in its place, so a finger that stops a page half way settles nothing.
- **Load-ahead** (`LoadAhead`): the delay, direction, network and HTTP 429 rules in one class without Compose. It
  fetches with `ArticlePrefetch.prefetch`.
- **Gestures.** The pulls listen to the vertical axis only. Code blocks and tables sit in `Modifier.keepsSidewaysDrags()`,
  which takes what their scroller leaves over, so the pager never gets it. A new sideways scroller in the article needs it too.
- **Scroll.** Each page saves its own position; `KeptScroll` restores it as the parsed article grows to its height.
- **Snackbars.** The host is shared, but each event carries on to the view model it came from, so Undo stays with its story.
- **Back in the list.** The reader reports its article (`ReaderNavigation.onArticle`); after a swipe `AppRoot` keeps it in
  `ReadingOrders.lastArticle`, and `ShowLastArticle` in the list scrolls to that row once, if it is not in view.

## UI conventions
- `docs/DESIGN_SYSTEM.md` is the contract for tokens, shared components and rules. Screens use
  `MaterialTheme.colorScheme`, its extensions in `ui/theme/ExtraColors.kt` and the shared components;
  no hex colours outside `ui/theme`.
- Density: `domain/Density.kt` (Comfortable, Compact), stored in `SettingsStore`, provided as
  `LocalDensityMode` next to the theme in `MainActivity`. Rows read it; screens do not pass it down.
  Comfortable `StoryRow`s ask `rememberHeroImage(story.url)` for their thumbnail (Compact and font scale 1.5+ do not,
  so make no lookup); the lookup lives and dies with the row's composition, in feed, For you and library alike.
- Story lists use `StoryRow` inside `SwipeActions`. The swipe actions are also custom accessibility
  actions, placed on the row's own clickable node (`LocalRowActions`), because TalkBack only offers the
  actions of the node it focuses.
- Touch targets are at least 48dp; the on-device accessibility checks fail anything smaller.
- Every animation jumps to its end state when `rememberReduceMotion()` is true.

## Testing strategy

**JVM tests** (`./gradlew testDebugUnitTest :shared:testAndroidHostTest`)
- `domain` and `recommender` tests live in `:shared` (`commonTest`, kotlin.test; the fixture-based
  `RecommenderParityTest` in `androidHostTest`). On a Mac, `:shared:iosSimulatorArm64Test` runs the
  `commonTest` ones on iOS too.
- JUnit 4, kotlinx-coroutines-test, Turbine, Ktor `MockEngine`, Room in-memory via Robolectric.
- Compose UI tests and Roborazzi screenshot tests also run here, on Robolectric. Goldens are in
  `app/src/test/screenshots`, light and dark for each screen state. Shared captures are in
  `uitest/ScreenshotTest.kt`; a screen with its own states has its own `<Feature>ScreenshotTest.kt`.
- `./gradlew verifyRoborazziDebug` compares, `recordRoborazziDebug` re-records after an intended change.

**Coverage** ([Kover](https://github.com/Kotlin/kover))
- At least 70% line coverage, checked by `./gradlew koverVerifyDebug`.
- Scope: `data` (`:app`) and all of `:shared` (`domain`, `recommender`), each module checked on its own. Excluded: Room-generated DAOs (`data.local`), `ui`, `*_Impl`.
- HTML report: `./gradlew koverHtmlReportDebug` (`app/build/reports/kover/htmlDebug/index.html`,
  `shared/build/reports/kover/htmlDebug/index.html`).

**On-device tests** (`./gradlew connectedDebugAndroidTest`)
- Smoke tests of the main flows with the accessibility checks enabled (`app/src/androidTest`).

**Store screenshots** (task 2110): the androidTest class `StoreScreenshots` (+ `DemoWorld`) runs the real `MainActivity` on
an invented world from `docs/play/demo` (test assets, never in the app): canned HTTP for `HnApi`, `ReaderApi` and
`PageImageApi` (`androidAppContainer(createPageImageApi = ...)`), Coil's singleton loader replaced by one that serves
the generated pictures and icons, and every other request recorded and failing the test. It only runs with the
instrumentation argument `storeScreenshots=true`, from `scripts/store-screenshots.sh` (see `docs/play/README.md`).

**CI** (`.github/workflows`)
- `ci.yml`: build, lint, ktlint, detekt, JVM tests and screenshot comparison; uploads the debug APK and,
  on a mismatch, the screenshot diffs.
- `ci-coverage.yml`: Kover reports and the coverage check.
- `emulator.yml`: the on-device tests on API 26, 30 and 35 emulators.

## Rules
- `domain/` and `recommender/` (`:shared` commonMain) must not import Android, JVM (`java.*`) or
  data-layer classes; platform code goes in `androidMain` / `iosMain`.
- Every public function with logic gets a unit test. Fixtures live in `app/src/test/resources/`
  (`shared/src/androidHostTest/resources/` for the recommender).
- No API keys in the app. All endpoints are public: `https://hn.algolia.com/api/v1/`,
  `https://r.jina.ai/<url>`, favicons `https://icons.duckduckgo.com/ip3/<domain>.ico`.
- Strings in `res/values/strings*.xml` (one file per area, e.g. `strings_reader.xml`); no hard-coded
  user-visible text in composables.
- Acceptance command before every commit (must pass):
  `./gradlew assembleDebug lintDebug :shared:lintAndroidMain ktlintCheck detekt testDebugUnitTest :shared:testAndroidHostTest koverVerifyDebug verifyRoborazziDebug compileDebugAndroidTestKotlin`
- Commit messages: Conventional Commits with issue number, e.g. `feat: feed screen (#11)`.

## Topics

The contract is [TOPICS_PLAN.md](TOPICS_PLAN.md). Storage and rules are in `shared/`; the screens come on top of them.

- `domain/FeedTopic.kt`: a built-in topic (its `Topic` matcher) or an own one (keywords). `tagTopic` is the tag of a
  headline: the first shown topic in the user's order that matches. `domain/KeywordMatch.kt` matches own keywords.
- `data/TopicSettings.kt`: order, visibility and own topics as one JSON text in the settings DataStore, on
  `AppContainer.topicSettings`. Hiding or deleting the selected topic also forgets the selection
  (`SettingsStore.selectedTopic` answers "" for an id that is not shown).
- `FeedQuery.ownTopic` builds the request for an own topic. `StoryRepository` keeps only matching headlines and asks
  up to 3 pages for a load that would be empty; a load can still come out empty while `page + 1 < nbPages`.
  `PageSnapshots` does not return a page saved with other keywords.
- `data/TopicPreview.kt`: what keywords would bring this week (`AppContainer.topicPreview`).
- `recommender/` keeps the fixed `Topic` list: learning does not change.

