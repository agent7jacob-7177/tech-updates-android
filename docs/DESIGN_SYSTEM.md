# Design system (2026 redesign)

The visual spec is `docs/design/redesign/main.html` (open it in a browser; `?only=N` shows screen N, 0-based).
`tech_updates_board.jpg` is the same thing as one image and `tech_updates_flow.mp4` shows the motion.
The markup and CSS in `main.html` are the source for layout, sizes, colours and timings. This file maps them to code.

Direction: dark-first, monospace metadata so numbers line up, one story row used on every list.

## Decisions (approved by Jacob)

1. **For you is its own bottom tab** (News / For you / Library / Settings). Settings is a top-level tab too.
2. **The feed has swipe actions**: right = Read later, left = Mark read, each with Undo.
3. **Density setting**: Comfortable (default) / Compact.
4. **Brand colours by default**: dynamic colour is off by default; the switch stays in Settings.
5. **Bundled fonts**: Inter (UI) and JetBrains Mono (metadata, code), both OFL, as variable fonts in `res/font`.

## Tokens

### Colour

All colours live in `ui/theme/Color.kt`, `Theme.kt` and `ExtraColors.kt`. **Screens never use hex values**; they read
`MaterialTheme.colorScheme` or the `ColorScheme` extensions below. Every Material role is set explicitly so nothing
falls back to baseline purple.

| CSS var | Dark | Light | Material role |
|---|---|---|---|
| `--bg` | `#0B0D12` | `#F8FAFC` | `background`, `surface` |
| `--sf` | `#12151C` | `#FFFFFF` | `surfaceContainerLow` (cards, bottom bar) |
| `--sf2` | `#191D27` | `#F1F5F9` | `surfaceContainer`, `surfaceContainerHigh` (segmented track, chips, code) |
| `--ln` | `#232836` | `#E2E8F0` | `outlineVariant` (dividers, borders) |
| `--tx` | `#E8EAF0` | `#0F172A` | `onSurface`, `onBackground` |
| `--mu` | `#9BA3B7` | `#55627A` | `onSurfaceVariant` (metadata) |
| `--ft` | `#737B91` | `#7A879C` | `outline` (rank, author; decorative or large only) |
| `--br` | `#8B85FF` | `#4F46E5` | `primary` |
| `--brc` | `#1E1A6B` | `#E0E7FF` | `primaryContainer` |
| `--onbr` | `#020617` | `#F8FAFC` | `onPrimary` |
| `--hot` | `#FB923C` | `#C2410C` | `ColorScheme.hot` (exists) |
| `--r1..r6` | existing `RailsDark` | existing `RailsLight` | `ColorScheme.commentRail(level)` (exists) |

New extensions in `ExtraColors.kt`:

- `ColorScheme.topicColor(topic: Topic): Color` - AI = rail 1, ML = rail 5, Security = rail 4, Programming = rail 2,
  Hardware = rail 3, Space = rail 6, Startups = `hot`; any other topic = `primary`.
- `ColorScheme.saveAction` (indigo `#4F46E5` in both themes) and `ColorScheme.readAction` (teal `#0F766E`) for swipe
  backgrounds; their content colour is white.

Text contrast must stay at or above 4.5:1 (the accessibility checks in the emulator tests enforce it).

### Type

`ui/theme/Type.kt` defines two families from the bundled variable fonts (`R.font.inter`, `R.font.jetbrains_mono`,
weights via `FontVariation.Settings(FontVariation.weight(n))`):

- `InterFamily` - every Material text style.
- `MonoFamily` - exposed as `Typography.meta` (11sp/500), `Typography.metaStrong` (11sp/600) and
  `Typography.code` (12.5sp/500) extension properties.

Key sizes: story title 15sp/600 (line height 1.32), reader title 24sp/800, reader body 15.5sp/400 (line height 1.62),
comment body 13.5sp, section label 10.5sp mono uppercase with 1sp letter spacing.

### Shape and spacing

Screen edge padding 16dp. Rows are flat (no card), separated by 1dp `outlineVariant` dividers. Cards and panels use
16dp corners, chips 9dp, the segmented track 12dp with a 9dp thumb.

### Density

`domain/Density.kt`: `enum class Density { COMFORTABLE, COMPACT }`. Stored in `SettingsStore` (`density` flow,
`setDensity`). `ui/theme` provides `LocalDensityMode` (set in `MainActivity` next to the theme). Compact changes the
story row only: vertical padding 11dp -> 7dp, the title drops to one line, and the source line and meta line stay.
Compact has no picture and makes no lookup, and keeps the bookmark in its own column at the top right.

