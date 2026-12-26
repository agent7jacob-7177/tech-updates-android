# Play listing pack: Code7 Tech Updates (task 255)

| File | What it is |
|---|---|
| `listing.md` | App name, short and full description (with character counts), category, tags, contact, privacy URL, and a claims-to-code audit |
| `data-safety.md` | Code audit (hosts, permissions, storage, third-party content) and the Data safety form answered question by question |
| `content-rating.md` | IARC questionnaire answers with reasons and the expected rating |
| `privacy-policy.md` | Plain-English privacy policy, consistent with `data-safety.md` |
| `feature-graphic.png` | 1024x500 RGB PNG feature graphic |
| `feature-graphic.html` | Source for the feature graphic (render with headless Chromium at 1024x500); uses `fonts/` |
| `fonts/` | Copies of the app's Inter and JetBrains Mono fonts (SIL OFL, see `docs/licenses/`) used by the HTML |
| `icon-512.png` | 512x512 RGBA PNG of the adaptive launcher icon (background `#4F46E5` + white three-line foreground, full bleed, no mask) |


Open items for the owner are marked `UNVERIFIED` in the files. The main ones: `allowBackup` is true, and the Data safety answers rest on a judgement about third-party API traffic (see `data-safety.md` section 4).

## Store screenshots with invented stories (task 2110)

The phone screenshots in `screenshots/phone/` show an invented world: no real story, site, headline, article,
person or favicon. Everything it needs is in `demo/`:

| File | What it is |
|---|---|
| `demo/stories.json` | The invented stories (sites end in `.example`, a reserved domain), their ages (`hoursAgo`) and, for most, the prompt and seed of their picture |
| `demo/images/<id>.jpg` | The generated 1200x630 pictures |
| `demo/art.py` | Makes the pictures: FLUX.2 [klein] 4B in a local ComfyUI on `:8188`. `python3 docs/play/demo/art.py [id ...]` (all stories with an `art` entry, or only the given ids) |
| `demo/article.md`, `demo/comments.json` | The article and the comment tree of story 9001 |

To make the screenshots, start an emulator or connect a phone and run `scripts/store-screenshots.sh [adb-serial]`. It
builds and installs the debug and test APKs, puts the device at 1080x1920, 440 dpi with a demo-mode status bar (12:00,
full battery and Wi-Fi, no notifications), runs the androidTest class `StoreScreenshots` (`app/src/androidTest`) with
`-e storeScreenshots true`, converts the PNGs to RGB without alpha, writes `screenshots/phone/` and `CHECK.txt`, and
resets demo mode, size and density, also on failure. Without that argument the class is skipped, so the normal
emulator CI job does not run it. The test serves the stories through canned HTTP and a Coil fetcher; a request for
anything else fails the test. The demo files are test assets only (`assets.srcDir`), never part of the app.
`STORE_SET=tablet7` and `STORE_SET=tablet10` make the tablet sets the same way (task 2233): 1440x2560 upright, and
2560x1440 on its side with the discussion beside the list; use a tablet AVD for `tablet10`.
Look at every PNG afterwards.

The two blogs a fresh install follows (`StarterSources.makers`) stay followed in the invented world and have no posts
there: no website answers on Android (`NoFeeds`), an empty feed on iOS. So the pictures hold no real post, and News
looks as a fresh install does, with the "Sites" chip and without rank numbers (task 2622). The committed pictures are
from before sources.

### iPhone and iPad (task 2236)

`scripts/ios-screenshots.sh` (run by the `ios` workflow, see `docs/IOS_RELEASE.md`) starts the debug app with
`-demoWorld docs/play/demo`. `iosApp/iosApp/DemoWorld.swift` then answers every request of the app from these files,
teaches For you with four opened stories and saves four stories for the Library. A request for anything else fails the
script. The file is inside `#if DEBUG`, so release builds do not contain it.
