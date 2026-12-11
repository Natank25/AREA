# Mobile stack selection

Choice: **Kotlin (Android native — Jetpack Compose)** *(decided on **2026-12-02**, replacing the initial **React Native with Expo** hypothesis)*.

## What Area mobile needs

A mobile client targeting **Android** (with **iOS** as an optional bonus if needed later) that lets users configure the server URL dynamically, authenticate, browse and toggle their workflows, support at least two languages (`FR`/`EN`), and meet **WCAG AA** accessibility standards. The mobile client consumes and triggers workflows—it does not implement the visual workflow builder (reserved for the web client).

## Comparison

| Criterion | Kotlin (Android native / Jetpack Compose) | React Native (Expo) | Flutter |
| --- | --- | --- | --- |
| Language | Kotlin | JavaScript / TypeScript | Dart |
| Cross-platform (iOS bonus) | Android primary (iOS not required for core scope; separate stack if added) | Yes (Android + iOS from one codebase) | Yes (Android + iOS from one codebase) |
| Shared skills with Web client | Low (separate native Android stack, aligned via shared design tokens) | High (React / TypeScript ecosystem) | Low (new language Dart + widget tree) |
| Android Studio / IDE setup | Native first-class integration in Android Studio | Minimal (runs via Expo CLI / Expo Go or emulator) | Requires Flutter/Dart plugins + 4 min initial build |
| 30-min spike outcome | Template running on phone in 15 min; local test server ping verified once network/firewall (`8080/tcp`) was configured | Env + Expo app running on phone in 10 min; blocked only by local Wi-Fi/network during server ping | Default app running + API call written, but ran out of time before wiring/testing the request |
| Reproducible Android build | Yes (standard Gradle `./gradlew assembleDebug`) | Yes (Expo prebuild / EAS or Gradle APK) | Yes (`flutter build apk`) |
| Team familiarity | Low–Medium (ramps up cleanly in Android Studio / Compose) | Medium–High (JS/TS) | Low (new to Dart and Flutter class hierarchy) |

## Spikes

Three timeboxed 30-minute spikes were executed against the same goal: bootstrap an Android app, deploy it to a physical/emulated device, and attempt a basic HTTP request to a local backend[cite: 12].

1. **Kotlin (Android Studio)** (`spikes/frontend/kotlin/SPIKE.md` — Quentin): Smooth template creation inside Android Studio (5 min) and installation on a physical phone (15 min), with initial time spent on Android Studio/Kotlin basics and local network reachability before validating `/ping` over the local hotspot (`172.27.223.241:8080`)[cite: 12].
2. **React Native (Expo)** (`spikes/frontend/react-native/SPIKE.md` — Quentin): Fastest setup (5 min doc lookup, 5 min Expo setup). App ran on the physical device quickly; the main friction came from local network connectivity and trying to open an Expo-initialized project inside Android Studio[cite: 12].
3. **Flutter** (`spikes/frontend/flutter/SPIKE.md` — Natan): No blocking bugs and strong cross-platform support, but plugin setup (7 min), first build time (4 min inside a 7-min run step), and learning Dart/Flutter class conventions (9 min) left only 7 minutes to write the API call, running out of time before testing it[cite: 12].

## Reasons

- **Kotlin (Jetpack Compose) vs. React Native (Expo):** Confirmed on **2026-12-02**, Kotlin with Jetpack Compose provides direct native Android integration, deterministic Gradle builds, clean Material 3 and adaptive icon support (`ic_launcher*.xml`) aligned with `docs/design/graphic-charter.md`, and avoids JS bridge/Expo friction for our Android target and local network testing[cite: 12].
- **Why not Flutter:** Although Flutter's documentation is thorough, the spike showed a steeper initial ramp-up (Dart syntax, class-heavy widget composition, and slow initial Gradle/Flutter build) that consumed most of the timebox before any API integration could be verified[cite: 12].
- **When React Native (Expo) was considered:** It remained attractive for sharing JS/TS habits and keeping a single codebase across Android and iOS, but the team locked in native Kotlin/Jetpack Compose on **2026-12-02** for a direct Android implementation[cite: 12].

# Security notes

- **Local / hotspot development traffic:** During local testing over a mobile hotspot (`172.27.223.241:8080`), restrict inbound firewall rules (`ufw`) to port `8080/tcp` and avoid exposing development servers on public interfaces.
- **Cleartext HTTP vs. TLS:** Allow HTTP cleartext (`http://`) only for explicitly configured local development/test endpoints; require HTTPS/TLS for staging and production environments.
- **Secrets and local files:** Never commit local machine paths (`local.properties`), signing keystores (`*.keystore`, `*.jks`), or credentials/tokens to the repository.
