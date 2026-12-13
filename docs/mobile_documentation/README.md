# AREA Mobile (`com.area.mobile`)

Android client for the **AREA** automation platform, built with **Kotlin**, **Jetpack Compose**, and **Material 3**.

## 1. Scope and Role

The mobile client **consumes and monitors workflows** configured for the user:

* Lists existing workflows (`IF <Trigger> -> THEN <Action>`)
* Enables and disables workflows
* Displays recent execution outcomes (success/failure status, timestamp, and execution logs)
* Manages server/Docker connection, authentication, and display preferences

Building or editing complex workflows from the mobile app is intentionally out of scope and handled on the Web client.

---

## 2. Tech Stack and Project Structure

* **Language & UI:** Kotlin, Jetpack Compose, Material 3 (no external icon library dependencies; vector status indicators are drawn with `Canvas`).
* **Networking:** Lightweight HTTP client built on `HttpURLConnection` running on `Dispatchers.IO` via Kotlin coroutines, with JSON parsing via `org.json.JSONObject`.
* **Design System & Accessibility:** Custom `AreaTheme` supporting Dark/Light themes, Color Vision Mode, embedded fonts (`Michroma` and `IBM Plex Sans`), and `>= 48.dp` touch targets.

Under `mobile/app/src/main/java/com/area/mobile/`:

* `MainActivity.kt` — Root activity managing global state (`AppLanguage`, theme mode, color vision mode, server URL, session state, workflow list) and screen routing (`CONNECT_SERVER`, `AUTH`, `WORKFLOWS`, `SETTINGS`).
* `model/AreaModels.kt` — Data structures (`AppLanguage`, `AppRoute`, `WorkflowExecution`, `AreaWorkflow`) and PoC sample workflows (`samplePocWorkflows()`).
* `network/AreaApiClient.kt` — HTTP client supporting `GET /ping`, `POST /auth/login`, and `POST /auth/register` against a configurable backend/Docker base URL.
* `ui/ConnectServerScreen.kt` — Server/Docker URL configuration and `/ping` connectivity check.
* `ui/AuthScreen.kt` — Login and registration screen against the configured server, with a PoC demo mode bypass.
* `ui/WorkflowsScreen.kt` — Workflow list, enable/disable switches, and expandable execution history logs.
* `ui/SettingsScreen.kt` — Preferences screen (`EN` / `FR` language, `Dark` / `Light` theme, color vision mode, server URL reconfiguration, and sign-out).
* `ui/theme/` — `AreaTheme`, color tokens (`Color.kt`), shapes (`Shape.kt`), theme definitions (`Theme.kt`), `LocalAreaExtraColors`, and typography (`Type.kt`).

---

## 3. Functional Flow

1. **Connect to the server (`ConnectServerScreen`):** Enter the backend or Docker host URL (e.g. `http://172.27.223.241:8080`), run `GET /ping` to verify reachability, and proceed to authentication.
2. **Authentication (`AuthScreen`):** Switch between **Login** (`POST /auth/login`) and **Register** (`POST /auth/register`), validate required fields, toggle password visibility, inspect server responses, or enter PoC demo mode.
3. **Workflow Monitoring (`WorkflowsScreen`):** View configured workflows (`IF <Service/Trigger> -> THEN <Service/Action>`), monitor active count, enable/disable individual workflows via switches, and inspect execution history.
4. **Settings (`SettingsScreen`):** Accessible from every screen to switch language (`English` / `Français`), theme (`Dark` / `Light`), and `Color vision mode`, update the server URL, or sign out.

---

## 4. Architectural Decisions

### Decision 1 — Native Android Client in Kotlin + Jetpack Compose

* **Need:** Provide a responsive mobile client aligned with the AREA graphic charter without maintaining unnecessary cross-platform runtimes.
* **Alternatives considered:** Cross-platform prototype (`poc/flutter-mobile`) or a WebView wrapper.
* **Evidence:** Modular package structure under `com.area.mobile`, custom `AreaTheme` (`Color.kt`, `Shape.kt`, `Theme.kt`, `Type.kt`), and bundled fonts in `res/font/`.
* **Decision:** Use Kotlin + Jetpack Compose + Material 3 for the mobile client.
* **Trade-offs:** Requires native Compose UI components and explicit state/localization handling, in exchange for direct control over theming, accessibility, and native Android performance.
* **Observed result:** Builds cleanly and renders Dark, Light, and Color Vision modes consistently on Android devices.

### Decision 2 — Lightweight `HttpURLConnection` + Coroutines Network Layer

* **Need:** Communicate with the backend/Docker server (`GET /ping`, `POST /auth/login`, `POST /auth/register`) with minimal third-party dependencies.
* **Alternatives considered:** Retrofit/OkHttp with Moshi or Kotlinx Serialization.
* **Evidence:** `AreaApiClient` encapsulating URL normalization, timeouts, `Dispatchers.IO` execution, and `JSONObject` parsing.
* **Decision:** Implement `AreaApiClient` directly on top of `HttpURLConnection` and Kotlin coroutines.
* **Trade-offs:** Manual JSON extraction and stream handling require stricter error checking than generated Retrofit clients, but avoid dependency bloat and simplify network/Docker troubleshooting.
* **Observed result:** Non-blocking `/ping` and auth requests with clear HTTP status and network failure diagnostics.

### Decision 3 — Consumption-First Scope and State-Driven PoC

* **Need:** Validate the mobile workflow monitoring experience early while respecting project scope boundaries.
* **Alternatives considered:** Building a full workflow editor on mobile or blocking UI progress until all backend workflow endpoints were finalized.
* **Evidence:** `AreaModels.kt`, `WorkflowsScreen.kt` (enable/disable toggles + execution history), and `MainActivity.kt` state-driven navigation.
* **Decision:** Focus the mobile client on listing, toggling, and monitoring workflow executions, backed by sample PoC workflows ready to be swapped for live API calls.
* **Trade-offs:** Token persistence across app restarts and live workflow/log endpoints remain to be wired once the backend API contract is finalized.
* **Observed result:** End-to-end navigable flow across all four screens with atomic, reviewable Git commits.

---

## 5. Setup and Running with Docker

1. Start the backend/Docker container and confirm its exposed port and host IP (for example, `http://172.27.223.241:8080`).
2. Verify that `mobile/app/src/main/AndroidManifest.xml` includes `<uses-permission android:name="android.permission.INTERNET" />` (and `android:usesCleartextTraffic="true"` for local HTTP testing).
3. Build or run from Android Studio, or via Gradle:

```bash
cd mobile
./gradlew assembleDebug
```

4. In the app:
   * Enter the Docker/backend URL on **Connect to the server** and run **Test connection (/ping)**.
   * Sign in or register on **Auth** (or use PoC demo mode).
   * Toggle workflows and inspect execution logs on **My Workflows**.
   * Switch language, theme, or color vision mode in **Settings**.

---

## 6. Next Steps

* Align `/auth/login`, `/auth/register`, workflow list/toggle, and execution log endpoints with the final backend JSON contract.
* Persist authentication tokens and server URL across app restarts.
