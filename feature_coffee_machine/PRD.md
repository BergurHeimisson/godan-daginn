# PRD: Coffee Machine Status Monitor

## Problem Statement

The user wants to know at a glance whether their coffee machine is turned on or off, without leaving their desktop app or opening the Meross mobile app. The coffee machine is plugged into a Meross smart plug, and the user wants a cloud-based integration that shows this status directly on the main screen of their HelloBergur Swing application. The local LAN protocol was rejected because obtaining the required device key itself requires cloud login, making a "cloud-free" approach impractical.

## Solution

Add a coffee machine status indicator to the main screen of the HelloBergur app. The user logs in with their Meross cloud account (email + password), the app retrieves the list of devices from the Meross cloud API, the user selects which device is the coffee machine, and the app displays its on/off state with color-coded text. Status is checked automatically on startup and manually via a refresh button. Auth token and selected device are stored in Java Preferences. A dedicated settings dialog allows login, device selection, logout, and reconfiguration.

## User Stories

1. As a user, I want to see whether my coffee machine is turned on or off on the main screen, so that I don't have to walk to the kitchen or check another app.
2. As a user, I want to log in with my Meross email and password, so that the app can access my devices via the Meross cloud.
3. As a user, I want the app to automatically list all my Meross devices after login, so that I can select the correct one without knowing UUIDs or IP addresses.
4. As a user, I want to select which device is my coffee machine from a list, so that the app monitors the correct plug.
5. As a user, I want my auth token and device selection saved across app restarts, so that I only configure it once.
6. As a user, I want the status to be checked automatically when the app starts, so that I see the current state immediately.
7. As a user, I want a refresh button next to the status text, so that I can manually re-check the coffee machine state on demand.
8. As a user, I want to see "Checking..." while the app queries the device, so that I know a refresh is in progress.
9. As a user, I want the refresh button to be disabled during a status check, so that I don't trigger multiple simultaneous queries.
10. As a user, I want the status text to be green when the machine is on and red when it's off, so that I can tell the state at a glance.
11. As a user, I want to see "Coffee machine unreachable" in gray when the device can't be contacted, so that I know the issue is connectivity or auth, not the machine itself.
12. As a user, I want the device name shown alongside the on/off status, so that I can confirm which device is being monitored.
13. As a user, I want a settings dialog accessible from the menu, so that I can re-login, change device, or log out.
14. As a user, I want the settings dialog to show my current account email when logged in, so that I know which account is active.
15. As a user, I want a "Log Out" button in settings, so that I can clear my credentials and switch accounts.
16. As a first-time user, I want the settings dialog to open automatically on first launch, so that setup is straightforward.
17. As a user, I want the app to handle expired auth tokens gracefully, so that I'm prompted to re-login rather than seeing cryptic errors.
18. As a user, I want all network operations to time out after 10 seconds, so that the app doesn't hang indefinitely.
19. As a user, I want network operations to run on a background thread, so that the UI stays responsive during login, device listing, and status checks.
20. As a user, I want the app to store my auth token (not my raw password), so that my credentials are handled safely.

## Implementation Decisions

### Modules

Four modules will be built or modified:

- **MerossCloudClient** (new, replaces MerossDevice) — Deep module encapsulating all Meross cloud API communication. Handles HTTPS login (`/v1/Auth/signIn`), device list retrieval (`/v1/Device/devList`), and MQTT-based device status queries via Eclipse Paho. Interface: `login(email, password)` returns auth credentials; `listDevices(token)` returns device list; `queryStatus(token, deviceUuid)` returns on/off/unreachable. All JSON parsing uses Gson.
- **CoffeeStatusPanel** (existing, minor updates) — Swing JPanel containing the status JLabel and refresh JButton. Owns the presentation logic: color mapping (green/red/gray), loading state, and text formatting. Delegates all network calls to MerossCloudClient via SwingWorker. Update ToggleState reference from MerossDevice to MerossCloudClient.
- **CoffeeSettingsDialog** (existing, reworked) — JDialog for configuration. When logged out: shows email + password fields and a "Log In" button. When logged in: shows current email, selected device, and a "Log Out" button. After login: populates device list for selection. Save button persists auth token + selected device to Java Preferences.
- **HelloBergurApp** (modified) — Integrates CoffeeStatusPanel into the main content pane. Adds "Settings > Coffee Machine" menu item. Uses MerossCloudClient for startup status check. Handles token expiry by showing "unreachable" and prompting re-login.