Comfortable rows (mockups `hero-images` screens 2 and 3): the title takes up to 3 lines; the bookmark is the last item of
the points/comments/age/author line of every row, with a 48dp touch target that overflows the line like the comments
button's (never taller than the text, never into the next row); the topic tag follows the domain directly.
Comfortable rows may show the story's preview picture, see the `StoryRow.kt` entry below.

### Motion

List rows fade and rise 14dp on first load, staggered 70ms, 500ms. The segmented thumb slides with a slight
overshoot. Heat bars grow from the bottom. In the reader, a drag that starts at the end of the article pulls it up
(`ui/reader/ReaderEndPull.kt`): a pill above the dock grows with the pull, fills with `primary` past 96dp (haptic
tick), and letting go marks the story read and closes the reader. Flings never pull. **Every animation jumps to its end state when the system "remove
animations" setting is on** (`ui/components/Motion.kt`: `rememberReduceMotion()`).

### Article picture (hero)

The article page may show the story's preview picture above the title (`ui/reader/ReaderHero.kt`, mockups
`hero-images` screens 5 and 6). It is only drawn when `LocalHeroImages` is provided (the app does, tests and previews do
not), "Show images" allows it, and the picture has loaded.

- 1200:630 (the usual share picture shape, 188dp high on a 360dp phone), at most 300dp high, edge to edge in the reading column (it cancels the column's 20dp side and 18dp top padding), crop to
  fill, 16dp gap below. It is part of the scrolling article and follows both pull gestures.
- Wide windows keep the 720dp `ReadingMaxWidth` column and the picture gets 16dp corners; on phones it has none.
- Shown only after the bitmap has loaded, with a 150ms fade (none under `rememberReduceMotion()`). While loading, with no
  picture, or on an error the page is exactly the page without one: no placeholder, no gap.
- If the picture is ready after the reader scrolled away from the top, it is not inserted (the text must not jump).
- Pictures under 200px wide or 100px high (logos, tracking pixels) count as none. Coil decodes at display size.
- If the article's Markdown starts with the same picture (`domain/HeroImageDedupe.kt`: first image before any body text,
  same address ignoring scheme, query and fragment), that image is dropped from the text while the hero shows.
- Decorative: no content description, not focusable, test tag `reader-hero`.

## Shared components (`ui/components/`)

Every screen uses these. Do not restyle them inside a screen.

| File | Composable | Notes |
|---|---|---|
| `StoryRow.kt` | `StoryRow(card, nowEpochSec, onOpen, onOpenComments, onToggleLater, modifier, rank: Int? = null)` | Replaces `StoryCard`. Rank column (2-digit mono number + heat bar) only when `rank != null`. Source line: favicon, domain (ellipsis), topic tag (Comfortable: right after the domain; Compact: at the end). Title (Comfortable 3 lines, Compact 1). Optional why-line. Meta line: points (hot colour at 300+), comments, age, author at the end, then in Comfortable the bookmark (Compact: bookmark column at the far end). Keeps the merged content description, the click labels and the `<testId>-save` / `-comments` tags. **Picture** (`StoryRowPicture.kt`, Comfortable and font scale below 1.5 only, never for posts without a URL): 76x54dp, 9dp corners, 1dp `outlineVariant` border, crop to fill, decoded at that size, 12dp right of the text. While the lookup or download runs the same space is left empty (the title does not move); with no picture, a failed load, a picture under 200x100px (`HeroImageSize`, shared with the article page) or pictures not allowed (`LocalHeroImages` null or off) the text uses the full width. Decorative: no description, not clickable (a tap opens the story), tag `<testId>-image`. Lookups run only while the row is composed. |
| `HeatBar.kt` | `HeatBar(fraction, hot)` | 3x34dp track; `fraction = points / maxPointsInList`, capped at 1. |
| `TopicTag.kt` | `TopicTag(topic)` | Outlined, mono 10sp, in `topicColor`. |
| `SegmentedControl.kt` | `SegmentedControl(items: List<String>, selected: Int, onSelect, modifier, badges: List<String?> = emptyList())` | Tabs for the feed, the library and the settings choices. Each segment has role Tab and a selected state. With three or more, labels that do not fit (large font) are set at 12.5sp, then two to a row. |
| `TopicChips.kt` | `TopicChips(selectedId, onSelect, testPrefix, leading)` | One scrolling row, `leading` first (the "Sites" filter of News); selected chip is inverted (`onSurface` fill). Topic dot in `topicColor`. |
| `CountLine.kt` | `CountLine(text: AnnotatedString)` | The mono status line under the chips ("2 results - last 7 days - sorted by points"). |
| `AppBottomBar.kt` | `AppBottomBar(items, selectedRoute, onSelect)` | 4 items; the selected one has a 28x3dp indicator on the top edge and a `primary` icon. No pill. |
| `Motion.kt` | `rememberReduceMotion()`, `Modifier.riseIn(index)` | |
| `HeroImage.kt` | `LocalHeroImages`, `HeroImages(source, allowed)`, `rememberHeroImage(articleUrl): HeroImageState` | Preview picture lookup for screens. `None` when the local is not provided, images are not allowed or the URL is null; else the remembered answer, then the lookup (cancelled when the caller leaves). The list reuses it. |

