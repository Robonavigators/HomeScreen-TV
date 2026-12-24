# Home Assistant on HomeScreen TV

Open **Home Assistant** from the launcher's gear menu, launcher settings, or TV Control.

1. Ensure the TV can reach your own Home Assistant server.
2. In your Home Assistant user profile, create a long-lived access token. Use a dedicated non-admin account with the minimum permissions your setup supports. Do not share the token in chat or commit it to this repository.
3. On the TV, select **Connect to Home Assistant** and enter the server origin (e.g. `https://homeassistant.example:8123`) and token. Use the TV remote/keyboard.
4. If your server is local-only and uses HTTP, explicitly enable the trusted LAN HTTP option and enter its private IPv4 address (e.g. `http://192.168.1.12:8123`). HTTP is unencrypted, so other devices on that network could see the token; use HTTPS wherever possible. No public HTTP addresses, HTTP hostnames, redirects or certificate bypasses are accepted.
5. Select an individual available light or switch. Confirm the intended on/off action; the TV calls the corresponding Home Assistant service and reads the entity state back. Refresh if the state does not yet match.
6. Use **Forget connection** to remove the stored server/token from the TV; revoke the token in Home Assistant as well if no longer needed.

The panel retrieves the server's state list only while the panel is open and filters it to light/switch entities locally. It does not send telemetry, automatically discover servers, change settings, run automations, control locks/alarms, or contact Home Assistant during Home startup. It uses the platform Android Keystore to encrypt the saved token, normal HTTPS certificate validation, no redirect forwarding, bounded requests, and fixed per-entity service paths. Private HTTP is opt-in for local compatibility; the Android manifest permits cleartext transport, while this client confines HTTP to private IPv4 origins and requires explicit consent.

This is a development integration. CI checks endpoint/service validation, fixture parsing, and remote navigation; real Home Assistant server connection and physical smart-home controls have not yet been validated. No personal server address or token is included.

Reference: [Home Assistant REST API](https://developers.home-assistant.io/docs/api/rest/).
