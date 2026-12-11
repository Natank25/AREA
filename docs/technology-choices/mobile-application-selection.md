# Mobile stack selection

Choice: **React Native (with Expo)** *(alternative: **Kotlin** if Android-only scope is locked and no web React code/skills are shared)*.

## What Area mobile needs

A mobile client targeting **Android** (with **iOS** as an optional bonus) that lets users configure the server URL dynamically, authenticate, browse and toggle their workflows, support at least two languages (`FR`/`EN`), and meet **WCAG AA** accessibility standards. The mobile client consumes and triggers workflows—it does not implement the visual workflow builder (reserved for the web client).

## Comparison

| Criterion | React Native (Expo) | Kotlin (Android native) | Flutter |
| --- | --- | --- | --- |
| Language | JavaScript / TypeScript | Kotlin | Dart |
| Cross-platform (iOS bonus) | Yes (Android + iOS from one codebase) | Android only (iOS requires separate UI or KMP) | Yes (Android + iOS from one codebase) |
| Shared skills with Web client | High (React / TypeScript ecosystem) | Low (separate native Android stack) | Low (new language Dart + widget tree) |
| Android Studio / IDE setup | Minimal (runs via Expo CLI / Expo Go or emulator) | Native first-class integration in Android Studio | Requires Flutter/Dart plugins + 4 min initial build |
| 30-min spike outcome | Env + Expo app running on phone in 10 min; blocked only by local Wi-Fi/network during server ping | Template running on phone in 15 min; failed to reach local 2-min test server within timebox | Default app running + API call written, but ran out of time before wiring/testing the request |
| Reproducible Android build | Yes (Expo prebuild / EAS or Gradle APK) | Yes (standard Gradle `./gradlew assembleDebug`) | Yes (`flutter build apk`) |
| Team familiarity | Medium–High (JS/TS) | Low–Medium (new to Android Studio/Kotlin) | Low (new to Dart and Flutter class hierarchy) |

## Spikes

Three timeboxed 30-minute spikes were executed against the same goal: bootstrap an Android app, deploy it to a physical/emulated device, and attempt a basic HTTP request to a local backend.

1. **React Native (Expo)** (`spikes/mobile/react-native/SPIKE.md` — Quentin): Fastest setup (5 min doc lookup, 5 min Expo setup). App ran on the physical device quickly; the main friction came from local network connectivity and trying to open an Expo-initialized project inside Android Studio.
2. **Kotlin (Android Studio)** (`spikes/mobile/kotlin/SPIKE.md` — Quentin): Smooth template creation inside Android Studio (5 min) and installation on a physical phone (15 min), but 10 min were spent learning Android Studio/Kotlin basics and the HTTP ping to a local test server failed before the 30-minute timer expired.
3. **Flutter** (`spikes/mobile/flutter/SPIKE.md` — Natan): No blocking bugs and strong cross-platform support, but plugin setup (7 min), first build time (4 min inside a 7-min run step), and learning Dart/Flutter class conventions (9 min) left only 7 minutes to write the API call, running out of time before testing it.

## Reasons

- **React Native (Expo) vs. Kotlin:** While Kotlin integrates natively with Android Studio, both spikes hit the exact same network hurdle when reaching a local server from a physical phone (local IP / cleartext HTTP / firewall configuration, not a framework limitation). Given equal network friction, **React Native (Expo)** wins for Area because it shares **TypeScript/React** skills with the web client, avoids spending project time learning a new native UI framework (Jetpack Compose / XML), and keeps the **iOS bonus** achievable without maintaining two separate apps.
- **Why not Flutter:** Although Flutter's documentation is thorough, the spike showed a steeper initial ramp-up (Dart syntax, class-heavy widget composition, and slow initial Gradle/Flutter build) that consumed most of the timebox before any API integration could be verified.
- **When Kotlin would still make sense:** If the team decides to drop iOS completely and already has a developer comfortable with Android Studio, Gradle, and Jetpack Compose, Kotlin removes the JS bridge/Expo abstraction layer and produces a lean native APK directly.

# Security notes

