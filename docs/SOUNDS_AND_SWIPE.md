# Sounds, and swiping between articles

Contract for epic "Sounds and swipe" (version 1.1). Demo: `docs/design/sounds-swipe/demo.html`. Android and iOS, code in `shared/`.

## 1. Sounds and vibration

Screens call `LocalTouchFeedback.current.play(FeedbackEvent.X)` (`ui/feedback/`). View models never do. The default does
nothing, so previews and existing tests stay silent; screen tests provide `RecordingTouchFeedback` (`app/src/test`).

| Moment | Event |
|---|---|
| another tab in the bottom bar, icon strip or sidebar; a feed or library tab, topic, site filter; a choice or switch in Settings or Sources | `SELECT` |
| a story opens in the reader; a swipe settles on another article | `PAGE` |
| saved for later / removed from it, also by Undo (the state that was really saved) | `SAVED` / `UNSAVED` |
| marked read by row swipe, menu, the end of the article, pulling past the end, or a story that opens on its site | `READ` |
| Undo of marked read | `SELECT` |
| a row swipe, the top pull or the end pull passes the point where letting go acts | `TICK` |
| pull-to-refresh ended and the list has a story it did not have | `REFRESHED` |
| what the user just asked for failed: refresh or Retry failed, or the article in view has no text (offline, refused, busy) | `FAILED` |

Rules
- One event per action, and only for what the user does. Silent: scrolling, typing, Back, closing, opening the discussion,
  automatic refresh, background downloads, first load, load-ahead, choosing what is already chosen, a screen reader moving its focus.
- Pulling past the end: `TICK`, then `READ`. Pulling down at the top: `TICK` only. A page that settles with an error note: `PAGE`,
  then `FAILED` when the note appears; once per page, not again on coming back to it.
- Nothing repeats after rotation, process restore, recomposition or coming back to a screen.
- `TICK` replaces today's three `performHapticFeedback(GestureThresholdActivate)` calls, so the Vibration switch covers them.
- Limits: `TICK` sound at most every 60 ms and vibration every 120 ms; any other event once per 40 ms. A late or missing sound is
  dropped, never queued.
- No sound while the phone is on silent or vibrate. Other audio is never stopped or lowered. Android: `SoundPool`,
  `USAGE_ASSISTANCE_SONIFICATION`, no audio focus. iOS: ambient session. No new permission.
- Vibration is very subtle; when in doubt, weaker. It uses the system's effects and follows the system's touch feedback setting.

  | Kind | Android | iOS (`impactOccurredWithIntensity`) |
  |---|---|---|
  | `LIGHT` | `SEGMENT_FREQUENT_TICK` (API 34+), else `TEXT_HANDLE_MOVE` (API 27+), else `CLOCK_TICK` | Light style, 0.4 |
  | `SOFT` | `CLOCK_TICK` | Soft style, 0.5 |

- Settings, section "Sound and touch": switches "Sounds" ("Soft sounds as you browse, save and read") and "Vibration" ("Light taps
  with each step"), both on at first (`SettingsStore.feedback`). No "Vibration" row on a device without haptics (iPad). Switching one
  on plays `SELECT` with the new value already applied; switching off plays nothing. Until the stored values are read, nothing plays.
- The sound files are in `shared/src/commonMain/composeResources/files/sounds/`: use no others, change neither pitch nor level.

## 2. Swiping between articles

- The finger moves left: next article. Right: previous. Right-to-left layouts mirror it.
- **Reading order.** Each list (News with its tab, topic, site and search; For you; Library) reports the ids it shows, in order, to one
  holder in the shell. Opening a story in the reader, also from the panel or sheet, copies that list's order into the reader's
  `SavedStateHandle`: at most 50 stories before and after the opened one, without those that open on their site
  (`opensInReader` false). The copy never changes while the reader is open: marking read, refreshing or loading more do not touch it.
  It survives rotation and process death.
- Without an order (a web link, the reader opened from a full-screen discussion, `-screen story/<id>`), or with only one story, the
  reader is as before.
- First and last article: the page springs back.
- **Settled page.** A page counts as opened only once it has settled: then `SignalKind.OPEN` is recorded (once), the
  mark-as-read clock starts, and text that is not cached is fetched. While a page is only dragged in it shows its header and cached
  text, or the skeleton. Swiping past an article does not mark it read.
- **Load-ahead.** 2 s after a page settled with its text shown, the text of the next article in the direction of the last swipe (at first:
  forward) is put in the article cache. One request at a time; not on a metered network unless "Also on mobile data" is on; not again in
  this reader after an HTTP 429.
- Each page keeps its scroll position. The top bar, reading progress and dock belong to the settled page; the dock's entrance plays once.
- Vertical pulls work on every page. A drag is either sideways or vertical, decided at its start. A sideways drag that starts in a code
  block or another sideways scroller scrolls only that, also past its end. The system's edge gestures (Back) come first.
- A snackbar's Undo acts on the story it was shown for, also after a swipe.
- Back and both pulls close the reader. The list below then shows the row of the last article, if it is still in the list.
- Accessibility: custom actions "Next article" and "Previous article" where there is one; the new title is announced. Reduced motion:
  no sliding when the page changes by itself (the actions).
- Hint: the first time a reader with a next article is open, "Swipe left for the next article" shows above the dock for 5 s or until the
  first swipe, once ever (`SettingsStore.swipeHintSeen`).
- Test tags: `reader-pager`, `reader-swipe-hint`; the existing `reader-*` tags exist once, for the settled page.

## 3. Who changes what

| Part | Files |
|---|---|
| Player and Settings switches | `ui/feedback/`, `ui/settings/`, `ui/App.kt` |
| Reading order and pager | `ui/reader/`, `ui/AppRoot.kt`, `ui/ListRoutes.kt`, `ui/ShellLayout.kt`, `ui/ShellPanel.kt`, one reporting line in each list route |
| Sounds in lists and navigation | `ui/feed/`, `ui/foryou/`, `ui/library/`, `ui/sources/`, `ui/components/`, `ui/sidebar/` |
| Sounds in the reader | `ui/reader/` |

No new dependencies. Goldens change only for Settings and the hint.
