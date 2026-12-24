# HomeScreen TV

**Your TV. Your control.**

A native, TV-first launcher and management toolkit by Robonavigators, based on the [CleanYourTV](https://github.com/Gathin23/cleanyourtv) launcher by Gathin and its contributors. Created by Rayyan Sharfaz Sait, one of the founders of Robonavigators.

**Development status:** Phase 1 / MVP in progress. Not a stable release. Successful main builds may be published automatically to GitHub Latest as explicitly labeled debug-signed development releases after build, lint, unit tests, TV emulator navigation, and exact APK installation/launch checks pass. No physical TV compatibility or performance claim is made until measured. The final license for newly authored Robonavigators code awaits owner approval; see [LICENSE-STATUS.md](LICENSE-STATUS.md).

## Install from your Android phone or directly on TV

[**Download HomeScreen TV (optimized APK)**](https://github.com/Robonavigators/HomeScreen-TV/releases/latest/download/HomeScreen-TV-dev-optimized.apk) · [All releases and checksums](https://github.com/Robonavigators/HomeScreen-TV/releases/latest)

On an Android TV / Google TV that supports sideloading, use a TV browser or a downloader app to open the APK link, then follow Android's installation prompt. Alternatively, download the APK on your phone and transfer it to the TV. See the [remote-only installation guide](docs/INSTALL.md) for steps, compatibility, updates and safe recovery.

**Phone installer:** [Download the HomeScreen TV Installer for Phone APK](https://github.com/Robonavigators/HomeScreen-TV/releases/latest/download/HomeScreen-TV-Installer-for-Phone.apk) when the companion is published. It uses explicitly authorized USB ADB (OTG/device port), or an already-enabled authenticated legacy network ADB endpoint, to download, verify and install only this launcher. See [Phone installer](docs/PHONE-INSTALLER.md). Physical USB/TV pairing is not yet validated.

The APK is a development build, not a firmware image or stable release. Keep your stock launcher installed. Actual physical TV compatibility has not yet been verified.

## What is implemented in this development candidate

- Original native Java/XML CleanYourTV launcher, app grid/dock, focus, reordering, settings, themes and clock.
- A separate package (`com.robonavigators.homescreentv`), original branding, and TV Control via Launcher settings or the Home settings menu (hold OK on the gear).
- TV Control: visible launchable apps, system/user filtering, package and version details, app launch and system app information; local internal storage and selected-file metadata; system information, RAM, display and uptime; local network status, routes, DNS and an explicit DNS-resolution test.
- Native controls, no mandatory cloud or smart home. Unsupported readings are labeled unavailable.

The development build does not disable system apps, enable ADB, clear other apps' caches, install APKs or take over Home automatically. Full debloating, an on-TV APK installer, secure companion/file transfer and optional Home Assistant are later milestones, not implemented features. Storage is read-only and limited to Android's supported APIs.

## Build

JDK 17 and Android SDK 34, minimum Android 8.0 (API 26), using the checked-in upstream Gradle wrapper. GitHub Actions produces debug development artifacts, tests/lints, and separately attempts Android TV emulator navigation and benchmark capture. The optimized development variant uses upstream debug signing, not a production signing key.

```sh
cd launcher
./gradlew testDebugUnitTest lintDebug assembleDebug
```

Try the app as a normal launcher activity first on a test TV. Do not disable or uninstall the stock launcher. See [Recovery](docs/RECOVERY.md) before changing default Home.

## Attribution

The upstream source is pinned to [`2e51b292`](https://github.com/Gathin23/cleanyourtv/tree/2e51b2920d3c1162cdc1cbbcb760ff745a34e29a). Upstream remains MIT. Original notices and separately licensed fonts/icons are retained in `licenses/`; see [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md). This project is independent and not endorsed by CleanYourTV, Android TV manufacturers, Google or Apple.

[Development roadmap](ROADMAP.md) · [Compatibility](docs/COMPATIBILITY.md) · [Contributing](CONTRIBUTING.md) · [Security](SECURITY.md)
