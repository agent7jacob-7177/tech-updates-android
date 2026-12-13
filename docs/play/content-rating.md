# Content rating (IARC questionnaire): Code7 Tech Updates

Answers are based on what the app actually shows: a Hacker News reader (story titles, links, points, comment threads written by HN users) and reader copies of arbitrary third-party web articles fetched through Jina Reader (`shared/src/commonMain/kotlin/com/code7/techupdates/data/remote/ReaderApi.kt:130`). The developer curates none of this content. Questionnaire wording changes; match each answer to the nearest current question in Console > App content > Content rating.

Category: **Reference, News, or Educational** (the Console category for news/reader apps). Not a game, not social networking, not a web browser/search app.

| Topic | Answer | Reason |
|---|---|---|
| Violence | No (app-authored content); see note | The app itself contains no violent imagery or text. Third-party articles and HN comments could mention violence, e.g. security or news stories; IARC asks about content in the app, and for aggregated content the "user-generated / unrestricted content" answers below carry that risk. |
| Sexuality / nudity | No | None in app-authored content; same note. |
| Profanity / crude humour | No (app-authored); see note | HN comments and linked articles can contain strong language; app has no filter. |
| Controlled substances (drugs, alcohol, tobacco) | No | None in app-authored content. |
| Gambling / simulated gambling | No | No gambling features (no billing library, no ads). |
| Horror / fear | No | None. |
| User interaction: users can interact or exchange content | **No** | The app has no posting, messaging or accounts; the user cannot send anything to others. (Sharing a story link via the system share sheet, `shared/src/androidMain/kotlin/com/code7/techupdates/ui/common/PlatformActions.android.kt:45-60`, is user-initiated sharing to other apps, not in-app interaction.) |
| User-generated content shown | **Yes (read-only)** | Hacker News comments and story text from HN users are displayed (`shared/src/commonMain/composeResources/values/strings.xml` `comments_*`, `shared/src/commonMain/kotlin/com/code7/techupdates/domain/HnHtml.kt`). The app does not moderate them; users can open them on Hacker News. Answer Yes if the questionnaire asks whether the app displays UGC. |
| Shares the user's current physical location with others | No | No location permission or code. |
| Allows purchase of digital goods | No | No billing library, no purchases, no ads. |
| Unrestricted internet access / web browsing | **Partially / Yes for content, No for browser** | There is no WebView or in-app browser (grep: none). Reader copies show text and images from arbitrary websites, and "Open original" / "Discuss on HN" hand a URL to the user's browser (Custom Tab, `shared/src/androidMain/kotlin/com/code7/techupdates/ui/common/PlatformActions.android.kt:27-34`). The app is not itself a browser. If the questionnaire asks "does the app provide unrestricted access to the internet / web content", answer Yes, because linked pages are arbitrary. |
| Ads | No | No ad SDK. |
| Collects personal data / account | No account | See data-safety.md. Search text and URLs go to third-party APIs, disclosed there. |

## Expected rating

UNVERIFIED (the rating is computed by IARC from the submitted answers; run the questionnaire to get it). Expectation: the "No" answers for violence, sexuality, drugs, gambling and purchases would give the lowest tier (ESRB Everyone, PEGI 3, USK 0). Answering Yes to "displays user-generated content / unrestricted web content" typically lifts it to a **Teen / PEGI 12 / USK 12** type result because the content is unfiltered. Plan the listing and the Target audience form for **13+ / 18+ (not children)**; do not select any Families option.

Target audience and content (separate Console form): choose age groups 13-15, 16-17, 18+ (not under 13), because the app shows unmoderated third-party text and links. Not designed for children and not enrolled in Families.
