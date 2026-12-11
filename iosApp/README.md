# iosApp

The iOS shell around `:shared` (ADR 0002): a SwiftUI `@main` app that hosts `MainViewController()`
full-screen. Bundle id `com.code7.techupdates`, iOS 18.0, iPhone and iPad (all four orientations on iPad).

`project.yml` is the source of truth; `iosApp.xcodeproj` is generated and not committed.

```sh
cd iosApp && xcodegen
xcodebuild -project iosApp.xcodeproj -scheme iosApp -configuration Debug \
  -destination "platform=iOS Simulator,name=iPhone 18 Pro" -derivedDataPath ../build/dd \
  CODE_SIGNING_ALLOWED=NO build
cd .. && scripts/ios-screenshots.sh   # install, open every main screen, screenshot, crash check
```

The "Compile Kotlin framework" build phase runs `./gradlew :shared:embedAndSignAppleFrameworkForXcode`
(needs a JDK on the PATH or in `JAVA_HOME`). Launch with `-screen <route>` (`news`, `foryou`, `library`,
`settings`, `story/<id>`, `comments/<id>`) to open a screen directly.

The app icon and launch image come from the Android launcher artwork: `python3 scripts/ios-icons.py`.

Signed Release builds go to TestFlight through `.github/workflows/ios-release.yml` (tag `ios-vX.Y.Z`);
secrets and steps: `docs/IOS_RELEASE.md`.
