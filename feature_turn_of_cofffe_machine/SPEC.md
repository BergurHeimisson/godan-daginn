# Coffee Machine Toggle Control

## Overview
Add the ability to turn the coffee machine on and off directly from the app via a toggle button, using the Meross cloud MQTT protocol to send SET commands to the smart plug.

## Goals & Non-Goals

### Goals
- Let the user toggle the coffee machine on/off from the main window
- Provide clear visual feedback on the current state and the action the button will perform
- Confirm the toggle succeeded by auto-refreshing status after the command

### Non-Goals
- Scheduling / timers for automatic on/off
- Multi-device toggle (only the configured device)
- Turn-off safety confirmation dialogs

## User Flows

### Toggle the machine
1. User sees the coffee status panel with the current state (ON/OFF/unreachable)
2. User clicks the toggle button:
   - If machine is ON → button label says **"Slökkva"** (turn off)
   - If machine is OFF → button label says **"Kveikja"** (turn on)
   - If machine is UNREACHABLE → button label says **"Kveikja"** (attempt to turn on)
3. Button becomes disabled while the MQTT command is in flight
4. Status label shows "Checking..." during the operation
5. After the command completes, the app auto-refreshes the device status to confirm the state changed
6. Status label and button label update to reflect the new state

### Toggle fails
1. User clicks the toggle button
2. MQTT command times out or fails
3. Status label shows error text (e.g. "Coffee machine unreachable") in gray
4. Button re-enables so the user can retry
5. No dialog/popup — error is shown inline in the status label

## Technical Architecture

### MqttTransport interface extension
Extend the existing `MqttTransport` functional interface to support SET commands in addition to the current GET-only `queryDevice` method. Add a new method:

```java
String sendCommand(String broker, AuthCredentials auth, String deviceUuid,
                   String namespace, String method, JsonObject payload) throws Exception;
```

The default implementation in `defaultMqttTransport()` builds the MQTT message with `"method": "SET"` and the appropriate payload, publishes it, and waits for the response.

### MerossCloudClient changes
Add a `toggleDevice` method:

```java
public ToggleState toggleDevice(AuthCredentials auth, String deviceUuid, boolean turnOn)
```

- Sends `Appliance.Control.ToggleX` with `{"togglex": {"onoff": 1}}` or `{"togglex": {"onoff": 0}}`
- After sending, calls `queryStatus()` to verify and return the new state
- Returns the confirmed `ToggleState`, or `UNREACHABLE` on failure

### CoffeeStatusPanel changes
- **Remove** the refresh button from the panel
- **Add** a toggle button with dynamic label ("Kveikja" / "Slökkva")
- Button is always enabled (even when status is UNREACHABLE)
- Button is disabled only while a toggle/refresh operation is in flight
- Expose a `getToggleButton()` method for the parent to wire up the action

### HelloBergurApp wiring
- Wire the toggle button click to a `SwingWorker` that:
  1. Determines the desired state (opposite of current)
  2. Calls `toggleDevice()` on the background thread
  3. Updates the panel with the result on the EDT
- Move the "Refresh" action to the existing menu bar (e.g. under a "Coffee" menu or the existing menu structure)

## UI & UX Details

### Button states
| Machine State | Button Label | Button Enabled | Status Label Color |
|---|---|---|---|
| ON | Slökkva | Yes | Green |
| OFF | Kveikja | Yes | Red |
| UNREACHABLE | Kveikja | Yes | Gray |
| Toggling... | (previous label) | **No** | Gray ("Checking...") |

### Layout
The toggle button replaces the refresh button in the `CoffeeStatusPanel` `FlowLayout`. Same position, same layout flow: `[status label] [toggle button]`.

Refresh moves to a menu item.

## Tradeoffs & Decisions

| Decision | Choice | Why |
|---|---|---|
| Toggle vs turn-off only | **Full toggle** | More useful — user can turn machine on remotely too |
| Confirmation dialog | **None** | Speed matters; accidental toggle is low-risk and easily reversible |
| Post-toggle verification | **Auto-refresh** | Trust but verify — confirms the command actually took effect |
| Error display | **Inline status label** | Keeps the UI non-intrusive; no modal dialogs |
| Button when unreachable | **Always enabled** | Let the user attempt it — the device might have come back online |
| Button during operation | **Disabled** | Prevents double-click / conflicting MQTT commands |
| Button labels | **Icelandic (Kveikja/Slökkva)** | Consistent with the app's Icelandic identity |
| Refresh button | **Moved to menu** | Toggle button replaces it in the panel; refresh is still accessible |
| MqttTransport | **Extended with sendCommand** | Clean abstraction — transport handles both GET and SET |

## Risks & Mitigations

| Risk | Mitigation |
|---|---|
| MQTT command sent but no confirmation received (timeout) | Auto-refresh queries the actual state; status label reflects reality |
| Double-click sends conflicting on/off commands | Button disabled during operation |
| User toggles while someone is brewing coffee | No confirmation dialog (per decision), but the toggle is easily reversible |
| MqttTransport interface change breaks existing tests | The interface is extended (new method), not modified — existing `queryDevice` usage is unaffected. Tests using the old `@FunctionalInterface` shape need updating since it will no longer be a functional interface |

## Open Questions
None — all decisions resolved.
