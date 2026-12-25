# Contributing

Keep the Java/XML launcher lightweight. Scope changes to one problem. Test with JDK 17 and SDK 34, and verify remote navigation and restore behavior where applicable. Report TV model, OS and reproducible steps without sharing IPs, logs with credentials or private files. No privileged or destructive test on a real device without its owner's consent. Follow upstream attribution; contributions cannot finalize new project license terms.

## Development releases

Routine commits run the full development checks and retain their APKs as Actions artifacts. Do not publish a new release for minor fixes, documentation, branding, or other small commits. Group changes into meaningful tested development milestones. To publish one, use a main commit whose message starts with `[release] `, or run Android development checks on main with `publish_release` explicitly enabled. Both require successful build and TV-emulator checks and checksum verification. These are development builds, not stable releases; stable publication and final license approval remain separate owner decisions.
