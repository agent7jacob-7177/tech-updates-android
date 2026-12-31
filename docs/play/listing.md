# Play Store listing: Code7 Tech Updates

Package `com.code7.techupdates`, task 255. Character counts were computed with Python (`len()`), Play counts UTF-16 code units; the text is ASCII only so they match.

## App name (18/30)

```
Code7 Tech Updates
```

## Short description (72/80)

```
Hacker News reader with topics, search, Read later and offline articles.
```

## Full description (3014/4000)

```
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

## Category

**News & Magazines** (Play category `NEWS_AND_MAGAZINES`). The app is a reader for a news aggregator (Hacker News): feeds of current stories, article reader, discussion threads. "Books & Reference" and "Productivity" fit worse. Note: declaring News & Magazines may trigger the Play "News app" declaration form in Console (Policy > App content); UNVERIFIED whether it applies to an aggregator reader with no editorial staff, check the form in Console.

## Tags suggestion

Play lets you pick up to 5 tags that vary by category; suggest, if offered: News reader, Technology news, RSS/Feed reader (only if offered; it is not RSS), Read later, Offline reading. UNVERIFIED: the Console tag list is category-specific, choose the closest available.

## Contact details

| Field | Value |
|---|---|
| Email | support@agent7jacob.com |
| Website | https://agent7jacob.com/support/ |
| Privacy policy URL | https://agent7jacob.com/privacy/techupdates |

The app's own Settings screen links the same URL (`AppLinks.PRIVACY_POLICY` in `shared/src/commonMain/kotlin/com/code7/techupdates/AppInfo.kt`, fixed in task 1004; `AppLinksTest` pins it).

## Claims audit (each sentence of the description and where the code backs it)

| Claim | Code |
|---|---|
| Top / Latest / This week feeds | `domain/FeedQuery.kt:4` |
| Topics list | `domain/Topic.kt` and `composeResources/values/strings.xml` (topic_*) |
| Search | `FeedQuery.kt:52`, string `feed_search_hint` |
| Reader copy, progress bar, open original | `ui/reader/*`, strings `reader_*` |
| Story pictures, off switch, Wi-Fi only by default | `data/HeroImages.kt`, `ui/components/StoryRowPicture.kt`, `ui/reader/ReaderHero.kt`, strings `settings_images_*` |
| Discussion beside the list on tablets | `ui/discussion/*`, `ui/common/WindowSizeClass.kt` |
| Discussion with foldable replies | strings `comments_collapse/expand` |
| Swipe right = Read later, left = read, undoable | `README.md` What it does; strings `feed_undo` |
| For you on-device model, reset | `strings.xml` `for_you_teach_summary`, `data/RoomLearnerStore.kt:67` |
| Theme, dynamic colour (Android 12+), density | `data/local/SettingsStore.kt:26-40`, strings `settings_dynamic_color_unsupported` |
| Saved feed copy offline | `data/PageSnapshots.kt`, string `feed_offline_banner` |
| Top 30 prefetch, every few hours, Wi-Fi default, not on low battery, 7-day retention | `data/ArticlePrefetcher.kt:22`, `work/BackgroundFetch.kt:20,29-34`, `data/ArticleCache.kt:10` |
| Contact information in the app and on the website (Play policy, task 2349): Settings > Contact us, also a button in the Settings top bar | `ui/settings/ContactSection.kt`, `AppInfo.kt` (`SUPPORT_PAGE`), `CommentReport.SUPPORT_EMAIL` |
| Open source, MIT | `LICENSE`, `AppInfo.kt:11` |
| Not affiliated with Y Combinator | `strings.xml:142` |

## Proposed: editable topics (task 3335)

**Draft. Nobody has entered it in a console; the texts above are unchanged.** For a release that has the Topics screens (`docs/TOPICS_PLAN.md`). The privacy wording, the other texts and the counts are in `TOPICS_STORE_CHANGES.md`.

If topics ship without Sources, add this line to the full description above, after the "Browse Top, Latest and This week" line:

```
- Make the topics yours: show, hide and reorder them, and add your own by naming a few keywords.
```

Release note:

```
Topics are yours now: show, hide, reorder or add them.
```

