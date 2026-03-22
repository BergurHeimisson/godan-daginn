# Coffee Machine Status Monitor

## Overview

Display the on/off status of a Meross smart plug (powering a coffee machine) directly on the main screen of the HelloBergur Swing app. Communication uses the Meross cloud API — the user logs in with their Meross account and the app fetches device status over HTTPS.

## Goals & Non-Goals

### Goals
- Show on/off status of the coffee machine on the main screen
- Authenticate via Meross cloud API (email + password)
- Auto-list all Meross devices from the user's account for one-time device selection
- Provide a settings dialog for login, device selection, and logout
- Check status automatically on startup

### Non-Goals
- No remote control (toggle on/off) — read-only status only
- No background polling — refresh is manual only
- No support for non-Meross smart devices
- No local/LAN protocol — cloud API only

## User Flows

### First Run (No Saved Credentials)
1. App launches → settings dialog opens automatically
2. User enters Meross email + password
3. App logs into Meross cloud API, retrieves device list
4. Dialog shows list of devices — user selects the coffee machine
5. Credentials (token) + selected device saved in Java Preferences
6. App queries device status via cloud API and displays result

### Normal Startup (Already Configured)
1. App launches → uses saved auth token to query cloud API
2. Fetches status of saved device
3. Shows "{Device Name} — Your coffee machine is turned on" (green) or "turned off" (red)
4. If API unreachable or token expired → shows "Coffee machine unreachable" (gray)

### Manual Refresh
1. User clicks refresh button (next to status text)
2. Text changes to "Checking..." (loading state)
3. App queries cloud API for device status
4. Updates text to on/off/unreachable result

### Settings Dialog
1. Accessible via menu: Settings > Coffee Machine
2. If logged in: shows current account email, selected device, and a "Log Out" button
3. If logged out: shows email + password fields and a "Log In" button
4. After login: device list populates for selection
5. Save button persists changes to Java Preferences

### Token Expiry
1. If a status query fails with auth error → clear saved token
2. Show "Coffee machine unreachable" on main screen
3. User opens settings, re-enters credentials to get a new token

## Technical Architecture

### Code Structure
- **`HelloBergurApp.java`** — existing main class, adds UI elements for coffee status
- **`MerossCloudClient.java`** (new) — encapsulates Meross cloud API: login, device list, status query
- **`CoffeeStatusPanel.java`** (existing) — color-coded status label + refresh button
- **`CoffeeSettingsDialog.java`** (existing, reworked) — login form + device selection

### Communication Protocol
- **Auth**: HTTPS POST to Meross cloud API login endpoint, returns auth token
- **Device List**: HTTPS POST with auth token, returns all devices on the account
- **Status Query**: HTTPS POST with auth token + device UUID, returns on/off state
- **JSON Parsing**: Gson library
- **Network thread**: `SwingWorker` for all network calls to keep UI responsive

### Meross Cloud API Endpoints
- **Login**: `https://iotx-eu.meross.com/v1/Auth/signIn` (or regional variant)
  - POST with email, password, encrypted payload
  - Returns: `token`, `userid`, `key`
- **Device List**: `https://iotx-eu.meross.com/v1/Device/devList`
  - POST with auth token
  - Returns: array of devices with UUID, name, model, online status
- **Device Status**: Requires MQTT connection to Meross broker using the auth token
  - Subscribe to device topic, publish status request, receive toggle state

> **Note**: The Meross cloud API uses MQTT for real-time device communication. Status queries may require an MQTT client rather than pure HTTP. The exact protocol needs verification — an existing Java library like `meross4j` or the Eclipse Paho MQTT client may be needed.

### Timeouts
- API request timeout: **10 seconds**
- MQTT connection timeout: **10 seconds**

## Data Model

### Java Preferences Keys
| Key | Type | Description |
|---|---|---|
| `coffee.meross.token` | String | Auth token from Meross cloud login |
| `coffee.meross.userid` | String | User ID from login response |
| `coffee.meross.key` | String | User key from login response (for MQTT signing) |
| `coffee.device.uuid` | String | UUID of selected Meross device |
| `coffee.device.name` | String | Human-readable device name |

No database or config files — everything in `java.util.prefs.Preferences`, consistent with existing app patterns.

## UI & UX Details

### Status Display
- **Text**: "{Device Name} — Your coffee machine is turned on" / "{Device Name} — Your coffee machine is turned off" / "Coffee machine unreachable" / "Checking..."
- **Colors**:
  - On → **green** text
  - Off → **red** text
  - Unreachable → **gray** text
  - Checking → **gray** text (or themed neutral)
- **Refresh button**: small button placed immediately next to the status text
- **Placement**: on the main screen, prominently visible

### Loading State
- While querying: text changes to "Checking..." and refresh button is disabled
- On completion: text updates to the new state and button re-enables

### Error States
| Scenario | Display |
|---|---|
| API unreachable (no internet) | "Coffee machine unreachable" (gray) |
| Auth token expired | "Coffee machine unreachable" (gray) |
| No device configured yet | First-run setup flow triggers |
| Login failed (wrong credentials) | Error message in settings dialog |
| Device offline | "Coffee machine unreachable" (gray) |

## Dependencies

| Artifact | Version | Purpose |
|---|---|---|
| `com.google.code.gson:gson` | latest stable | JSON parsing for API responses |
| `org.eclipse.paho:org.eclipse.paho.client.mqttv3` | latest stable | MQTT client for Meross cloud communication (if needed) |

JmDNS is no longer needed. Both dependencies bundled into the fat jar via `maven-shade-plugin`.

## Tradeoffs & Decisions

| Decision | Chosen | Alternative | Rationale |
|---|---|---|---|
| Cloud API | Yes | Local LAN protocol | Local requires device key that can only be obtained via cloud anyway; cloud is simpler and works from anywhere |
| Manual refresh only | Yes | Background polling | User preference; simpler, no persistent connections |
| Gson for JSON | Yes | Manual parsing | API responses are complex JSON; manual parsing would be brittle |
| Credentials in Preferences | Yes | Encrypted store / keychain | Consistent with existing app pattern; token-based (not raw password) reduces risk |
| Separate MerossCloudClient class | Yes | Keep in single class | Clean separation of concerns; API protocol logic is non-trivial |
| One-time device selection | Yes | Switchable anytime | Simpler UX; settings dialog available if user needs to change |
| Store token, not password | Yes | Store password | Token can be revoked; avoids storing raw credentials |

## Risks & Mitigations

| Risk | Impact | Mitigation |
|---|---|---|
| Meross cloud API is undocumented | Could change without notice | Use well-known endpoints from open-source libraries; protocol is stable |
| Meross API requires MQTT for status | More complex than pure HTTP | Use Eclipse Paho MQTT client; wrap in MerossCloudClient |
| Token expiry | User must re-login | Detect auth errors, prompt user to re-login via settings |
| Internet required | No status without internet | Acceptable — weather feature has the same dependency |
| Meross regional servers | Wrong region = login failure | Detect region from login response or let user select |
| Auth token in Preferences (plaintext) | Low security risk | Token-based, not raw password; can be revoked from Meross app |

## Resolved Questions

- **Cloud vs local?** — Cloud. Local protocol requires the device key which can only be obtained via cloud login anyway. Cloud is simpler and more reliable.
- **Show device name?** — Yes. Display device name/model from the API alongside the on/off status text.
- **MQTT vs HTTP for status?** — Needs investigation. The Meross cloud uses MQTT for device communication. May need Eclipse Paho MQTT client.
