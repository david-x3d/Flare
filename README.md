# Flare

Flare is a native Android speed test app (Kotlin, Jetpack Compose, Material 3 Expressive). One tap measures ping, jitter, download and upload against Cloudflare's speed test endpoints.

## Features

- **One test, no modes** – it adapts to the connection: it stops as soon as the reading is stable and adds connections on fast lines
- **The screen is the gauge** – colour rises like a tide with the current speed
- **Results that open up** – tap Download, Upload or Ping and the card pops up to the full screen with the course of the test, peak, stability, ping under load, typical transfer times and what the connection is good for
- **History** – averages and bars for every metric, period and network filters, swipe to delete with undo, CSV export; stored only on the device
- **Colour schemes** – Lime (default), Ocean, Berry, Lavender, Sun, Ember, Mono and the wallpaper colours of Android 12+, each in light and dark
- **Gentle on mobile data** – at most 75 MB per test on mobile networks (600 MB otherwise); switching networks stops the test
- Spring-based motion, haptics, launcher shortcuts, edge-to-edge, predictive back, layouts for landscape and tablets, large fonts and TalkBack
- English and German

## How the measurement works

Everything runs against `https://speed.cloudflare.com`:

| Phase | Request | Result |
|---|---|---|
| Ping | up to 20 × `GET /__down?bytes=0` after a warm-up, at most 3 s | median = ping, mean difference between neighbouring samples = jitter |
| Download | parallel `GET /__down?bytes=N` streams for 5–10 s (3–6 s with the mobile data limit) | bytes over time after the warm-up |
| Upload | parallel `POST /__up` streams, same rules | same |

The first moment of each transfer does not count, because TCP needs time to reach full speed. A phase ends when the reading is stable, the time is up or the data limit is reached. Pings keep running during the transfers and show how much the connection slows down under load. The numbers live in [`TestPlan`](app/src/main/java/dev/flare/speedtest/domain/TestPlan.kt), the base URL in [`CloudflareEndpoints`](app/src/main/java/dev/flare/speedtest/data/network/CloudflareEndpoints.kt).

> Flare is **not affiliated with Cloudflare**. The measurement endpoints are not documented as a stable API and may change or disappear at any time; Flare then shows a clear error message.

## Tech stack

Kotlin · Jetpack Compose · Material 3 Expressive · MVVM with `ViewModel` + `StateFlow` · Navigation Compose · OkHttp · Room · DataStore · Coroutines/Flow · Gradle version catalog · minSdk 26, target/compile SDK 37

The typeface is [Google Sans Flex](https://fonts.google.com/specimen/Google+Sans+Flex) (SIL Open Font License 1.1). Brand assets are in [`docs/branding`](docs/branding).

## Install

Download the `Flare-….apk` file from the [latest release](https://github.com/david-x3d/Flare/releases/latest) and open it on your phone. Requires Android 8.0 (API 26) or newer. The release also includes a `.sha256` checksum file.

## Build

**Requirements:** JDK 17+ (21 recommended) and the Android SDK with platform 37 (`sdkmanager "platforms;android-37.0" "build-tools;37.0.0"`). Point Gradle at the SDK via `ANDROID_HOME` or a `local.properties` file with `sdk.dir=/path/to/sdk` (not committed).

```bash
git clone https://github.com/david-x3d/flare.git
cd flare
./gradlew assembleDebug     # build the debug APK
./gradlew test              # run the unit tests
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Install it on a connected device or emulator:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

An emulator run in CI (`.github/scripts/emulator_check.py`) also starts the minified app, runs two tests and walks through every page. The tests include pure unit tests, the engine against a local `MockWebServer`, ViewModel tests, a contrast check of every colour scheme and headless Compose renderings (Robolectric) that write screenshots to `app/build/screenshots`. `FLARE_LIVE_TEST=1 ./gradlew testDebugUnitTest --tests '*LiveSpeedTest'` runs one small test against the real servers.

[GitHub Actions](.github/workflows/android.yml) runs the tests and lint on every push and attaches a **preview APK** (`./gradlew assemblePreview`): the release build under its own id, so it installs next to the released app. It is signed with a debug key and not meant for distribution.

## Releases / Signing

Release builds are signed only if signing values are available; without them `assembleRelease` still works and produces an unsigned APK. Never commit the keystore or its passwords.

Create `keystore.properties` in the project root (it is git-ignored):

```properties
storeFile=/path/to/your-release.jks
storePassword=...
keyAlias=...
keyPassword=...
```

Alternatively set the environment variables `FLARE_STORE_FILE`, `FLARE_STORE_PASSWORD`, `FLARE_KEY_ALIAS` and `FLARE_KEY_PASSWORD`. Then run `./gradlew assembleRelease` and verify with `apksigner verify --verbose --print-certs app/build/outputs/apk/release/app-release.apk`.

Pushing a tag like `v3.0.0` lets [GitHub Actions](.github/workflows/release.yml) build, sign and publish the release with the text of [`RELEASE_NOTES.md`](RELEASE_NOTES.md). It needs the repository secrets `FLARE_KEYSTORE_BASE64` (`base64 -w0 your-release.jks`), `FLARE_STORE_PASSWORD`, `FLARE_KEY_ALIAS` and `FLARE_KEY_PASSWORD`.

Keep your keystore backed up: updates of an installed app must be signed with the same key.

## Project structure

```
app/src/main/java/dev/flare/speedtest/
├── domain/   models, statistics, quality ratings, test plan, repository/engine interfaces
├── data/
│   ├── network/   Cloudflare engine (OkHttp), endpoint constants, ConnectivityManager monitor
│   ├── db/        Room database for the history
│   ├── settings/  DataStore settings
│   └── repo/      repository implementations
└── ui/
    ├── theme/       colour schemes, typography, bouncy motion scheme
    ├── components/  shared controls, spring effects, formatting
    ├── test/        start, running and result stages, card details, ViewModel
    ├── history/     history screen + ViewModel
    ├── settings/    settings screen + ViewModel
    └── navigation/  NavHost and the page of a saved test
```

## License

[MIT](LICENSE)
