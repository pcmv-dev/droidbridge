# AGENTS.md

Guidance for coding agents working in the **DroidBridge** repository.

## Build & Test

- Always use the Gradle wrapper (`./gradlew`), never a global `gradle` binary.
- Targets **JDK 17** (`compileSdk = 34`, AGP `8.5.2`, Kotlin `1.9.24`). Set `JAVA_HOME=/home/joel/Android/jdk17` when running on Plumbus.
- Before finishing code changes, run:
  ```bash
  ./gradlew testDebugUnitTest assembleDebug
  ```

## Key Contracts

- [WebSocket Protocol Contract](docs/protocol.md) — WebSocket endpoint, auth headers, `hello`/`state`/`cmd`/`cmd_ack` schemas, and pairing URI format.
- Companion Home Assistant custom integration lives in `../droidbridge-ha`.
- UI styling follows **Variant B3 (Titanium Neutral, zero blue)** in `DroidBridgeTheme.kt`.

## Repo Hygiene

- Never commit keystores (`*.jks`, `*.keystore`) or `local.properties`.
