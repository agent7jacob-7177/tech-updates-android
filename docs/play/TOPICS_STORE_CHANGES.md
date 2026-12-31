# Editable topics: changes to the store texts (task 3335)

Status: **draft, written 2026-12-31. Nobody has entered any of it in a console, and no live file text is changed.** Rules: `docs/TOPICS_PLAN.md`.

These are additions to the proposed texts in `SOURCES_STORE_CHANGES.md` (section numbers below are that file's). Use them only for a release that has the Topics screens. Checked against the code of those screens on `sources` (PR 202, 203, 204, 206) on 2026-12-31, not yet on a device.

## Privacy policy (section 1)

"The words of the topic you select" covers a saved own topic once you choose it, also in For you. It does **not** cover the check while adding one: its keywords, with the word still being typed, go to Algolia after a pause in typing (0.6 s), also if you then do not save; opening a topic to edit it checks its keywords too (`data/TopicPreview.kt`; while Hacker News is off they are only compared on the device). The on-device list does not name own topics either. Smallest wording:

Table "What the app sends, and to whom", Algolia row, after "plus the words of the topic you select,":

```text
the keywords you type while you add or edit a topic (also unfinished ones, and if you do not save it),
```

"What stays on your device", after "the sites you hid,":

```text
your topics (their order, which are shown, and the names and keywords of your own),
```

## Store listings (section 3)

Name, short description, subtitle, promotional text and keywords: no change.

Full description (Play) and Description (App Store), after the "Browse Top, Latest and This week" line:

```text
- Make the topics yours: show, hide and reorder them, and add your own by naming a few keywords.
```

Both descriptions, in the paragraph "There is no sign-in", instead of "your search words go to Algolia":

```text
your search words and topic keywords go to Algolia
```

Release notes, both stores, as a new last line:

```text
Topics are yours too: show, hide, reorder or add them.
```

App Review notes block, after the paragraph about Sources:

```text
Also new: Settings > Topics shows, hides and reorders topics and adds your own; their keywords go to the Algolia search.
Article text comes from a reader service. If it refuses a site, the app says "Couldn't fetch the article text right now" and offers "Open in browser", which opens the original page.
```

The second line is about the reader, not topics: a review machine can be refused as well, as the CI runners sometimes are.

## Character counts with the additions (Python `len()`)

| Text | Count | Limit |
|---|---|---|
| Play full description | 3909 | 4000 |
| App Store description | 3637 | 4000 |
| Play release notes | 395 | 500 |
| App Store What's New | 395 | 4000 |
| App Review notes block | 1975 | 4000 |

## Not checked

Data safety and App Privacy (sections 2 and 5) are not changed. Topic keywords go to the same service for the same purpose as search words, and search history is already declared as collected, so no answer should change. This still has to be compared with the forms in both consoles before the release.
