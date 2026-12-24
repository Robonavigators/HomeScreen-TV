# HomeScreen TV Installer for Phone

Android phone companion for installing HomeScreen TV without a laptop.

1. Install [HomeScreen TV Installer for Phone](https://github.com/Robonavigators/HomeScreen-TV/releases/latest/download/HomeScreen-TV-Installer-for-Phone.apk) on your Android phone once the companion build is published.
2. Enable USB debugging on your own TV using its developer settings. Wired ADB requires a real USB device/debug port on the TV and USB host/OTG support on the phone; ordinary TV USB-A ports are generally hosts, not ADB device ports. Never connect two USB-A host ports together.
3. Connect the correct data cable, choose **Connect with USB**, allow Android USB access on the phone, and authorize the RSA prompt on the TV. For TVs that already expose authenticated legacy ADB over a trusted private Wi-Fi network, enter the TV's IP and port instead. USB debugging alone does not necessarily enable ADB over Wi-Fi.
4. Confirm the displayed Android TV model and SDK, then choose **Download & install on TV**. The companion downloads the optimized Latest APK from the official repository and checks its SHA-256 and package ID before transfer. It verifies package installation, removes its own temporary file when possible, and leaves other apps and system settings untouched.
5. Disconnect and disable TV debugging when finished.

## Limitations

- Android phone and Android TV 8+; no iOS version. Actual physical USB, network debugging and TV models require hands-on validation.
- Legacy ADB over Wi-Fi is unencrypted. Use only your own trusted local network, no port forwarding. Newer pairing-code TLS wireless debugging is not supported in this MVP. No automatic pairing, network scanning or debugging enablement.
- Development signing can vary between GitHub runs. If Android rejects an update because of its signing certificate, the installer reports the failure and never uninstalls your launcher. Stable signing needs owner approval.
- Interruption can leave a temporary APK on the TV in /data/local/tmp; cleanup is attempted after each transfer. No factory reset, stock launcher replacement or arbitrary command interface.
- Internet access is needed on the phone to fetch the GitHub APK. The TV itself can be offline when connected by USB. The installed launcher remains offline-capable.
- Tests cover the scripted ADB transport/packet validation, TV identity checks, scoped install and failure responses, not real USB hardware.

References: [Android Debug Bridge](https://developer.android.com/tools/adb), [USB host](https://developer.android.com/develop/connectivity/usb/host), [ADB protocol](https://android.googlesource.com/platform/packages/modules/adb/+/refs/heads/android14-release/protocol.txt), [sync protocol](https://android.googlesource.com/platform/packages/modules/adb/+/refs/heads/android13-mainline-art-release/SYNC.TXT).

The cryptography helper is from [AdbLib](https://github.com/cgutman/AdbLib/tree/d6937951eb98557c76ee2081e383d50886ce109a) by Cameron Gutman, BSD-3-Clause. Its unchanged source and license are bundled in the installer. No GPL code was imported.
