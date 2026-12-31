# Regression suite: critical user journeys

Fourteen journeys through the app on Android and iOS, and ten for Sources (S1 to S10). Run all of them before a
release. Run the five **smoke** journeys (R1 to R5) on every build.

The UI is shared Compose code (`shared/src/commonMain`), so the steps are the same on both platforms
unless a platform note says otherwise.

## How to run

| | Android | iOS |
|---|---|---|
| Build | `./gradlew installDebug` | `cd iosApp && xcodegen`, then run the `iosApp` scheme |
| Fresh install | `adb uninstall com.code7.techupdates` | delete the app, or `xcrun simctl uninstall <udid> com.code7.techupdates` |
| Cold restart | `adb shell am force-stop com.code7.techupdates`, then open | swipe the app away, then open |
| Go offline | airplane mode | device: airplane mode. Simulator: turn off the Mac's network |
| Jump to a screen | not available | launch argument `-screen <route>` (`news`, `foryou`, `library`, `settings`, `story/<id>`, `comments/<id>`) |

- **Phone** means a narrow window. **Tablet/iPad** puts the content in one centred column: at most 840 dp wide,
  720 dp for the reader. A tablet held upright (**Tall**, at least 700 dp wide and 800 dp high, but not Expanded) has
  a 56 dp icon strip (`icon-strip`) instead of the bottom bar, with the four destinations as icons (the label is only
  their accessibility description; same `nav-*` tags), and the screens keep their own wordmark, feed control, topic
  chips and library tabs. A pick on News, For you or Library opens the discussion sheet at the bottom (45 % of the
  window's height, the whole width, not modal: the list above stays usable and ends at its top edge; no sheet and no
  empty state without a pick): tags `discussion-sheet`, `discussion-header`, `discussion-title`,
  `discussion-open-article`, `discussion-share`, `discussion-close`. Smaller windows keep the bottom bar. On its side
  (**Expanded**, 1080x600 dp and up) a 280 dp sidebar replaces it, with the destinations, the feeds, the library lists
  and the topics, and the screens drop their wordmark, feed control, topic chips and library tabs. The test tags stay
  the same, on the sidebar's rows: `nav-*`, `news-tab-*`, `library-tab-*`, `news-topic-*` (`foryou-topic-*` while
  For you is open). A phone on its side is not Expanded. At Expanded size News, For you and Library also have a
  discussion panel at the right (420 dp, 360 dp on windows narrower than about 1140 dp): a tap on a row or its comments
  button shows the story's discussion there instead of opening a screen, and the article opens from the panel's
  "Read article" button (`discussion-open-article`). Panel tags: `discussion-panel`, `discussion-empty`,
  `discussion-header`, `discussion-title`, `discussion-share`, `discussion-close`; the thread keeps `comment-item-<n>`.
- **Online** data is the live Hacker News (Algolia) API, the Jina reader (`r.jina.ai`) and DuckDuckGo
  favicons, plus the feeds of the maker's two blogs, followed on a fresh install. No account or API key. Live titles
  and counts change, so check behaviour, not exact text. The
  reader can be rate limited; a "reader service is busy" note is correct behaviour, not a failed run.
- **Fixtures** for automated runs: `FakeAppRule` (`app/src/androidTest`) and `NavigationTest`
  (`app/src/test`) run the real app on canned HTTP with an in-memory database.

## Running the regression flows

