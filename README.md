# tech-updates-android

[![CI](https://github.com/agent7jacob-7177/tech-updates-android/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/agent7jacob-7177/tech-updates-android/actions/workflows/ci.yml)

Code7 Tech Updates — a native Android (Kotlin + Jetpack Compose, Material 3) Hacker News reader.
It is a port of the [Code7 Tech Updates web app](https://agent7jacob-7177.github.io/code7/).

| Feed | Reader | Discussion | For you | Settings |
|---|---|---|---|---|
| ![Feed](docs/screenshots/feed.png) | ![Reader](docs/screenshots/reader.png) | ![Discussion](docs/screenshots/discussion.png) | ![For you](docs/screenshots/for_you.png) | ![Settings](docs/screenshots/settings.png) |

Screenshots are from the Android 15 emulator. The app follows the system theme by default and has a
light and a dark theme, and a Comfortable and a Compact density.

## What it does

- **News:** Top, Latest and This week, filtered by topic, with search. Swipe a story right to save it
  for later, left to mark it read; both can be undone.
- **For you:** stories ranked by a model that learns on the device from what you read. Nothing leaves
  the phone.
- **Reader and discussion:** a reader copy of the article with a progress bar, and the Hacker News
  thread with foldable replies.
- **Library:** Read later and reading history.
- **Offline:** the top stories' articles are downloaded in the background every few hours (on Wi-Fi by
  default), and the feed opens from its last saved copy without a network.
- **Settings:** theme, dynamic colour, density, background downloads, and a reset for the For you model.

Design contract: [`docs/DESIGN_SYSTEM.md`](docs/DESIGN_SYSTEM.md). Architecture and conventions:
[`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md).

## Requirements

- JDK 21 (used to run Gradle; the app targets JVM 17 bytecode)
- Android SDK with platform `android-37` (compileSdk / targetSdk 37), minSdk 26
- No local Gradle install needed — use the included wrapper (Gradle 9.9.3)

Point Gradle at the SDK via `ANDROID_HOME` or a `local.properties` file containing `sdk.dir=/path/to/Android/Sdk`.

## Build & test

```sh
./gradlew assembleDebug        # build the debug APK
./gradlew testDebugUnitTest    # JVM unit tests
./gradlew :shared:testAndroidHostTest  # JVM tests of the shared (KMP) module
./gradlew lintDebug            # Android lint
./gradlew ktlintCheck          # Kotlin style (ktlintFormat to auto-fix)
./gradlew detekt               # static analysis (config/detekt/detekt.yml)
```

All checks at once:

```sh
./gradlew assembleDebug lintDebug :shared:lintAndroidMain ktlintCheck detekt testDebugUnitTest :shared:testAndroidHostTest koverVerifyDebug verifyRoborazziDebug compileDebugAndroidTestKotlin
```

On-device tests (smoke and accessibility checks) need a running emulator or device:

```sh
./gradlew connectedDebugAndroidTest
```

### UI and screenshot tests

Compose UI tests and [Roborazzi](https://github.com/takahirom/roborazzi) screenshot tests run on the
JVM with Robolectric (no emulator) as part of `testDebugUnitTest`, which compares screenshots with the
goldens in `app/src/test/screenshots`. After an intended UI change, re-record and commit them:

```sh
./gradlew recordRoborazziDebug
```

On a mismatch, comparison images are written to `app/build/outputs/roborazzi` (CI uploads them as the
`screenshot-diffs` artifact). Goldens are recorded on Linux x86_64, like CI; other platforms may render
slightly differently.

Dependency versions live in `gradle/libs.versions.toml`.

## License

[MIT](LICENSE)
