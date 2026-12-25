# Sources: choose sites, add your own, hide a site

Status: approved by Jacob on 2026-12-25 (task 2482). Work lands on the `sources` branch.
Mockups: `docs/design/sources/` (`main.html`, `sources_board.jpg`, `sources_flow.mp4`).

## Goal
1. Users switch sources on and off.
2. Users add a website of their own.
3. Users hide a site from the Hacker News lists.

Today the app has one source, Hacker News. Its stories link to many sites, so there is no list of sites to switch.
Android and iOS (iPhone, iPad, tablets) get the same feature from the shared code. No server and no running cost.

## Rules
- **Hacker News stays as it is**: Top, Latest, This week, topics, search, reader copies, discussions. In My sites it is off at first, like every other source (changed 2026-12-25, task 2564; Top, Latest and This week do not depend on the switch).
- **Feed stories open on the publisher's site** (in-app browser). No reader copy, no article download, no picture lookup, and no app page in between. The Verge's terms require the direct link, and it is the fair rule for every site. Read later keeps the link and headline.
- The feed's headline is shown unchanged with the site's name.
- **My sites** is a fourth News tab, shown while a source other than Hacker News is on. Newest first, one chip per source. Hacker News, when switched on, adds its front-page stories. The same address from two sources is shown once, and the Hacker News entry wins because it has a discussion.
- Feed stories have no points or comments: the row shows age, "opens on site" and author. On tablets a tap opens the site; the discussion panel stays for Hacker News stories.
- For you may include feed stories. They have no points, so they get one fixed neutral popularity value. The Hacker News ranking and its parity tests do not change.

## Starter set
Terms read on 2026-12-25. This is a reading of the published pages, not legal advice.

| Site | Decision | Why |
|---|---|---|
| The Verge | In | PMC terms, section 19: headline feeds may be used in feed readers when the link goes straight to the article, unmodified, with attribution |
| Lobsters | In | Its About page offers public site-wide RSS feeds |
| LWN | In | Its headlines page offers the RSS feed; free articles are CC BY-SA 4.0 |
| EFF | In | Original material is CC BY 4.0 |
| The Conversation (technology) | In | CC BY-ND; the feed itself states the licence |
| NASA | In | NASA media generally not subject to copyright in the US; do not suggest endorsement or use the logo |
| Ars Technica, Wired | Out | Condé Nast user agreement forbids automated access, caching, aggregating and display except for search engines |
| The Register | Out | robots.txt disallows everything by default; terms page not found |
| Hackaday | Out | Terms: personal use, and no access to build a similar service |
| IEEE Spectrum | Out | IEEE terms forbid redistribution without written consent |

Sites marked Out are not offered or suggested by the app. A user can still type any address, as in other feed readers.
No publisher logos are bundled; the existing site-icon service is used.

## Adding a website
1. Accept a site or feed address; https only.
2. If the answer is a feed (RSS 2.0, RSS 1.0 or Atom), use it. Else read the page's `<link rel="alternate">` feeds. Else try `/feed`, `/rss`, `/feed.xml`, `/rss.xml`, `/atom.xml`, `/index.xml`, `/feed.atom`.
3. Show name and three latest stories; the user confirms.
4. Else say no feed was found. Never scrape pages.

Measured on 2026-12-25: 18 of 22 sites tried had a usable feed (12 advertised, 6 found by common address). Reuters, Bloomberg, AP and Anthropic News had none.

Limits: 20 added sites, 3 MB per response, 50 newest stories kept per site, 20 s timeout, redirects must stay on https. `ETag`/`Last-Modified` are sent back so unchanged feeds are not downloaded again. A 429 or `Retry-After` is respected. Feeds refresh when My sites opens and at most every 30 minutes; the existing background job refreshes them too under the same Wi-Fi and battery rules.

## Technical design
- `domain/Source.kt`: `Source(id, name, siteUrl, feedUrl, kind = HN | STARTER | CUSTOM, enabled)`. `Story` gets `sourceId` (default `hn`). Feed story ids are `f:<sourceId>:<hash of guid or link>`, so they never look like a Hacker News id (digits).
- `data/remote/FeedApi.kt`, `FeedParser.kt`: fetch and parse. First step of S2 compares the RSS-Parser library with a small parser of our own on Kotlin/Native; no DTDs or external entities.
- Room 4 -> 5, additive: tables `sources`, `feed_items`, `hidden_sites`; column `source_id` (default `hn`) on the four story snapshots.
- `data/FeedStoryRepository.kt`: refresh, merge, de-duplicate. One failing site never blocks the others; its last stories stay and the Sources row says when it last worked.
- Every place that takes a story id to Hacker News (`fetchStory`, discussion, share link, deep link) checks the source first.
- Feed text is untrusted: titles are decoded to plain text; only https links open.

## Tasks
| Step | Task | Size | Waits for |
|---|---|---|---|
| S1 | #2483 contract doc and domain types | S | approval #2482 |
| S2 | #2484 feed download and parser | M | S1 |
| S3 | #2485 database migration 4 to 5 | M | S1 |
| S4 | #2486 repository, refresh, merge | M | S2, S3 |
| S5 | #2487 Settings row and Sources screen | M | S4 |
| S6 | #2488 My sites tab, feed rows, open on site | M | S4 |
| S7 | #2489 add a website | M | S2, S5 |
| S8 | #2490 hide a site from Hacker News | S | S5, S6 |
| S9 | #2491 For you, Library and background refresh | M | S6 |
| S10 | #2492 privacy policy, listing, news declaration, age rating drafts | S | S6, S7 |
| S11 | #2493 regression flows on Android and iOS | M | S7, S8, S9 |

## Store and privacy
- Privacy policy, data-safety notes, store listing ("not RSS" wording) and Google's news declaration change with this feature. The texts are drafted in S10 and go to Jacob before anything is sent.
- Age rating: user-added sites are more open content. S10 re-checks the answers for both stores.
- **Not part of the current closed test (0.1.4) or the 15 January App Store submission.** It ships in the next update, after Jacob's OK. Work lands on the `sources` branch, not `main`, until then.

## Decisions (Jacob, 2026-12-25)
1. The mockups are approved.
2. Starter set: The Verge, Lobsters, LWN, EFF, The Conversation (technology), NASA.
3. Stories from feeds always open on the publisher's site, with no reader copy and no offline copy.
4. Hacker News starts switched off in My sites, because its stories crowd out the sites people pick (task 2564). A choice the user made is kept. This replaces "the only source on at first"; the mockups still show it on.
