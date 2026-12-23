# App Store listing draft: Code7 Tech Updates (iOS)

Status: **Approved by Jacob as drafted (task 1001, note N118, 2026-12-13), with the conservative App Privacy answer.** Not yet entered in App Store Connect. App Store version: **1.0.0** (first App Store version, Jacob 2026-12-13; Android stays 0.1.0).
**2026-12-23:** the description gained the story pictures, the iPad layout and the picture requests to news sites. Approved by Jacob the same day, with the age-rating answers below. App Store submission stays 2027-01-15.
Task #242 (tech-updates phase "4 iOS App Store"). Bundle ID `com.code7.techupdates`, app record "Code7 Tech Updates" (SKU `techupdates-ios`). Character counts computed with
Python `len()`; every text field below is ASCII, so Apple's counts match.
Source copy: `docs/play/listing.md` (Play listing), adapted for iOS (no Android-only features, "iPhone and iPad").
Shared iOS guide: agent-notes `02_Technical_Guides/iOS_Build_and_Release.md`.

## Text fields

### Name (18/30)
```
Code7 Tech Updates
```

### Subtitle (27/30)
```
Hacker News reader, offline
```

### Promotional text (153/170, can be changed without a new build)
```
Top, Latest and This week stories from Hacker News, filtered by topic, with clean offline reader copies and the discussion alongside. No account, no ads.
```

