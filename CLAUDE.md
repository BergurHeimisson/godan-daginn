# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Commands

```sh
mvn package -DskipTests   # build fat jar (target/hello-bergur-1.0-SNAPSHOT.jar)
./run.sh                  # launch the app (uses Homebrew OpenJDK 25, falls back to system java)
java -jar target/hello-bergur-1.0-SNAPSHOT.jar  # run directly after build
```

The `--enable-native-access=ALL-UNNAMED` flag (in `run.sh`) suppresses FlatLaf native-library warnings on JDK 21+.

## Architecture

Multi-class Swing app under `src/main/java/com/example/`:

- **`HelloBergurApp.java`** — main JFrame, wires weather + coffee status + menus
- **`MerossCloudClient.java`** — Meross cloud API: HTTPS login (signed params), device list, MQTT status query (Eclipse Paho). Injectable `HttpTransport` + `MqttTransport` for testing
- **`CoffeeStatusPanel.java`** — JPanel with color-coded status label (green/red/gray) + refresh button
- **`CoffeeSettingsDialog.java`** — JDialog for Meross cloud login (email/password), device selection, Preferences persistence

### Key flows
- **Preferences** — window size/position + theme + coffee cloud config (token, userid, key, mqttDomain, device UUID/name) via `java.util.prefs.Preferences`
- **Theme switcher** — Appearance menu dynamically applies any FlatLaf/IntelliJ theme at runtime via `FlatLaf.updateUI()`
- **Weather** — `SwingWorker` fetches from Open-Meteo (`current=temperature_2m,apparent_temperature`, Reykjavík coords hardcoded). JSON parsed manually with `String.indexOf`
- **Coffee machine** — Meross cloud API smart plug monitoring. HTTPS login + device list, MQTT for toggle state query (`Appliance.System.All`). Manual refresh, first-run setup dialog
- **Build** — `maven-shade-plugin` produces a single fat jar

## Dependencies

| Artifact | Version | Purpose |
|---|---|---|
| `flatlaf` | 3.7 | Look-and-feel base |
| `flatlaf-intellij-themes` | 3.7 | Extra themes (Arc Dark, Dracula, Nord, etc.) |
| `gson` | 2.11.0 | JSON parsing for Meross API responses |
| `paho.client.mqttv3` | 1.2.5 | MQTT client for Meross cloud device communication |
| `junit-jupiter` | 5.11.4 | Unit tests (test scope) |
| `assertj-core` | 3.27.3 | Test assertions (test scope) |

Java target: 21.