## Sources

Visual spec: `docs/design/sources/main.html` (`?only=N`), approved; product rules in `docs/SOURCES_PLAN.md`. For News,
`docs/design/sources-v2/main.html` (`?only=0` and `1`) and `docs/SOURCES_V2_PLAN.md` replace it. Same
tokens, type and components as above; no new colours and no publisher logos (site icons come from `Favicon`).

| `?only=` | What | Task |
|---|---|---|
| 0 | Settings: a "Sources" card under a "News" section label, at the top; the line under it names the sources that are on | S5 |
| 1, 4 | Sources screen: "Main source" (Hacker News), "More sites" (starters), "Your websites" (with a menu: rename, remove), "Add a website", the note that stories open on the site, "Hidden on Hacker News" with a "Show" text button per domain | S5 |
| 2 | Add a website: address field, "Feed found" preview (name, host, story count, 3 latest titles with age), one primary button "Add <name>" | S7 |
| 3 | No feed found: field outlined in `hot`, plain explanation, two numbered things to try, "Try again" | S7 |
| 7 | Long press on a Hacker News story: bottom sheet with Read later, Share, "Hide stories from <domain>" ("Undo any time in Settings, Sources") | S8 |

- Source rows: site icon, name (14sp/600), description (`onSurfaceVariant`), switch at the end; 11dp between icon and
  text, at least 48dp high, one toggle for accessibility. A failing source's description says when it last worked.
- News' "Sites" filter (`ui/feed/SiteFilter.kt`) is the first chip, outlined in `primary` with a chevron, from two
  sources; it shows the picked site's name. Its sheet lists "All sites" and each source (site icon, name, a check on
  the picked one).
- Feed rows are `StoryRow` with the source's name in the source line (topic tag as usual), and a meta line of age,
  "opens on site" and author (omitted when empty). No points, comments, comments button, heat bar, rank or picture.
  A list with sites in it has no ranks or heat bars on any row.
- Empty states are `FeedMessage` rows: "No sites to show" and "No stories yet" (or "No stories from <site> yet"),
  each with a "Sources" button.
- Hiding a site is also a custom accessibility action of the row, like the swipe actions.

## Wide windows

iPad, Android tablets and landscape keep one centred column (`ui/common/ContentWidth.kt`): lists, bars
and forms stop at 840 dp (`ContentMaxWidth`), the article at 720 dp (`ReadingMaxWidth`). Use
`Modifier.contentWidth()`, or `AdaptiveContainer` where the element itself stays full width (lazy lists,
bars with a background). `TabletScreenshotTest` covers 834x1194 and 1280x800 dp; at 834x1194 the four main screens are shown with the icon strip and at 1280x800 with the sidebar,
light and dark (`tablet_{portrait,landscape}_{feed,for_you,library,settings}[_dark].png`).

### Sidebar (Expanded windows)

From 1080 dp wide **and** 600 dp high (`windowSizeClass`) the bottom bar gives way to a 280 dp sidebar
(`ui/sidebar/AppSidebar.kt`, `surfaceContainerLow`, a `outlineVariant` divider on its right edge, safe-area insets
on the left, top and bottom). Top to bottom: the `code7/updates` wordmark; News, For you, Library, Settings with
their icons; sections FEEDS (Top, Latest, This week), LIBRARY (Read later, Read, with live counts) and TOPICS (every
topic, with its colour dot). Rows are 48 dp high; the selected one has a `primaryContainer` pill, a primary icon and a
semi-bold label. Destinations are `Role.Tab`, the others `Role.RadioButton`, all with selected state. It scrolls when
the window is low. Only what applies to the open screen is highlighted. The screens drop the controls it holds
(no wordmark, feed control, topic chips or library tabs); News and For you get a title header, News with its story
count, and search stays in it. Test tags: `nav-<route>`, `news-tab-*`, `library-tab-*`, and `news-topic-*` (`foryou-topic-*`
while For you is open).

### Icon strip and discussion sheet (Tall windows)

A tablet held upright (at least 700 dp wide **and** 800 dp high, not Expanded: 744x1133, 834x1194, 1032x1376) has no
bottom bar: `IconStrip` (`ui/sidebar/IconStrip.kt`) is 56 dp wide plus the start safe-area inset, `surfaceContainerLow`,
with an `outlineVariant` divider on its right edge. Its four destinations use the existing icons (20 dp) in 48 dp
targets (10 dp corners); the selected one has the sidebar's `primaryContainer` pill and a primary icon. No visible labels:
the label is the content description. `Role.Tab` with selected state and the `nav-<route>` tags, like the sidebar's
destinations (`NavDestinations`). There is no logo in the strip; the wordmark stays in the screens, which keep their own
controls (feed control, topic chips, library tabs).

