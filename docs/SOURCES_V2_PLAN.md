# Sources v2: your sites fill Top, Latest and This week

Status: direction approved by Jacob on 2026-12-25 after trying the first version on his Pixel. Mockups:
`docs/design/sources-v2/` (`main.html`, `sources_v2_board.jpg`, `sources_v2_flow.mp4`). Work lands on `sources`, never
on `main`, until he names the release. Where this page and `docs/SOURCES_PLAN.md` differ, this page wins.

## What Jacob asked for
1. The sites the user follows replace the fixed source: Top, Latest and This week show them. **No My sites tab.**
2. Every site can be removed, also the ones that come with the app.
3. Stories of added sites open in the app like Top, Latest and This week, not as a link.
4. The learning covers added sites and their stories.
5. When a site does not let the app load its stories, the user is told while adding it.

## The maker's blogs (Jacob, 2026-12-25)
- Two bundled sources: "Jacob Benny John" (jacobbennyjohn.com) and "Agent 7" (agent7jacob.com), each with the Atom
  feed `/blog/feed.xml` (full text). Their stories open in the reader, by the rules below.
- Followed and on for a fresh install, next to Hacker News; the other starters stay suggested. Each can be switched
  off, removed and restored like every source; a removed one never comes back by itself after an update.
- An existing install gets each once, switched on; every stored choice is kept. A user who had already added one of
  them as their own website keeps only theirs, and removing it does not bring up the bundled one.
- Their descriptions in Sources say whose they are: "Notes from the maker of this app" and "News from the maker of
  this app".
- They stand lower, so that a new install does not look like self-promotion (Jacob, 2026-12-25): in Top, This week and
  For you the k-th of their stories, both blogs counted together, is at place 5k or later (5, 10, 15 ...) while
  another source has a story to list; then theirs follow. It holds for every user, whatever was learned. Latest, a
  list narrowed to one site and one with only these blogs on are not affected.

## Rules
- **Hacker News is one source among the others.** On for a fresh install, so the app is never empty at first. It can be
  switched off or removed; then no list, For you search or background download asks Hacker News for stories. Saved and
  read stories stay in the Library, and their discussions still open. This replaces "off in My sites" (task 2564).
- **Top**: a fair mix. Each source's stories are ranked on their own (Hacker News by its front-page order, a site by
  freshness), then interleaved so no source takes over; with 3 or more learned stories the learned interest reorders
  within that mix. **Latest**: newest first. **This week**: the last 7 days; Hacker News by points, sites by learned
  interest and freshness, interleaved as in Top. A site only offers what its feed still lists plus what is stored.
- With only Hacker News on, all three lists are exactly as today (order, paging, search, topics).
- The same article from two sources is shown once; the Hacker News entry wins because it has a discussion.
- Topics and search work on every source: Hacker News through its API, sites on the stored headlines.
- **Sites filter**: the first chip opens a list of the followed sites and narrows the list to one. Shown from two sources.
- **Reader**: a site's story opens in the reader, with preview picture and offline copy, under the same settings as
  Hacker News stories. No points, no comment button, no discussion panel or sheet for it.
- **Read**: a site's story becomes read as a Hacker News one does (end reached, Mark read, or Continue on the site).
- **Opens on its own site instead**: The Verge (its feed terms require the direct link), The Conversation
  (theconversation.com and subdomains: CC BY-ND, no systematic republishing of all articles, their page counter is
  required online, images need their own licence; read 2026-12-25,
  https://theconversation.com/us/republishing-guidelines) and any site whose check failed. LWN stays in the reader:
  its free articles are CC BY-SA 4.0 (https://lwn.net/op/FAQ.lwn).
  The row says "opens on site". A story the reader service refuses shows the existing note with the button to the site.
- **No source left**: the lists say so and offer Sources.

## Adding a site: the check
After the feed is found, the app asks the reader service for the two newest stories.
- One of them loads with real text: "Stories open in the app".
- Both are refused by the site: "Stories can't be read in the app", with "Add anyway". The site is stored as opening
  outside the app.
- No answer (offline, busy, timeout): "Couldn't check". The site is added as readable; a refusal shows the reader's note.
- The check runs again when the user opens the site's menu and picks "Check again".
Measured on 2026-12-25 with 28 stories of 14 sites: 20 loaded. TechCrunch, Wired and Tom's Hardware were refused both
times; The Verge and Phoronix once.

## Learning
For you already learns from opening, saving and reading site stories, but ranks each as a story with 30 points, so
Hacker News wins almost every place. Now popularity is measured inside each source, and picks are interleaved with a
fair share per source. The recommender itself and its parity tests do not change.

## Data
Database 5 to 6, additive: `sources.removed`, `sources.reads_in_app` (null = not checked). Version 5 is on Jacob's phone in
the test app, so it is migrated, not changed in place. `main` must use neither 5 nor 6 for anything else.

## Risks
- Apple 5.2.2 (permission to show third-party content) and 4.2.2 (aggregators) weigh more now that full articles of
  added sites are shown. Some publishers' terms do not allow it. Jacob accepted this on 2026-12-25.
- The privacy and store texts approved on 2026-12-25 say that added sites' stories open on their site: they are redrafted
  (V8) and need his OK again.

## Tasks
V1 data and rules; V2 the mixed lists; V3 reader, pictures and offline; V4 check while adding; V5 News screens; V6
Sources screen; V7 learning; V8 store and privacy texts; V9 regression on phone, tablet, iPhone and iPad, then a new build on
Jacob's Pixel.
