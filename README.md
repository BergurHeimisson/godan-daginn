# Godan Daginn

A Java Swing desktop app that greets you with the current weather in Reykjavik and monitors your coffee machine via a Meross smart plug.

## Features

- **Live weather** — current temperature and "feels like" for Reykjavik from [Open-Meteo](https://open-meteo.com/) (no API key needed)
- **Coffee machine status** — monitors a Meross smart plug (cloud API + MQTT) with color-coded on/off/unreachable indicator
- **Theme switcher** — 14 FlatLaf/IntelliJ themes (Dracula, Nord, Monokai Pro, etc.) switchable at runtime
- **Remembers state** — window position, size, selected theme, and coffee device config persist across sessions via `java.util.Preferences`

## Prerequisites

- Java 21+
- Maven 3.6+

## Build & Run

```sh
mvn package -DskipTests
./run.sh
```

Or run the fat jar directly:

```sh
java -jar target/hello-bergur-1.0-SNAPSHOT.jar
```

## Coffee Machine Setup

On first launch, the app opens the coffee machine settings dialog. Enter your Meross cloud credentials (email/password) to log in, then select your smart plug from the device list. The configuration is saved locally in Java Preferences.

Go to **Settings > Coffee Machine** to reconfigure at any time.

## Project Structure

```
src/main/java/com/example/
  HelloBergurApp.java        — main JFrame, wires weather + coffee + menus
  MerossCloudClient.java     — Meross cloud API (HTTPS login, MQTT status)
  CoffeeStatusPanel.java     — color-coded status panel with refresh button
  CoffeeSettingsDialog.java  — login + device selection dialog
  MerossDevice.java          — device model
```

## License

MIT