The discussion sheet (`DiscussionPanel` with `PanelLayout.Sheet`, tag `discussion-sheet`) is at the bottom of the window
on News, For you and Library after a pick: 45 % of the window's height, the whole width including below the strip,
`background` colour, a 1 dp `outlineVariant` divider on its top edge, safe-area insets at the bottom and sides. Docked, not
modal: no scrim, the list above stays usable and ends at its top edge. Compact header (well under a third of the
sheet): source line and points / comments / age / author on one line, the title (`titleMedium` 17 sp, at most 2 lines),
and at the right the "Read article" button (48 dp high, `primary`; "Read post" for a story without a link), share and
close (48 dp). The thread is the panel's. Opening and closing animates (250 ms) unless the system asks for reduced motion.
The picked row is marked as in the panel and scrolled into view when the sheet would cover it. Goldens:
`tablet_portrait_{feed,for_you,library,settings}[_dark]` (with the strip), `tablet_portrait_sheet_{news,library}[_dark]`
and `tablet_ipad_mini_portrait_sheet_news[_dark]` (744x1133).

### Discussion panel (Expanded windows)

Right of the list on News, For you and Library (`ui/discussion/DiscussionPanel.kt`): 420 dp wide, 360 dp where the
window is narrow (see `discussionPanelWidth`), `background` colour, a 1 dp `outlineVariant` divider on its left edge,
safe-area insets at the top and right. Header: source line (favicon, site, topic tag), the title (`titleMedium` 17 sp, at
most 3 lines, heading), share and close icon buttons (48 dp, `onSurfaceVariant`), the points / comments / age / author line
of the discussion screen, and a full-width `primary` "Read article" button (48 dp high, 13 dp corners, icon
`ic_open_external`) that opens the reader. Below it the thread exactly as on the discussion screen. Empty state: centred
`ic_chat` (32 dp, `onSurfaceVariant`), a one-line `titleSmall` title and a one- or two-line `bodySmall` hint. Test tags
`discussion-panel`, `discussion-empty`, `discussion-header`, `discussion-title`, `discussion-open-article`,
`discussion-share`, `discussion-close`.

**Picked row.** In a list with the panel the picked story's `StoryRow` has a `surfaceContainerHigh` fill and a 3 dp
`primary` bar at its start edge, and the selected semantics (`selected = true`; the other rows `false`). Lists without the
panel (phones, a narrow window) set no selected state and look as before. The row is designed for 360 dp and up with the
picture (`StoryRowNarrowListTest`).

## Screens

| # in `main.html` | Screen | Files | Issue |
|---|---|---|---|
| 0 | Feed | `ui/feed/*` | Feed |
| 1 | Search | `ui/feed/*` (search field replaces the top bar) | Feed |
| 2 | Swipe actions | `ui/feed/*`, `ui/components/SwipeActions.kt` (shared with the library) | Swipe |
| 3 | Reader | `ui/reader/*` | Reader |
| 4 | Discussion | `ui/comments/*` | Discussion |
| 5 | For you | `ui/foryou/*`, `ui/AppRoot.kt`, `ui/Routes.kt` | For you |
| 6 | Library | `ui/library/*` | Library |
| 7 | Settings | `ui/settings/*` | Settings |

## Rules for every redesign task

- Behaviour stays the same unless a decision above changes it. View models, repositories and the recommender are
  not rewritten for looks.
- New strings go in a per-feature file `res/values/strings_<feature>.xml`. Do not append to `strings.xml`.
- No new dependencies. No new hex colours outside `ui/theme`.
- Every changed screen keeps a light and a dark Roborazzi golden; re-record with `recordRoborazziDebug` and look at
  the PNGs before committing. Never edit a golden by hand.
- No `@Ignore`, `Thread.sleep`, blanket `@Suppress`, or weakened assertions to get a pass.
- The gate: `./gradlew assembleDebug lintDebug ktlintCheck detekt testDebugUnitTest koverVerifyDebug verifyRoborazziDebug compileDebugAndroidTestKotlin`.

## Fonts

`app/src/main/res/font/inter.ttf` and `jetbrains_mono.ttf` are subsets (Latin, Latin Extended, Greek, Cyrillic,
punctuation, arrows) of the upstream variable fonts, with Inter's optical size pinned to 14. Other scripts fall back
to the system font. Licences: `docs/licenses/OFL-Inter.txt`, `docs/licenses/OFL-JetBrainsMono.txt`.
