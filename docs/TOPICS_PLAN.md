# Editable topics (contract)

Users show, hide and reorder the topics and add their own. Android and iOS, code in `shared/`, branch `sources`.
Mockups: `docs/design/topics/main.html` (`?only=N`, 0-based; numbers below are the captions, from 1). Everything stays on the device.

## Rules

1. **All** is always first, is not listed on the Topics screen and cannot be hidden.
2. Built-in topics: show/hide and move. Own topics also: edit, delete. Every new install, and an update, starts as today:
   the seven built-in topics, on, in today's order, with byte-for-byte today's requests and tags.
3. Own topic: name 1 to 24 characters, 1 to 8 keywords of 1 to 40 characters, all keywords together at most 160; at most
   12 own topics. Trimmed; keywords lower-cased for comparing, no duplicates. A name already in use (built-in or own, ignoring case) is refused.
4. **Match** for own topics, on the headline only, the same for Hacker News and for followed sites: a keyword as a whole word or
   phrase, ignoring case, also with `s` or `es` at the end. A boundary is the start, the end or a character that is no letter or
   digit, so `ev` is not in "everyone", and `c++`, `c#`, `.net`, `node.js` work. Runs of white space count as one space. A keyword
   in a script without spaces between words (Chinese, Japanese, Thai) matches anywhere. Written by hand, no regex.
5. **Request** for own topics: the words of all keywords, each also with an `s` (and with `es` for a word ending in `s`,
   `x`, `z`, `ch` or `sh`), without duplicates, joined by spaces, as `query`
   and as `optionalWords` (any of them is enough), with `restrictSearchableAttributes=title`, `typoTolerance=false`,
   `queryType=prefixNone`. Results then pass the matcher of rule 4. Measured on 2026-12-31: one such request returns the same
   stories as one request per keyword.
   - With search text as well: `query` is the search text plus these words and only the topic's words are in `optionalWords`.
   - Points: more than 2 in Top, Latest and This week (built-in topics keep 10 and 5). With 10, "robot, robotics, humanoid" had one
     story in a week; with 2 it had 13. Top and This week stay the last 7 days, sorted by points.
   - A page can come out empty after matching. Then the next one is asked, up to 3 per load, so paging never stops early.
6. **Tag** on a story: the first shown topic, in the user's order, that matches. A hidden topic gives no tag.
7. If the selected topic is hidden or deleted, News and For you go back to All. Editing the selected topic loads its list again.
   A saved feed page (`PageSnapshots`) belongs to the keywords too, not only to the id.
   For you asks for the chosen own topic too (rule 5, this week), because its usual candidates rarely have the keywords.
8. **Learning does not change.** `recommender/` keeps the fixed `Topic` list (parity with the web app), also for hidden topics.
9. Colours: built-in as today. Own topics take turns with two new colours, in the order they were added:
   dark `#C084FC`, `#F472B6`; light `#9333EA`, `#BE185D`. Text goes through the existing contrast helper.
10. Sounds (`docs/SOUNDS_AND_SWIPE.md`): switch, move and reset play `SELECT`; a drag plays `TICK` for each row it passes.

## Data

`domain/FeedTopic.kt`: `data class FeedTopic(id, builtIn: Topic?, name: String?, keywords: List<String>, visible: Boolean)` with
`matches(title)`; `domain/KeywordMatch.kt` (rule 4). `data/TopicSettings.kt`: interface with `topics: Flow<List<FeedTopic>>` (all, in
order, without All), `setVisible`, `move(id, toIndex)`, `add`, `update`, `delete`, `reset`; `add` and `update` answer
`SAVED, NAME_TAKEN, LIMIT_REACHED, INVALID`. Stored as one JSON text in the existing DataStore, so there is no database version.
Unknown built-ins in it are dropped, missing ones added at the end, unreadable text means the defaults. Own ids are `own-` + 8 random hex, never reused.
**Reset** brings back the built-in order and shows all of them; own topics stay, on, after them.

## Screens

- **News and For you, phone** (1, 8): shown topics in the user's order, then a dashed "Edit" chip. Test tags of built-in chips stay
  (`news-topic-ai`); own ones `news-topic-<id>`; the chip `news-topics-edit`, `foryou-topics-edit`.
- **Tablet sidebar** (7): the same topics; "Edit" beside the heading, tag `sidebar-topics-edit`.
- **Settings** (6): row "Topics" under Sources, names of the first four shown and "and N more", tag `settings-topics`.
- **Topics** (2, 3), route `settings/topics`: rows with handle, dot, name, keywords (own only), menu, switch. The handle drags; the menu
  has Move up and Move down too, which is the way for screen readers. Delete and Reset ask first. "Add a topic" is off at 12 with a line saying why.
- **Add / edit a topic** (4, 5), route `settings/topics/edit?id=`: name, keyword chips (Enter or comma adds one, text left in the field counts on
  save), then after 600 ms without typing the count and the three most popular of this week (one request, first page, own
  matcher). Hits the page does not hold: "100+". Under 5: the warning, and "Add anyway". Offline or failed: "Couldn't check right now", saving still
  works. Hacker News off: count the stored headlines of the followed sites instead and say "from your sites". Never blocked by the check.
- All of it works at 474x524 dp, with large text, in light and dark, and with the keyboard open.

## Tasks

T1 rules and storage; T2 News, For you, sidebar and tags; T3 Topics screen and Settings row; T4 add and edit; T5 store texts;
T6 regression flows and the full check on phone, tablet, iPhone and iPad; T7 test builds.
