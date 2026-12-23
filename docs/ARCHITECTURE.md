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
                 ReaderHero.kt; `domain/HeroImageDedupe.kt` drops the article's own copy of it)
ui/common/       message states, browser helper
ui/AppRoot.kt, ui/Routes.kt                         navigation
```

## Data layer
- Repositories in `data/` wrap the remote APIs and the Room DAOs; ViewModels see them through small
  interfaces (`StoryLookup`, `ReaderLibrary`, `ArticleSource`, `LearnerStore`) so tests can use fakes.
- Room database `AppDatabase` (`tech-updates.db`): library (`read_later`, `read_history`), the For you
  model's data (`learner_events`, `impressions`), the article cache (`article_cache`) and the preview picture
  lookups (`article_images`). Schemas are
  exported to `shared/schemas`; each version bump adds a migration (version 2 adds `article_cache` with an
  auto-migration, version 4 adds `article_images`) and a case in `data/local/MigrationTest.kt`, which builds the old version from its
  exported JSON and opens it with the current database.
- **Article cache** (`ArticleCache`, `ArticleRepository`): reader copies from the Jina reader are kept in
  `article_cache` (URL, Markdown, fetch time, size), so a story opens without waiting for the network.
  - `ArticleRepository.article(url)` reads the cache first and serves an entry younger than 7 days;
    otherwise it fetches (through `ReaderApi`, which keeps its own 20-article in-memory LRU) and stores
    a successful result. Failures are never cached.
  - Limits are in `ArticleCachePolicy`: 7 days, 300 articles, 20 MB of Markdown. Every write deletes
    expired entries and then the oldest ones beyond either cap.
  - Database errors count as a cache miss; the cache never breaks the reader.
  - `cached(url)` (no network) lets `ReaderViewModel` show a cached article together with the story, with
    no Loading state. `isCached(url)` and `prefetch(url)` are used by the background prefetch (#332).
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
  and This week feeds (also refreshing their saved copies), then downloads the reader copy of the top 30
  Top stories (`PrefetchPolicy.TOP_STORIES`) into the article cache, skipping self posts, stories already
  read and articles already cached. It ends with `ArticleCache.cleanup()`.
- Pacing for the free, keyless Jina reader: one request at a time with 1.5 s between requests
  (`PrefetchPolicy.PAUSE_MILLIS`). An HTTP 429 stops the run at once: the worker returns `Result.retry()`
  (exponential backoff from 15 min, at most 3 retries) when the next backoff is at least the response's
  `Retry-After`; otherwise it waits for the next regular run. Three network or server failures in a row
  also end the run. Nothing else retries, so errors never loop.
- **Battery and data:** at most 3 feed requests and 30 article requests every 3 hours, usually far fewer
  because cached and read stories are skipped; an article is typically tens of KB of Markdown, so a run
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
- The discussion's story header goes back to the reader it came from, or opens a reader when it was
  opened from a list (`openReaderFromComments`).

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