### Keywords (98/100, comma-separated, no spaces after commas)
```
tech news,read later,startup,programming,ai,security,developer,technology,articles,coding,comments
```
Name and subtitle words are indexed already, so they are not repeated here. "Hacker News" stays out of the keywords on purpose (it is Y Combinator's mark; guideline 2.3.7) and appears only descriptively in the subtitle and description, as other HN readers on the store do. If review objects, change the subtitle to `Tech news reader, offline`.

### Description (2742/4000)
```
Code7 Tech Updates is a reader for Hacker News. It shows the current Top, Latest and This week stories, lets you filter them by topic or search them, and opens a clean reader copy of each article with the Hacker News discussion alongside.

WHAT YOU CAN DO
- Browse Top, Latest and This week stories, filter by topic (AI, Machine Learning, Security, Programming, Hardware, Space, Startups) and search.
- Read a reader copy of the linked article with a reading-progress bar, or open the original page.
- See each story's picture in the list and at the top of the article. You can turn pictures off, and by default they load on Wi-Fi only.
- Read the Hacker News discussion with foldable replies.
- Swipe a story to save it for later or mark it as read. Both can be undone. Library keeps your Read later and Read lists on your iPhone or iPad.
- For you: a small model that runs on your device learns from the stories you open, read or save and ranks new stories. It is not sent anywhere, and you can reset it in Settings.
- Light, dark or system theme, and Comfortable or Compact density.
- On iPad, the discussion opens next to the story list.

OFFLINE
The app keeps a saved copy of each feed, so it opens with your last stories when you have no connection. With background downloads on, iOS lets the app fetch the article text of the top 30 stories from time to time, so they open without a network. Downloaded articles are kept for up to 7 days. You can turn this off in Settings. Articles you have not downloaded, the discussion and search need a connection.

NO ACCOUNT, NO ADS, NO ANALYTICS
There is no sign-in. The app has no ads and no analytics or crash-reporting SDKs. Your Read later list, reading history and learned preferences are stored only on your device. To get stories and articles the app contacts a few services, which receive your IP address and the request they answer: your search words go to the Algolia Hacker News API, the address of an article goes to the Jina Reader service to get its text, and site domains go to DuckDuckGo for small site icons. Images inside an article load from the sites that host them. With pictures on, the app also asks the websites of the stories in your list for their preview picture. Details are in the privacy policy.

DATA SOURCES AND CREDITS
- Stories and comments: Hacker News, via the public Algolia Hacker News Search API.
- Article text: Jina Reader. Article content belongs to its original publishers.
- Site icons: DuckDuckGo.
- Fonts: Inter and JetBrains Mono, under the SIL Open Font License.

Code7 Tech Updates is not affiliated with or endorsed by Y Combinator or Hacker News. The source code is open on GitHub (MIT licence).

Questions or feedback: support@agent7jacob.com
```

## URLs

| Field | Value | Checked 2026-12-12 |
|---|---|---|
| Support URL (required) | https://github.com/agent7jacob-7177/tech-updates-android/issues | Public issue tracker; works today |
| Marketing URL (optional) | https://github.com/agent7jacob-7177/tech-updates-android | |
| Privacy Policy URL (required) | https://agent7jacob.com/privacy/techupdates | HTTP 200 |

Notes:
- `https://agent7jacob.com/support` answers 200 but is the "coming soon" placeholder, so it is **not** usable as the Support URL yet. The issue tracker works; a real support page on agent7jacob.com would be nicer (Jacob's call).
- Done (task 1004): the in-app privacy link (`AppLinks.PRIVACY_POLICY` in `shared/src/commonMain/kotlin/com/code7/techupdates/AppInfo.kt`) now opens `https://agent7jacob.com/privacy/techupdates` on Android and iOS; it used to point at a GitHub Pages file that returned 404. `AppLinksTest` pins it.
- Done (task 1004): the published policy has an "iPhone and iPad" section (iCloud/device backups, Safari View Controller, background refresh scheduled by iOS, privacy manifest with no tracking).

## Category
- Primary: **News**. Secondary: **Reference**.
- Same reasoning as the Play listing (`docs/play/listing.md`, Category): a reader for a news aggregator.

## Copyright and contact
- Copyright: `2026 Jacob Benny John`
- App Review contact: Jacob (name, phone, email entered by him in App Store Connect; not stored here).
- Sign-in required for review: **No** (no accounts).

## Age rating questionnaire (App Store Connect, 2025 questionnaire)
Question wording UNVERIFIED against the live form: match each answer to the nearest question. Basis:
`docs/play/content-rating.md` and the code.

| Section / item | Answer | Why |
|---|---|---|
| In-app controls: parental controls | No | None |
| In-app controls: age assurance | No | None |
| Capabilities: **unrestricted web access** | **Yes** | Article links (any site) open in Safari View Controller inside the app (`shared/src/iosMain/kotlin/com/code7/techupdates/ui/common/PlatformActions.ios.kt:29`), and reader copies show arbitrary third-party text and images |
| Capabilities: **user-generated content** | **Yes** | Hacker News comments and story text by HN users are shown unmoderated (read-only; no posting) |
| Capabilities: messaging and chat | No | No posting or messaging |
| Capabilities: advertising | No | No ad SDK |
| Profanity or crude humour | Infrequent/mild | Only inside HN comments and linked articles; none in app-authored text |
| Horror/fear, alcohol/tobacco/drugs, mature/suggestive themes | None (app-authored); third-party text may mention them, covered by the two Yes answers above | |
| Medical or wellness topics | None | |
| Sexual content or nudity, graphic sexual content | None | |
| Violence (cartoon, realistic, prolonged/graphic) | None | |
| Gambling, simulated gambling, contests, loot boxes | None | No purchases or chance mechanics |

Expected result: **18+** is likely because of unrestricted web access (it was 17+ in the old scheme).
UNVERIFIED until the form computes it. The Play listing already targets 13+/not children.

**App Review risk (guideline 1.2, user-generated content):** apps that show UGC are expected to offer a way to
report offensive content and block users. Done (task 1116, option (a)): every comment has a menu with "Report
comment" (email to support@agent7jacob.com or flag on Hacker News; the comment is hidden locally), "Hide comment"
and "Block <user>"; blocked users are listed in Settings > Comments > Blocked users. The App Review notes below
say where these are.

## App Privacy ("nutrition label")
Derived from `docs/play/data-safety.md` (section 6) and `iosApp/iosApp/PrivacyInfo.xcprivacy`.

Apple's definition: data is "collected" when it is sent off the device in a way that lets the developer or
its third-party partners access it longer than needed to answer the request in real time. The developer runs no
server and receives nothing. The third parties (Algolia, Jina Reader, DuckDuckGo) receive search words, article
URLs and site domains, and their retention is unknown, so the conservative answer (matching Play) is:

| Question | Answer |
|---|---|
| Do you or your third-party partners collect data from this app? | **Yes** |
| Search History | Collected. Linked to the user: **No**. Used for tracking: **No**. Purpose: **App Functionality** |
| Browsing History | Collected. Linked: **No**. Tracking: **No**. Purpose: **App Functionality** (article URLs sent to Jina Reader, including the background prefetch) |
| Contact info, health, financial, location, sensitive info, contacts, user content, identifiers, purchases, usage data, diagnostics, other | Not collected |
| Tracking (App Tracking Transparency) | No tracking; no ATT prompt needed |

**Chosen (N118) and matched (task 242):** `PrivacyInfo.xcprivacy` declares `NSPrivacyCollectedDataTypeSearchHistory` and
`NSPrivacyCollectedDataTypeBrowsingHistory` (linked false, tracking false, purpose App Functionality), so the manifest
and the label agree.
Required-reason APIs already declared in the manifest: UserDefaults `CA92.1`, file timestamps `C617.1`,
system boot time `35F9.1`.

## Screenshot plan
Screens the CI job captures (`scripts/ios-screenshots.sh`, launch argument `-screen <route>`):
`ios-news.png`, `ios-foryou.png`, `ios-library.png`, `ios-settings.png`, `ios-reader.png` (a live HN front-page
story), `ios-comments.png`.

Order for the listing (first three show in search results):
1. `news`: the Top feed with topics. Caption idea: "Top, Latest and This week from Hacker News".
2. `reader`: clean reader copy. "Read the article, not the clutter".
3. `comments`: discussion with foldable replies. "Follow the discussion".
4. `foryou`: on-device ranking. "For you, learned on your phone".
5. `library`: Read later and Read. "Save for later, read offline".
6. `settings`: theme and density (optional).

All sets show the invented stories and generated pictures of `docs/play/demo`, never a real site. The files to upload
are in `store/ios/screenshots/`: `iphone-6.3in`, `iphone-6.9in` (from the `ios.yml` artifacts) and `ipad-13in` (on its
side, with the discussion beside the list, made by `scripts/ipad-store-screenshots.sh`). RGB, no alpha.

### Required sizes (App Store Connect screenshot specifications, fetched 2026-12-12)
| Set | Simulator | Pixels | Status |
|---|---|---|---|
| iPhone with Dynamic Island, medium (listed as the required iPhone size) | iPhone 18 Pro (what `ios.yml` uses) | 1206 x 2622 | CI artifact `ios-screenshots` on every iOS run |
| iPhone 6.9" (Dynamic Island, large) | iPhone 18 Pro Max | 1320 x 2868 | `store/ios/screenshots/iphone-6.9in` |
| iPad 13" (required: the app is universal, `TARGETED_DEVICE_FAMILY "1,2"`) | iPad Pro 13-inch (M5) | 2064 x 2752 | `docs/screenshots/ipad/ipad-13-news.png` (news only, task 845); take the other screens with the same simulator |

Upload both iPhone sets so the listing is complete under either reading of Apple's rules.

**Alpha channel:** every PNG from `xcrun simctl io screenshot` in `docs/screenshots/` is RGBA, and App Store
Connect refuses screenshots with an alpha channel. Flatten before upload, e.g. on a Mac:
`for f in *.png; do sips -s format jpeg -s formatOptions 95 "$f" --out "${f%.png}.jpg"; done`
(or Python Pillow `Image.open(f).convert("RGB").save(...)`).
Status bar is already 9:41 / full battery (the script overrides it).

## App Review notes (draft for the submission row #241)
```
Code7 Tech Updates is a native reader for Hacker News built with Kotlin Multiplatform and Compose. It is more than
a wrapper around a website: it keeps offline reader copies of articles (background download of the top stories),
a Read later and Read library on the device, and an on-device "For you" ranking that learns from what the user
opens and saves. No account is needed; there are no ads, purchases or analytics. Comments are shown read-only from
Hacker News, a moderated public site; the app has no posting. Links open in Safari View Controller.
User-generated content controls (guideline 1.2): every comment has a "..." button (or long-press) in the
discussion screen with "Report comment", "Hide comment" and "Block <user>". Reports go to support@agent7jacob.com
(pre-filled email) and the comment can also be flagged on Hacker News; reporting hides the comment on the device.
Blocked users are managed in Settings > Comments > Blocked users, where each can be unblocked.
```
Guidelines to watch: 4.2 (minimum functionality: the native features above), 1.2 (UGC, see the age-rating section),
5.2.2 (third-party content: credits in the description and in Settings > About).

## Open items before entering this in App Store Connect
1. ~~Jacob approves or edits the text above (name, subtitle, keywords, description).~~ Approved as drafted (N118).
2. ~~Fix the in-app privacy link (404) and add the iOS paragraph to the privacy policy.~~ Done in task 1004.
3. ~~Decide App Privacy.~~ Conservative answer chosen (N118); `PrivacyInfo.xcprivacy` updated to match (task 242).
4. ~~Decide on the UGC report/hide option (guideline 1.2).~~ Jacob picked "add it" (N126): report / hide / block comments, task 1116. The 1.0.0 build must include it.
5. ~~Produce the 6.9" iPhone set and the iPad 13" set, flattened to RGB.~~ Done in tasks 1005/1089: `ios.yml` artifacts
   `appstore-iphone-6.3in-1206x2622`, `appstore-iphone-6.9in-1320x2868`, `appstore-ipad-13in-2064x2752` (newest: run 49062033207).
6. Upload build 1.0.0 with `ios-release.yml` (`-f version=1.0.0`) once #1116 is merged: a store upload, so only with Jacob's OK.
7. Jacob enters the listing from the agent's checklist (copy buttons + screenshot zips), attaches a screen recording made on
   his iPhone (Apple asked Fan Deck for one under guideline 2.1), and submits (#241).

## Answers for App Review (guideline 2.1 "Information Needed", asked of Fan Deck on 2026-12-14)
Apple's first reply to Fan Deck asked for a screen recording on a physical device plus purpose, setup, services, regions
and content rights. Pasting these answers into App Review Information > Notes (and attaching the recording) should spare
Tech Updates that round trip. Fill in [MODEL], [VERSION] and the build number first. Keep the text under 4,000 characters.
```
1. SCREEN RECORDING
Attached: recorded on an iPhone [MODEL] running iOS [VERSION], build 1.0.0 ([BUILD]) from TestFlight. It starts at app launch and shows the news feed with its topic filters and search, a reader copy of an article, saving a story for later and marking one read, the Library, the Hacker News discussion with the comment menu (Report, Hide, Block), For you and Settings. There is no account registration, login or paid content, so there are no such flows to show.

2. PURPOSE AND AUDIENCE
Code7 Tech Updates is a free reader for Hacker News for people who follow technology news. It lists the current Top, Latest and This week stories, opens a clean reader copy of each article that also works offline, keeps Read later and Read lists on the device, and ranks a For you list with a small model that runs only on the device. No ads, purchases or analytics.

3. SETUP AND MAIN FEATURES
No login, setup or sample data is needed.
- News: Top, Latest and This week stories; filter by topic or search.
- Tap a story: reader copy of the article with a progress bar, or open the original page (Safari View Controller).
- Discussion: the Hacker News comments, read-only, with foldable replies. Each comment's menu offers Report comment (an email to support@agent7jacob.com, or "Flag on Hacker News"), Hide comment and Block the author; blocked users are managed in Settings.
- Swipe a story to save it for later or mark it read; Library shows both lists.
- For you: on-device ranking that learns from what is opened, read or saved; reset in Settings.
- iPad: a sidebar and the discussion beside the list; upright, the discussion opens in a sheet.
- Settings: theme, density, pictures, background downloads, blocked users, privacy policy, credits.

4. EXTERNAL SERVICES
- Algolia Hacker News Search API (public): stories, comments and search.
- Jina Reader (r.jina.ai): reader text of the linked article.
- DuckDuckGo icon service: small site icons.
- The linked websites themselves: the preview picture (og:image) that each page names for sharing; can be switched off in Settings.
Images inside an article load from the sites that host them. The developer runs no server and receives no user data.

5. REGIONS
The app works the same in every country or region; nothing is region-specific.

6. CONTENT AND RIGHTS
Stories and comments are public Hacker News content, shown with their author and a link to the original discussion; article text is fetched on demand from the publisher's page for reading only and belongs to its publisher. The app is not affiliated with Y Combinator or Hacker News; credits are in the description and in Settings > About.

7. USER-GENERATED CONTENT (GUIDELINE 1.2)
The only user-generated content is Hacker News comments, shown read-only; the app has no posting. Users can report a comment (email or Hacker News flag), hide it, and block its author; Hacker News itself is moderated.
```
