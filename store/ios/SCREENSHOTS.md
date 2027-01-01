# App Store pictures

Replaces the picture list under "Screenshot plan" in `LISTING.md` from version 1.1.0 on (task 3338). Sizes and the alpha rule there still hold.

| iPhone 6.3" and 6.9" | Made by |
|---|---|
| 1 `news`, 2 `reader`, 3 `comments`, 4 `foryou`, 5 `library` | `scripts/ios-screenshots.sh` (also in every iOS CI run), then `scripts/appstore-flatten.sh`. Its `settings` picture is not used |
| 6 `topics`: Settings > Topics with an own topic, "Night sky" | `scripts/iphone-topics-screenshot.sh` |

iPad 13", on its side: `scripts/ipad-store-screenshots.sh` makes all five (discussion, reader, library, dark, topics).

Every picture shows the invented stories and generated pictures of `docs/play/demo`. A request for anything else fails the scripts. A new or changed picture has to be looked at and listed in `.privacy-binaries` before it can be pushed.

The present set was made on 2027-01-01 from the app code of 0cf8bde (TestFlight 1.1.0 (18)). Every picture was taken again; iPhone `reader` and `comments`, and the 6.9" `library`, came out identical to the 1.0.0 ones, so git shows no change for them.
