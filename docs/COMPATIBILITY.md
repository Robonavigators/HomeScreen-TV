# Compatibility

- Source minimum Android API 26 (Android 8), compile/target 34, native Java/XML upstream. This is a build target, not a physical compatibility guarantee.
- Android TV/Google TV: emulator test target. Samsung Tizen, LG webOS and Roku are not Android APK targets. Fire TV and vendor-restricted launchers are unverified.
- Package visibility limits app listing. Storage uses internal data volume and the system picker; per-app usage, protected files and temperatures may be unavailable. Network DNS test is explicit and shows resolution time, not latency or loss; actual signal and packet-loss measurement are not implemented yet.
- No Home Assistant dependency. No persistent connection, data upload, or automatic ADB operations.
- Benchmarks must name the image and environment; emulator timing is not a physical television benchmark. Original upstream CI is separate from HomeScreen TV CI.
