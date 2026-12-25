# Install HomeScreen TV

Install the app itself, not TV firmware. No laptop, USB debugging, ADB or terminal is needed for a normal APK installation on a device that permits sideloading.

[Download the latest optimized development APK](https://github.com/Robonavigators/HomeScreen-TV/releases/latest/download/HomeScreen-TV-dev-optimized.apk) · [Release notes and SHA256SUMS](https://github.com/Robonavigators/HomeScreen-TV/releases/latest)

## Using only the TV remote

1. Open an existing TV browser that can download APKs. If your TV has Google Play, an optional alternative is [Downloader by AFTVnews](https://play.google.com/store/apps/details?id=com.esaba.downloader).
2. Open the download URL above in the browser/downloader. Use your phone as the TV's remote keyboard if supported, to avoid typing the entire URL.
3. Open the downloaded `HomeScreen-TV-dev-optimized.apk` file. If Android requests permission, allow installations only from the browser or file manager you chose, then return to the installer. Do not disable Play Protect or override a device administrator or manufacturer block.
4. Confirm **Install** in the system package installer, then open HomeScreen TV from your TV's Apps list. Turn off the install-from-this-source permission when done.

## Using a phone instead

Download the same APK on your phone. Transfer the file to the TV using a trusted local file-transfer app installed on both devices, or a USB storage device if your phone and TV support it. Open the APK using the TV file manager and follow the same system installation prompts. Do not install the APK on your phone expecting it to change your TV.

## Choosing HomeScreen TV as Home (optional)

On first opening HomeScreen TV, if it is not already your default Home app, you will see a one-time optional invitation. **Not now** leaves your current launcher untouched. **Choose default** opens Android's supported Home-role confirmation or Home settings; select HomeScreen TV only if you want it. You can change back through **Launcher settings → Choose default home**. The first-open invitation does not recur once dismissed. Some OEMs do not support this choice. In that case keep using the app normally; do not disable the stock launcher or force a replacement. See [Recovery](RECOVERY.md).

## Updates

This download URL follows GitHub Latest automatically; only checked development builds are published. These builds use a development signing key, which can differ between CI runs. Android requires matching signing certificates for in-place updates. If an install fails due to signature mismatch, do not uninstall automatically: uninstalling removes the app's local preferences. Retain your current installation until you can back up any important settings or knowingly choose a clean reinstall. Stable production signing and an in-app updater are not yet available.

## Compatibility and safety

- Intended for Android TV / Google TV, Android 8.0 or newer; physical devices vary and have not been validated.
- Android TV emulator compilation, navigation, installation and startup checks gate the development release. The manual sideload flow is not tested on physical hardware.
- This is not a Samsung Tizen, LG webOS, Roku, or Apple TV application.
- Download only from the official Robonavigators repository. Review release notes and checksum; never disable security software to force installation.
- See Android's [alternative distribution guidance](https://developer.android.com/distribute/marketing-tools/alternative-distribution) and [TV Play Protect guidance](https://support.google.com/androidtv/answer/12188351).