All journeys are [Maestro](https://maestro.mobile.dev) 2.13 flows in `.maestro/` (`r1-...` to `r16-...` and `s1-...`
to `s10-...`), one set for Android and iOS, plus six tablet flows (`tablet-...`). Each flow carries suite tags: R1 to R5 are `smoke` and `full`,
R6 to R16 and S1 to S10 only `full`, the tablet flows `tablet`. They use the live services, so they need a network connection.
The Sources flows (`s1-...` to `s10-...`, `tablet-sources`) are described under [Sources](#sources-s1-to-s10).
R3, R5, R7, R8, R13, `tablet-panel` and `tablet-sheet` count Hacker News rows by their place in Top, so they switch the maker's
blogs off first (`subflows/hn-only.yaml`).
The reader service refuses some sites for a while, so R5 takes stories one after the other until one has text (up to
8) and R8 until one is 2 to 4 minutes long (up to 15). `reader service refused every story` means none had any text:
the service is at fault, or the app no longer loads articles.
On iOS the flows start the app with `-slowMessages true`, which keeps
messages with an Undo button up for a minute: Maestro needs about 10 s to read the screen there, a message normally lasts 4 s.
A full iOS run in CI takes about 11 minutes when every flow passes at once, and much longer when flows fail (times below).

```sh
curl -fsSL https://get.maestro.mobile.dev | bash   # once; installs ~/.maestro/bin/maestro, needs a JDK
```

**Android** (an emulator: the flows switch airplane mode on and off):

```sh
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
~/.maestro/bin/maestro test .maestro/ --include-tags smoke      # R1 to R5
scripts/regression.sh android full                              # R1 to R16 and S1 to S10, one re-run per failure
~/.maestro/bin/maestro test .maestro/r3-save-and-mark-read.yaml  # one journey
```

With more than one device attached, add `--device <serial>` before `test` (to `scripts/regression.sh`, after the suite).

R11 needs the app to be allowed to open the web link (it is not a verified App Link, so Chrome takes it otherwise).
Once per emulator install:
`adb shell pm set-app-links-user-selection --user 0 --package com.code7.techupdates true agent7jacob-7177.github.io`.

**Tablet** (an emulator or device with a wide window; its natural orientation can be landscape, as on `tu_tablet35`):

```sh
scripts/regression.sh android tablet --device <serial>
```

`tablet-tabs` opens every tab, the discussion panel and the reader (through the panel's article button);
`tablet-panel` picks a story and another one (by row and by comments button), checks the selected row, opens the
article from the panel and comes back to it, checks that For you has its own (empty) panel and closes the panel;
`tablet-sheet` runs in the tall window (icon strip, no sheet or empty state before a pick, opening the sheet by row and
by comments button, the marked row, closing it with its button and with Back, "Read article" to the full-screen reader
and back to the same sheet, and turning the tablet with the story picked: the panel shows it and the sheet again
after the turn; `-e TALL=... -e WIDE=...` for a portrait-native tablet);
`tablet-topics` hides a topic and adds one from the sidebar's "Edit": its row is chosen and in sight;
`tablet-rotation` uses `setOrientation` to turn the tablet away from its
natural orientation and back, checks that the selected tab, the list and the open reader survive, and takes a
screenshot in each orientation (in the run's debug output, `artifacts/.../takeScreenshot/`). Maestro's `PORTRAIT`
means the natural orientation, so on a landscape-native tablet it is the wide window.

**Emulator tip:** boot emulators without a snapshot (`-no-snapshot`). Emulators restored from a saved snapshot lost DNS
and the adb connection at random during runs, which fails flows for reasons unrelated to the app.

**iOS** (a simulator on a Mac):

```sh
export JAVA_HOME=$(/usr/libexec/java_home)
(cd iosApp && xcodegen && xcodebuild -project iosApp.xcodeproj -scheme iosApp -configuration Debug \
  -destination "platform=iOS Simulator,name=iPhone 18 Pro" -derivedDataPath ../build/dd CODE_SIGNING_ALLOWED=NO build)
xcrun simctl boot "iPhone 18 Pro"
xcrun simctl install booted build/dd/Build/Products/Debug-iphonesimulator/iosApp.app
~/.maestro/bin/maestro --device booted hierarchy > /dev/null    # first run: starts the XCTest driver
~/.maestro/bin/maestro --device booted test .maestro/
```

If Maestro does not accept `booted`, pass the simulator's UDID (`xcrun simctl list devices booted`).

### scripts/regression.sh

```sh
scripts/regression.sh <android|ios> <smoke|full|tablet> [--device <id>]
```

A full run takes about 10 minutes.

In CI (`regression.yml`, `suite=full`, `platforms=android`, emulators on `ubuntu-latest`) the full Android job took
20.5 minutes: 14 minutes for the phone (12 flows) and 6 minutes for the tablet (4 flows), each with its emulator boot,
and the rest setup, including a 20 s APK build from a warm Gradle cache. Measured 2026-12-28, no re-runs
([run](https://github.com/agent7jacob-7177/tech-updates-android/actions/runs/52371578425)).

On iOS (`platforms=ios`, the Mac runner) the full job took 10.6 minutes: 8.5 minutes for the 12 flows, the rest the
build and the simulator boot. Measured 2026-12-29, all flows passed at once
([run](https://github.com/agent7jacob-7177/tech-updates-android/actions/runs/52453485913)). Runs with failing flows took
much longer: 82 minutes with one re-run
([run](https://github.com/agent7jacob-7177/tech-updates-android/actions/runs/52432329835)) and 106 minutes with two
([run](https://github.com/agent7jacob-7177/tech-updates-android/actions/runs/52388664168)), so the job's
`timeout-minutes` for a full run is 150.

`regression-nightly.yml` runs the full suite on both platforms on `main` at 07:00 UTC (02:00 Eastern in winter) when
`main` changed since its last green run, and every Sunday.

Checks that a device is online (`adb devices` / `xcrun simctl list devices booted`), warms the Maestro driver
up, runs `.maestro` filtered by the suite tag, re-runs each failed flow once on its own, and prints a
flow / first run / re-run / result table (also appended to `$GITHUB_STEP_SUMMARY` when set). `MAESTRO` overrides
the binary; `OUT_DIR` (default `build/regression`) receives `junit.xml`, `rerun-<flow>.xml` and `artifacts/`
(Maestro's logs, screenshots and commands JSON). A flow that fails first and passes on the re-run is **FLAKY**.
Exit codes: 0 when every flow is PASS or FLAKY, 1 when any flow is FAIL, 2 for bad arguments or no device.

What the flows leave to a manual run:

- iOS cannot switch the network off, so R1's error state and R5's offline steps run on Android only. R11 runs on Android only.
- R2 checks that Share covers the reader, not what the sheet offers.
- R4 does not expand a folded reply, and only checks folding when the first comment has replies.
- R6 changes the feed with a topic chip selected but does not check that matches are highlighted in titles; the
  search-with-no-match word is a nonsense string, so the "results" side is only "some rows". On For you it opens and closes search
  and picks a chip but types no query.
- R8 does not check that reaching the end sooner than the 6 to 45 s threshold does nothing, a short pull that does not
  close, or the haptics; it waits 48 s, which covers every length. It turns a Chrome first-run screen away but does not read the original page.
- R9 does not check the "Because you read about" labels, since they depend on live titles.
- R10 does not change the system theme and does not open the About or Contact us links.
- R11 does not run on iOS, and does not check that a `/code7/` link without `#story/<id>` opens the app.
- R12: the scheduled run (`cmd jobscheduler run`, or the iOS launch simulation), the "at most 30, none for read stories
  or self posts" limit, that Wi-Fi-only really skips mobile data, and reading the downloaded stories offline. The flow only
  checks the two switches, their dependency and that they survive a restart.
- Tablet: that the column is at most 840 dp (720 dp for the reader) is left to the `tablet_*` goldens; the iPad share popover is manual.
- Haptics, system Back on every screen and swipes at the screen edges.

**Test ids.** `Modifier.testTag` in `shared/` is the resource id on Android and the accessibility identifier
on iOS, matched with `id:`. Names are kebab-case and start with the screen: `news-item-0` (rows also have
`-save` and `-comments`), `nav-library`, `reader-share`, `comment-item-0`, `settings-reset`. Match a
story's title by text, not through the row's id: Android puts the row description on a child node.

## Summary

| ID | Journey | Smoke | Network | Automated today (Maestro flow, see below) |
|---|---|---|---|---|
| R1 | Launch and browse the news feeds | yes | online | flow (Android, iOS); error state Android only |
| R2 | Read an article and come back | yes | online | flow; share sheet contents manual |
| R3 | Save and mark read from the feed | yes | online to load | flow |
| R4 | Read the discussion | yes | online | flow |
| R5 | Use the app offline | yes | online, then offline | flow (offline steps Android only) |
| R6 | Search and filter by topic | | online | flow |
| R7 | Manage the library | | offline is enough once seeded | flow |
| R8 | Finish an article | | online or cached | flow (thresholds and haptics manual) |
| R9 | For you: teach, rank, reset | | online | flow |
| R10 | Settings persist and apply | | offline is enough | flow (system theme and links manual) |
| R11 | Open a web reader link | | online | flow, Android only |
| R12 | Background download, then read offline | | both | switches only; scheduled run manual |
| R13 | Swipe between articles | | online | flow (iOS edge swipe manual) |
| R14 | Sound and vibration switches | | offline is enough | flow (sound and touch manual) |
| R15 | Topics: hide, order and reset | | online to load | flow (screen reader manual) |
| R16 | A topic of one's own | | online | flow |

## Journeys

Test names are `Class.method` (`Class.*` means the whole class). "Screenshot" names are goldens in
`app/src/test/screenshots`; most have `_light` and `_dark` variants.

### R1. Launch and browse the news feeds (smoke)

**Data:** online. Fresh install. Check the error state with a second fresh install while offline.

**Steps**
1. Open the app.
2. Select **Latest**, then **This week**, then **Top**.
3. Scroll to the bottom of Top.
4. Pull down to refresh.
5. Open **For you**, **Library** and **Settings**, then go back to **News**.
6. Error state: fresh install, go offline, open the app. Go online and tap **Retry**.

**Expected**
- Skeleton rows, then stories: Hacker News ones with title, source, points and comment count, the maker's blog posts
  among them under their blog's name. The "Sites" chip is the first chip. Rank numbers only while Hacker News alone is
  listed. No crash.
- Each tab shows its own list. The next page loads at the bottom without duplicate stories.
- Refresh keeps the current rows visible while it loads.
- News keeps the selected feed when you come back to it, and after a cold restart.
- Offline with nothing saved: "Couldn't load the news" and **Retry**, which loads the feed once online.

**Platforms:** Android system Back from another tab returns to News. iOS has no system Back button, and
the content must stay clear of the notch and home indicator.
**Tablet/iPad:** centred column in portrait and landscape; rotate and check the tab and list survive.

**Covered by**
- `ScreenSmokeTests.launch_showsNewsFeed`, `.launch_offline_showsErrorState`, `.bottomBar_opensSettings` (Android emulator)
- `NavigationTest.bottomBar_hasFourTabsInOrder_andOpensEach`, `.tabState_isRestoredPerTab`
- `FeedScreenTest.tabs_switchFeeds`, `.error_retryReloads`; `FeedViewModelTest.loadMore_appendsNextPage_dedupesAndTracksPages`
- Screenshots `feed_list`, `feed_loading`, `feed_error`, `tablet_portrait_feed`, `tablet_landscape_feed`
- iOS: `scripts/ios-screenshots.sh` checks that the main screens launch and stay running

### R2. Read an article and come back (smoke)

**Data:** online. A story that links to an article, and an Ask HN post (no link).

**Steps**
1. On News, tap a story with a link.
2. Scroll part of the way. Tap **Share**, then dismiss the sheet.
3. Tap the back arrow.
4. Tap an Ask HN story, then go back.

**Expected**
- Full-screen reader without the bottom bar: title, byline, article text, a progress bar that follows
  scrolling, and a dock with **Save**, the comment count and the article's site.
- Share offers the title and the link.
- Back returns to the same feed and list position. The story stays unread and in the list.
- The Ask HN post shows its own text, and the main dock button opens the discussion.
- If the reader copy fails, a note says why and the original can still be opened.

**Platforms:** Android: also use system Back; Share opens the Android chooser. iOS: use the back arrow;
Share opens the system share sheet.
**Tablet/iPad:** text column at most 720 dp. On iPad the share sheet is a popover in the middle of the
screen; it must appear and not crash.

**Covered by**
- `ScreenSmokeTests.openFirstStory_showsReader_andBackReturnsToNews`; `NavigationTest.cardTap_opensReader_andBackReturnsToNews`
- `ReaderScreenTest.article_rendersHeadlineAndText`, `.articleFailure_offersOpenInBrowser`; `ReaderDockTest.*`
- `ReaderViewModelTest.askHn_withoutUrl_showsStoryTextWithoutFetching`
- Screenshots `reader_article`, `reader_note`, `tablet_portrait_reader`, `tablet_landscape_reader`
- Not covered: share sheet on either platform

### R3. Save and mark read from the feed (smoke)

**Data:** online to load the feed. Empty library.

**Steps**
1. Swipe a story **right**. Tap **Undo**. Swipe it right again.
2. Swipe a second story **left**. Tap **Undo**. Swipe it left again.
3. Tap the bookmark on a third story.
4. Open **Library** and look at **Read later** and **Read**.
5. Cold restart and check News and Library again.

**Expected**
- Right swipe saves ("Saved to Read later") and the row stays, bookmarked. Undo removes the bookmark.
- Left swipe removes the row ("Marked as read"). Undo puts it back in the same place.
- Read later holds stories one and three, Read holds story two, and the tab badges match.
- After the restart the lists are unchanged and the read story is still hidden from News.

**Platforms:** same. Check the swipe does not fight the system back gesture at the screen edges
(Android gesture navigation, iOS).
**Tablet/iPad:** the swipe works across the centred column, not the full window.

**Covered by**
- `FeedScreenTest.swipeRight_saves_andUndoReverts`, `.swipeLeft_marksRead_andUndoBringsTheRowBackInPlace`, `.bookmark_toggles_andUndoReverts`
- `SwipeActionsTest.*`; `LibraryRepositoryTest.toggleLater_flipsStateAndSaveSignal`, `.markRead_movesOutOfLaterAndRecordsRead`
- Screenshot `feed_swipe`
- Not covered: persistence across a real process restart

### R4. Read the discussion (smoke)

**Data:** online. A story with nested replies, and one with no comments (usually found in Latest).

**Steps**
1. On News, tap the comment count of a busy story.
2. Expand a folded reply, then collapse a top-level comment.
3. Tap the story header. In the reader, tap the comment count, then tap the header again.
4. Go back to News. Open the discussion of a story with no comments.

**Expected**
- Story header, comment count and thread. Deeper replies with children start folded. The story author's
  comments are marked.
- Collapsing hides the whole subtree and shows how many replies are hidden.
- From a feed discussion the header opens the reader. From a discussion opened in the reader it goes
  back to that reader, without stacking another one.
- No comments: "No comments yet." and a link to Hacker News.

**Platforms:** links open in a Custom Tab on Android and an in-app Safari view on iOS.
**Tablet/iPad:** one centred column; indentation stays readable. At Expanded size (a tablet on its side) there is no
full-screen discussion from a list: a tap on a row or its comments button fills the panel at the right with the same
thread, folding and report/hide/block, the picked row is marked, "Read article" in the panel opens the reader (and
back returns to the same panel, list position and folded threads), the close button, Android Back and Escape return
to the empty panel, and each of News, For you and Library keeps its own story. Turning to the phone layout and back
keeps the story. In the tall window (a tablet held upright) the same happens in the sheet at the bottom: no sheet and
no empty state without a pick, the picked row marked and scrolled clear of the sheet, "Read article" ("Read post" for
a story without a link) to the reader and back to the same sheet, the close button and Back close it, and the pick
is in the panel after turning the tablet and back in the sheet after turning it again.

**Covered by**
- `DiscussionPanelTest.*`, `TallShellTest.*`, `EscapeClosesPanelTest.*`, `PanelWidthTest.*`, `StoryRowNarrowListTest.*`; flows `tablet-panel`, `tablet-sheet`, `tablet-tabs`
- Screenshots `tablet_portrait_sheet_{news,library}[_dark]`, `tablet_ipad_mini_portrait_sheet_news[_dark]`
- Screenshots `tablet_landscape_panel_{empty,thread,for_you,library}[_dark]`, `tablet_ipad_mini_panel_*[_dark]`
- `CommentsScreenTest.nestedComments_render_andDeepRepliesExpand`, `.tappingComment_collapsesSubtree_withReplyCount`, `.noComments_showsEmptyText`, `.opBadge_isShownOnlyOnTheStoryAuthorsComments`
- `OpenReaderFromCommentsTest.*`; `CommentThreadTest`
- Screenshots `comments`, `comments_deep`, `comments_empty`, `tablet_portrait_comments`, `tablet_landscape_comments`
- Not covered: no emulator or end-to-end test opens a discussion from a story

### R5. Use the app offline (smoke)

**Data:** online first, then offline.

**Steps**
1. Online: load Top. Open article A, scroll a little, go back. Save story B without opening it.
2. Go offline and cold restart.
3. On News, open article A and go back. Open its discussion.
4. In Library, open story B.
5. Switch to a topic chip that was never loaded.
6. Go online and pull to refresh (or tap **Retry**).

**Expected**
- News shows the saved Top stories under "Offline: showing saved stories from …".
- Article A opens in full from the cache.
- The discussion shows "Couldn't load comments" with **Retry**. Discussions are not stored.
- Story B opens with its title. Its text appears only if it was downloaded (see R12); otherwise the
  reader shows the fetch-failed note.
- The unloaded topic shows "Couldn't load the news", not a crash or an endless skeleton.
- Back online, the banner disappears and fresh stories load.

**Platforms:** same behaviour. **Tablet/iPad:** the banner sits in the centred column.

**Covered by**
- `PageSnapshotsTest.repository_opensFromTheSavedCopyWhenOffline`; `ArticleRepositoryTest.article_writesCache_thenServesItOffline`
- `FeedScreenTest.offlinePage_showsBannerAboveSavedStories`; `IosPlatformTest.pageSnapshots_roundTripOnTheFileSystem`
- Screenshots `feed_empty_offline` (banner), `comments_error`
- Not covered: the whole journey on a device, including the cold restart

### R6. Search and filter by topic

**Data:** online. A search word with results (for example `linux`) and one with none.

**Steps**
1. Pick a topic chip, for example **AI**.
2. Open search and type the word. Change feed after closing, with the chip still selected.
3. Clear the field, type a nonsense word, then close search.
4. On For you, search and pick a chip.
5. Cold restart.

**Expected**
- The list and the count line follow the topic and the query. Matches are highlighted in titles.
- No results shows the empty state. Closing search restores the unfiltered list.
- For you filters its own picks and keeps its own topic and query, separate from News.
- News remembers its feed and topic after the restart.

**Platforms:** Android system Back closes search. On iOS use the close arrow.
**Tablet/iPad:** the search bar and chips align with the column.

**Covered by**
- `FeedScreenTest.search_replacesTheTopBar_andBackArrowClosesAndClears`, `.topicChip_selectsTopicAndReloads`, `.search_highlightsMatchesInTitles`
- `FeedCountLineTest.*`; `FeedViewModelTest.search_isDebounced400ms_trimmed_andDisablesFeatured`
- `ForYouScreenTest.search_filtersThePicks_andClosingRestoresThem`; `NavigationTest.tabState_isRestoredPerTab`
- Screenshot `feed_search`

### R7. Manage the library

**Data:** at least two stories in Read later and two in Read (seed with R3). Works offline.

**Steps**
1. In Read later, swipe one story **right**, then **Undo**.
2. Swipe one **left**, then **Undo**.
3. In Read, swipe one **left**, then **Undo**. Try swiping right.
4. In Read, tap **Clear all**, cancel, then tap it again, confirm and **Undo**.
5. Empty both tabs.

**Expected**
- Read later: right marks read (moves to Read), left removes. Note this differs from the feed.
- Read: left removes; right does nothing.
- Clear all asks first, and Undo restores the history.
- Every change updates the badges, and Undo restores the original order. Each tab has its own empty state.

**Platforms:** same. **Tablet/iPad:** centred tabs and list.

**Covered by**
- `LibraryScreenTest.*`; `LibraryViewModelTest.*`; `LibraryRepositoryTest.clearRead_thenRestore`
- Screenshots `library_list`, `library_empty`, `tablet_portrait_library`, `tablet_landscape_library`

### R8. Finish an article

**Data:** a long article, online or already cached.

**Steps**
1. Open it, wait longer than the reading threshold (6 to 45 s by length), scroll to the end.
2. Tap **Undo**.
3. Pull up past the end and let go.
4. Open another story and pull down past the top and let go.
5. Open another and tap the site button, then return to the app.

**Expected**
- Reaching the end after the threshold shows "Finished. Moved to Read". Reaching it sooner does nothing.
- Pulling past the end marks read and closes; the list shows "Marked as read" with Undo.
- A short pull, or a fling that merely hits the end, does not close.
- An article whose text could not be fetched is not marked read or closed by scrolling.
- Pulling down at the top closes without marking read.
- The site button opens the original and counts the story as read.

**Platforms:** check both pulls on real devices. iOS overscroll behaves differently from Android's.
Haptics need a real phone. TalkBack and VoiceOver should offer the close actions.
**Tablet/iPad:** a long window may show the whole article without scrolling; the pulls must still work.

**Covered by**
- `ReaderScreenTest.pullPastEnd_marksReadAndCloses`, `.shortPull_showsAffordanceButDoesNotClose`, `.accessibilityAction_marksReadAndCloses`
- `ReaderTopPullTest.*`; `ReaderViewModelTest.reachingEndAfterDelay_marksReadAutomatically`, `.continueOnSite_marksReadImmediately_andUndoRestores`
- Screenshot `reader_end_pull`
- Not covered: iOS gestures

### R9. For you: teach, rank, reset

**Data:** online. Fresh install, or reset learning first.

**Steps**
1. Open **For you**.
2. Open or save three different stories.
3. Go to another tab and back.
4. Swipe a pick right and another left, using Undo once.
5. Reset learning from the panel and cancel, then confirm. Check Library.

**Expected**
- Cold start: "Teach this feed what you like", progress 0 of 3, popular stories.
- After three stories: "Ranking is on", learned interests, and "Because you read about …" on some picks.
- The list does not reorder while you read it. It reranks on re-entering the tab or pull to refresh.
- Reset returns to the cold start. Read later and Read are unchanged.
- Offline: an error with Retry (picks are not stored).

**Platforms:** same. **Tablet/iPad:** panel and rows stay in the column.

**Covered by**
- `ForYouViewModelTest.*`; `ForYouScreenTest.*`; `ForYouListTest.*`
- `NavigationTest.forYou_opensReader_backReturnsToIt_andEnteringTheTabCountsTheOpen`; `ScreenSmokeTests.forYouTab_showsColdStartPanel`
- `RecommenderParityTest`; screenshots `for_you_learning`, `for_you_insights`, `tablet_portrait_for_you`, `tablet_landscape_for_you`

### R10. Settings persist and apply

**Data:** none (works offline).

**Steps**
1. Set the theme to **Dark**, then **Light**, then **System** and change the system theme.
2. Set density to **Compact** and look at News.
3. Android 12+: turn **Dynamic colour** on.
4. Turn background downloads off. Then turn them back on, with "Also on mobile data".
5. Cold restart. Check the version in the About section and open its links.
6. Tap **Contact us** in the top bar. Tap **Email**, then **Support page**.

**Expected**
- Theme, system bar icons and density apply at once. Compact titles take one line.
- "Also on mobile data" is disabled while background downloads are off.
- All choices survive the restart, and launch does not flash the wrong theme.
- **Contact us** scrolls to its section, which shows `support@agent7jacob.com` as text. Email opens the mail app with
  that address (nothing happens without one); Support page opens `https://agent7jacob.com/support/`.

**Platforms:** dynamic colour is enabled on Android 12+, disabled below it, and hidden on iOS.
**Tablet/iPad:** cards in a centred column.

**Covered by**
- `SettingsScreenTest.*`; `SettingsViewModelTest.*`; `SettingsStoreTest`; `IosPlatformTest.settings_dataStore_persistsTheFeed`
- `BackgroundFetchSchedulerTest.sync_appliesTheSettingsNowAndOnEveryChange`
- Screenshots `settings`, `settings_compact`, `settings_no_dynamic_color`, `settings_contact`, `tablet_portrait_settings`, `tablet_landscape_settings`

### R11. Open a web reader link

**Data:** online. A real story id.

**Steps (Android)**
1. With the app closed, run:
   `adb shell "am start -a android.intent.action.VIEW -c android.intent.category.BROWSABLE -d 'https://agent7jacob-7177.github.io/code7/#story/<id>' com.code7.techupdates"`
2. Tap back.
3. With the app open on another tab, run it again.

**Expected**
- The reader opens that story, both cold and warm. Back goes to News, not out of the app.
- A `/code7/` link without `#story/<id>` just opens the app.

**Platforms**
- Android: the link is not a verified App Link, so a tapped link opens the app only if the user enables
  it in system settings.
- iOS: **web links do not open the app today.** `iOSApp.swift` handles `onOpenURL`, but the project
  declares no URL scheme and no associated domain. Check only the `-screen story/<id>` launch argument.

**Tablet/iPad:** same as R2.

**Covered by**
- `NavigationTest.deepLink_opensReader_andBackGoesToNews`, `.deepLink_whileRunning_opensReader`, `.deepLink_fromForYou_opensReader_andBackGoesToNews`
- `DeepLinkTest`; `ScreenRouteTest` (iOS launch argument)

### R12. Background download, then read offline

**Data:** online on Wi-Fi, then offline. Fresh install.

**Steps**
1. Open the app online with background downloads on, then leave it.
2. Force a run. Android: find the job id with `adb shell dumpsys jobscheduler | grep techupdates`, then
   `adb shell cmd jobscheduler run -f com.code7.techupdates <id>`. iOS: on a device under the Xcode
   debugger, simulate the launch of `com.code7.techupdates.prefetch`, or leave it overnight.
3. Go offline, cold restart, and open several top stories you have not opened before.
4. Turn downloads off and confirm no job remains.

**Expected**
- Downloaded stories open with their text while offline.
- At most 30 articles per run, none for read stories or self posts.
- Without "Also on mobile data", nothing downloads on mobile data.

**Platforms:** Android runs about every 3 h (later in Doze) and not on low battery. iOS chooses the time
itself and skips runs in Low Power Mode. **Tablet/iPad:** same; on a Wi-Fi-only device the mobile data
switch has no effect.

**Covered by**
- `ArticlePrefetcherTest.*`; `PrefetchWorkerTest.*`; `BackgroundFetchSchedulerTest.*`
- Not covered: a real scheduled run on either platform; the iOS scheduler has no tests

### R13. Swipe between articles

**Data:** online. Fresh install, the maker's blogs off (`subflows/hn-only.yaml`).

**Steps**
1. Open the first story, save it, swipe left, save the second, swipe right, and swipe right again.
2. Swipe left and go back. In Library, open the first saved story, swipe left, and swipe left again.
3. By hand on an iPhone: on an article you swiped to, swipe in from the left edge of the screen.

**Expected**
- Left opens the next article of the list, right the one before; the first and the last spring back.
- Save acts on the article in view. An article opened from a web link does not swipe (R11).
- The swipe from the edge goes back to the list, not to the article before.

**Covered by**
- `r13-swipe-articles`; `r11-web-link`
- Not covered: the iOS edge swipe. iOS does not take Maestro's touches for edge swipes, on the simulator either

### R14. Sound and vibration switches

**Steps**
1. In Settings, switch Sounds off, restart the app and look again.
2. By hand on a phone: change tabs, save, open and swipe articles, with the phone normal, on silent and with music on.

**Expected**
- Both switches are on at first and keep what you chose. No Vibration switch on an iPad.
- One short sound and a light tap per action, no sound on silent, and the music goes on.

**Covered by**
- `r14-sound-settings`; `TouchFeedbackPlayerTest.*`
- Not covered: what is heard and felt

### R15. Topics: hide, order and reset

**Steps**
1. Settings > Topics: hide AI, move Security up from its menu, drag AI further down by its handle.
2. Look at the chips in News, restart the app, look again.
3. Reset: Cancel, then again and Reset.

**Expected**
- The chips follow at once and after the restart: no AI, Security before ML.
- Cancel changes nothing; Reset shows all topics in their first order.

**Covered by**
- `r15-topics`; `TopicsScreenTest`, `TopicSettingsTest`
- Not covered: Move up and Move down with TalkBack and VoiceOver

### R16. A topic of one's own

**Steps**
1. Edit at the end of the chips in News, Add a topic: "Linux" with the keywords linux and kernel. Wait for the count.
2. Choose it in For you too. Restart the app.
3. Edit it: the name Security is refused, Penguins is taken. Delete it while News has it chosen.

**Expected**
- After adding, News lists its stories and its chip is chosen and wholly in sight, also after the restart.
- For you lists stories for it. After deleting, News is back on All.
- With the keyboard open, the button at the end of the form can be reached by scrolling.

**Covered by**
- `r16-own-topic`; `tablet-topics` for the sidebar of a tablet; `EditTopicViewModelTest`, `TopicsUiTest`

## Sources (S1 to S10)

docs/SOURCES_V2_PLAN.md (and docs/SOURCES_PLAN.md where it says nothing else). All are tagged `full`; `tablet-sources`
is tagged `tablet`. Most switch Hacker News and the maker's blogs off, so that the test feed is in sight.

| Flow | What it checks |
|---|---|
| `s1-switch-sites` | No My sites tab; the test feed alone in Top; with nothing on, "No sites to show" and its button to Sources; the site and Hacker News on again, mixed in Top |
| `s2-read-site-story` | A site's story opens in the reader without a comments button; offline after a cold restart from News and Library (Android); "Continue on" marks it read |
| `s3-add-rename-remove` | Add a website, rename it (rows), remove it |
| `s4-no-feed` | "No feed found" for `example.com`, with nothing to add |
| `s5-hide-site` | Press and hold, hide a site (live), Show it again in Sources |
| `s6-remove-restore-hn` | Remove Hacker News: not in Top, Latest, This week or For you after a cold restart; the saved story keeps its discussion; add it again |
| `s7-refused-site` | A feed whose pages the check counts as refused ("Add anyway", "Opens on its own site"), and The Verge: both open in the browser |
| `s8-site-filter` | The "Sites" filter: one site, Hacker News alone, all; the pick holds across the tabs |
| `s9-for-you-site` | A site's stories among the For you picks, before and after it has learned from three of them |
| `s10-maker-blogs` | The newest post of each of the maker's blogs opens in the reader with its whole text (live) |
| `tablet-sources` | The story menu and hiding in the wide window; the panel keeps its story under the "Sites" filter; a site's story opens full screen and clears the panel |

- The websites the flows add are `.maestro/feed/feed.xml` and `refused.xml`, read over https from this repository: the
  app takes no other addresses, so there is no local server. Their entries have no dates, so they count as new on the
  day they are added. `subflows/add-feed.yaml` and `s7-refused-site.yaml` pin the commit that wrote them (`refused.xml`
  pins `empty.txt` the same way); `-e FEED_URL=...` and `-e REFUSED_URL=...` read other copies. A feed's home page must
  not be that of a followed site, or the app says it is already there.
- The refusal is a page of ours with almost no text. The sites the plan measured as refused are not stable: on
  2026-12-25 TechCrunch and Wired loaded and Tom's Hardware was blocked for a few minutes.
- Android: the "Sites" sheet is a window of its own, where test ids (`news-source-<id>`) do not reach Maestro, so
  `subflows/pick-site.yaml` picks by the row's name.
- Android: the flows close the in-app browser with its own button; Back did not always leave it.
- `scripts/regression.sh android` switches Chrome's first-run page off before the run (emulators only).
- A second refresh sending `If-None-Match`, and a 304 keeping the stories, is not a flow: the app refreshes at
  most every 30 minutes. `ConditionalRefreshOkHttpTest` and `ConditionalRefreshDarwinTest` run the real engines
  against a server in the test process.
- **iOS, closing the in-app browser:** `s2-read-site-story` and `s7-refused-site` tap the tabs after closing it. With
  Safari's default transition the app reported its accessibility frames about 100 pt too far left afterwards (VoiceOver
  hit the wrong tab), so `PlatformActions.ios.kt` presents the browser over the app instead. Keep it that way.
- **iOS:** iOS drops a tap made while a page is still moving, so keep `waitForAnimationToEnd` between a scroll and the
  next tap. One wait can return while a list still creeps to a stop, so `s9-for-you-site` has two.
- For you keeps its place in the list when you come back to it, so `s9-for-you-site` scrolls up to "Ranking is on".

**Upgrade check** (Android emulator): build the old and the new branch on one machine, then
`scripts/upgrade-check.sh old.apk new.apk --device <serial>`, once with `main` (database 4) and once with the last
version 5 build (the parent of commit 8368236) as the old one. It uninstalls the app, saves, reads and teaches with the
old build (`scripts/upgrade/seed.yaml`; on a version 5 build also a hidden site, Hacker News off, LWN on and the test
feed, `seed-sources.yaml`), installs the new one over it, and compares Read later, Read, the learning tables and, from
version 5, the stored sources and hidden sites row by row. The maker's blogs must be followed and on afterwards. iOS
has no script: run the two flows by hand around `xcrun simctl install`, giving `verify.yaml` the saved and read titles
as `-e LATER=... -e READ=...`.

### Sources v2 run, 2026-12-25 (task 2622)

Android: branch `sources-t2622` with `sources` at 2d7be6e, debug build, emulators on Linux (API 35 phone `tu_api35`,
tablet `tu_tablet35`). iOS, 2026-12-26: `sources` at d8727f6 (the same code after the merge), debug build, simulators
iPhone 18 Pro and iPad Pro 11-inch (M5).

| What | Android | iOS |
|---|---|---|
| R1 to R12, phone | 12 of 12 passed | 11 of 11 passed; R11 and the offline steps are Android only |
| S1 to S10, phone | 10 of 10 passed | 9 of 10 passed, S9 after a flow fix (below) |
| Tablet flows | 5 of 5 passed | 5 of 5 passed |
| Upgrade from `main` (database 4 to 6) | passed | passed, on the iPhone |
| Upgrade from version 5 (5 to 6) | passed | passed, on the iPhone |

S9 failed twice on the iPhone, both times because of the flow: "Ranking is on" was above the visible part of the list,
and a tap right after a scroll only stopped the list. The corrected flow then passed 5 times in a row on the iPhone and
twice on the Android phone, on the same builds.

## Automation gaps

What "smoke on every build" still needs.

1. **CI:** the Maestro flows cover R1 to R12 and the tablet checks (see above), and `regression-nightly.yml` runs them on `main`.
2. **Triggers:** `emulator.yml` runs on pull requests only when `app/**` or that workflow changes. A
   change in `shared/**`, where the UI lives, gets no emulator run until it reaches `main`.
3. **iOS:** the UI, ViewModel and screenshot tests in `app/src/test` run on Android only. iOS CI runs the
   shared module tests and checks that screens launch.

Until these close, run the flows by hand for each build (R5's offline steps on iOS manually), and add a
tablet and an iPad before a release.

### First iOS run, 2026-12-17

Smoke flows R1-R5 on an iPhone 18 Pro simulator (iOS 27.3), Debug build of main at 1723fec. First run (task 948):
R2, R3 and R5 failed. Follow-ups 1569 (app fix) and 1570 (R3 flow fix) made each failing flow pass twice on
the same simulator, each on its own branch. A full R1-R5 run of main at 3a3370c (both fixes, `scripts/regression.sh ios smoke`, task 1612)
then passed twice with every flow PASS on the first try; the table shows the current state.

| Flow | Result | Notes |
|---|---|---|
| R1 | Pass (both runs) | |
| R2 | Pass (both runs, 2026-12-17, task 1569) | Was: tapping a story title opened the Discussion. Cause: the comments button's 48dp touch target overlaps the title's last line; fixed on iOS only (below). |
| R3 | Pass (both runs, 2026-12-17, task 1570) | Fixed in the flow: the 4 s Undo snackbar is gone before Maestro can read the screen on iOS (below). |
| R4 | Pass after a flow fix | |
| R5 | Pass (both runs, 2026-12-17, task 1569) | Offline steps skipped by the flow on iOS; the title tap now opens the reader. |

Flow fixes (all of them only loosen a selector or act inside an iOS-only branch):
- On iOS a feed row reads `title · domain · N points · N comments, 06, domain, AI, title`. Maestro regexes match the whole
  text, so `... comments` never matched. R2, R3 and R5 now end the pattern with `comments(, .*)?`. Android text has no tail, so it matches as before.
- R4 taps `0 comments(, 0)?` instead of `0 comments`; iOS reads `0 comments, 0`. Android still matches exactly `0 comments`.
- R2's share sheet on iOS 27 has no "Close" button, only a "dismiss popup" region. The iOS branch now accepts either.

The earlier lead (rows without a `· domain ·` part) was wrong: self posts show `news.ycombinator.com`.

App bugs and open items on iOS:
- Story row tap (fixed 2026-12-17, task 1569): a tap at 35%, 50% of `news-item-0` landed in the comments button's 48dp touch
  target ([94,242][142,290] in a row [0,211][402,291]), which reaches up over the title. `StoryRow` now raises the title above it on iOS (`opensStory`); Android's hit testing is unchanged.
- R3 (task 1570, 2026-12-17): not an app bug. The Undo snackbar is shown on iOS and lasts the usual 4 s (checked with screenshots taken
  during the run). But on iOS every Maestro command that reads the screen takes about 10 s (a `viewHierarchy` call), and `tapOn`
  reads it before tapping, so `tapOn: "Undo"` found the snackbar in a snapshot and tapped about 12 s after the swipe, when
  the snackbar was gone and the tap landed on the row below: that is the "swipe opens the reader". The swipe itself was read correctly.
  Fix, in the flow only: on iOS the snackbar is tapped with a zero-length `swipe` by position (the swipe command does not read the screen first) and
  its text is not asserted; the bookmark label is checked instead. Android steps are unchanged, in `when: platform: Android`.
  Feed row tap handling untouched.

Stays Android-only: R5's offline steps (iOS cannot switch the network off from Maestro).