### Protocol

- HTTPS POST to Meross cloud API for login and device listing
- Login payload includes email, password, encrypted with API signing
- MQTT connection to Meross broker for device status queries (Eclipse Paho client)
- Auth token, user ID, and user key stored for MQTT message signing
- 10 second timeout on all network and MQTT operations

### Persistence

- Java Preferences API (existing pattern) for: auth token, user ID, user key, device UUID, device name
- No config files, no database
- Token stored in plaintext (acceptable — token-based, not raw password, can be revoked)

### Dependencies Changed

- `com.google.code.gson:gson` (keep) — JSON parsing
- `org.eclipse.paho:org.eclipse.paho.client.mqttv3` (add) — MQTT client for Meross cloud
- `org.jmdns:jmdns` (remove) — no longer needed

Both runtime dependencies bundled into the fat jar via maven-shade-plugin.

### Architectural Decisions

- Cloud API instead of local LAN — local protocol requires a device key that can only be obtained via cloud login anyway, making cloud-free impractical
- Manual refresh only, no background polling — keeps the app simple
- Store auth token, not raw password — token can be revoked; avoids storing credentials
- Separate MerossCloudClient class — clean separation of concerns; cloud API + MQTT protocol is non-trivial
- Gson for JSON parsing — Meross API responses are complex nested JSON
- One-time device selection — settings dialog available if user needs to change

## Testing Decisions

### What makes a good test

Tests should verify external behavior through the module's public interface, not internal implementation details. A test should break only when the module's contract changes, not when internal code is refactored. Mock external dependencies (HTTP, MQTT) at the boundary, not within the module.

### Modules to test

All four modules will have tests:

- **MerossCloudClient** — Test login (mock HTTP responses), test device list parsing, test status query result mapping, test timeout/error handling, test auth failure detection. Highest-value test target since it contains the cloud API protocol logic.
- **CoffeeStatusPanel** — Test that the label text and color update correctly for each state (on/off/unreachable/checking). Test that the refresh button disables during loading and re-enables after.
- **CoffeeSettingsDialog** — Test that Preferences are read on open and written on save. Test logged-in vs logged-out UI state. Test first-run detection logic.
- **HelloBergurApp** (integration) — Test that CoffeeStatusPanel is present in the content pane. Test that the Settings menu item exists.

### Prior art

Existing tests from the local approach (19 tests) will be rewritten for the cloud approach using the same JUnit 5 + AssertJ framework.

## Out of Scope

- Controlling the coffee machine (turning it on/off remotely) — read-only monitoring only
- Background polling or auto-refresh on a timer
- Support for non-Meross smart devices
- Local LAN protocol communication
- Energy monitoring or usage statistics from the smart plug
- Notifications or alerts when the machine changes state
- Multi-user or multi-machine monitoring (one device at a time)

## Further Notes

- The Meross cloud API is undocumented but well-understood from open-source libraries. The protocol has been stable for years.
- Device status queries require MQTT, not just HTTP. The Eclipse Paho MQTT client handles the broker connection. The exact MQTT topic/payload format should be verified against open-source implementations (e.g., meross-iot Python library).
- The Meross API has regional servers (EU, US, etc.). The EU endpoint (`iotx-eu.meross.com`) is the default. If login fails, the user may need to try a different region — this could be added as a settings option in a future iteration.
- Auth tokens expire periodically. The app detects auth errors, clears the saved token, and shows "unreachable" — the user re-logins via settings.
