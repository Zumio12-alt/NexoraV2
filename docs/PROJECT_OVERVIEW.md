# NEXORA

## Gaming Performance Suite — Android MVP

### Features
- Dashboard: Android-reported RAM, battery, internal storage, thermal severity, and network state.
- Game library: discovers launcher apps declaring the Android game category; users can save additional launchable apps.
- Game launching through public Android launcher intents.
- Per-app Balanced, Performance, and Battery saver profile preferences.
- Gaming session timer and local session history.
- Local settings and session-history management.

### Platform
- Android 10+ (API 29), Kotlin, Jetpack Compose, Java 17.
- Compile SDK 35 and target SDK 35.
- Primary test device: Realme 9 Pro 5G, Android 14.

### Data and measurement accuracy
Saved games, profiles, active session, and history are stored locally using SharedPreferences. Thermal is Android's thermal severity state, not CPU/GPU temperature. Network status uses Android's active transport and validated-internet capability; it is not a ping measurement. Profiles are saved preferences and do not alter system CPU/GPU limits.

### Build
GitHub Actions builds the debug APK on pushes to main and mvp-final, or by manual workflow dispatch.
