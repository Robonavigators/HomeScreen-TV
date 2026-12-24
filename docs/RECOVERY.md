# Recovery and launcher safety

The development APK can run as an ordinary TV app; it declares HOME but does not make itself the default automatically. Keep the original launcher enabled. Select the intended Home app through the TV's supported Settings where available; manufacturer restrictions vary. If a device does not offer a supported Home chooser, use the app in ordinary launch mode, not a forced replacement. To restore use the original Home app in Settings, then uninstall only HomeScreen TV if desired. If Settings or the original Home cannot be reached, follow the device manufacturer's recovery instructions. No shell-based package changes are shipped or executed by this MVP.

Future ADB management will require explicit authorization, a read-only preflight, original state capture, validated package lists scoped to the exact firmware, a preview and user confirmation, per-step verification, and safe, tested rollback. Unknown or critical system packages stay untouched.
