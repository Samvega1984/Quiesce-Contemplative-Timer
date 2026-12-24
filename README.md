<p align="center">
  <img src="play-store-assets/feature-graphic-1024x500.png" alt="Quiesce — Contemplative Timer banner" width="100%" />
</p>

<h1 align="center">Quiesce — Contemplative Timer</h1>

<p align="center">
  A minimalist, accessible, OLED-first meditation timer and local practice log for Android.<br />
  No accounts, no subscriptions, no ads, and zero internet permission.
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Android-7.0%2B%20(API%2024%E2%80%9336)-3DDC84?logo=android&logoColor=white" alt="Android 7.0+" />
  <img src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin and Jetpack Compose" />
  <img src="https://img.shields.io/badge/Network-Offline%20Only-D4B483" alt="Offline Only" />
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-blue.svg" alt="MIT License" /></a>
</p>

---

## Screenshots

<table>
  <tr>
    <td align="center" width="25%">
      <img src="play-store-assets/phone-screenshot-1-timer.png" alt="Timer screen with Morning Practice profile, quick DND/Overtime/Awake toggles, breathing dial, and contemplative quote" width="100%" />
      <br />
      <sub><strong>Timer &amp; Quick Options</strong></sub>
    </td>
    <td align="center" width="25%">
      <img src="play-store-assets/phone-screenshot-2-active-session.png" alt="Active multi-stage session showing Stage 2 of 3 Breath Awareness countdown and Rain ambient indicator" width="100%" />
      <br />
      <sub><strong>Active Multi-Stage Sit</strong></sub>
    </td>
    <td align="center" width="25%">
      <img src="play-store-assets/phone-screenshot-3-soundscapes.png" alt="Timer Settings showing procedural acoustic bells, stereo ambient soundscapes, volume sliders, and interval bells" width="100%" />
      <br />
      <sub><strong>Bells &amp; Soundscapes</strong></sub>
    </td>
    <td align="center" width="25%">
      <img src="play-store-assets/phone-screenshot-4-history.png" alt="Practice Log showing weekly totals, monthly calendar, weekly consistency chart, and recent sessions" width="100%" />
      <br />
      <sub><strong>Practice Log &amp; Calendar</strong></sub>
    </td>
  </tr>
</table>

---

## Highlights

- **Distraction-Free OLED Interface:** Pure black (`#000000`) or deep charcoal (`#121212`, softer for astigmatism) theme with Sandalwood Gold accents, a breathing progress ring, and tap-to-hide clock digits.
- **Flexible Contemplative Sessions:** Supports timed countdowns, untimed **Open Sessions**, **Multi-Stage Sequences** (e.g., *Metta → Breath Awareness → Open Awareness* with tap-to-edit from the timer dial), warm-up settle-in delays, an optional **Breath-Pacing Halo**, pre-ending transition chimes, and optional **Overtime** tracking.
- **Studio-Grade Procedural Stereo Audio Engine:** Real-time synthesized stereo bells (*Tibetan Bowl*, *Tingsha Cymbals*, *Zen Gong*, *Soft Woodblock*, *Chime*) and an offline 32-bit floating-point stereo ambient synthesizer featuring 8 equal-loudness (−20 LUFS) non-repeating soundscapes (*Rain*, *Stream*, *Brown*, *Pink*, *Green*, volume-adaptive *Grey*, *Soft White*, and *Velvet*). Includes silky bell-triggered ambient ducking, seamless crossfades, logarithmic ending fades, configurable REM-protective auto-fade timers, optional breath-synced modulation, automatic **Phone Speaker Mode** with live speaker/Bluetooth/headphone routing, multi-strike bowing intervals, random mindfulness bells, and optional **Headphones-Only Audio Safety**.
- **Per-Profile Behavior Overrides:** Save reusable profiles for different times of day and override **Auto Do Not Disturb**, **Overtime**, or **Keep Screen Dimly Awake** per profile in Session Settings or directly from Quick Sit Options on the timer screen.
- **Safer Active Sessions:** Ending a session early opens a calm dialog to **Finish & Log**, **Discard Quietly** (silent, no ending bell), or **Resume**. Includes optional **Walking Touch-Lock**, **Face-Down Blackout**, **Eyes-Closed Volume-Key Controls**, and automatic pause on incoming calls.
- **Multi-Tradition Contemplative Quotes:** Curated reflections across 11 traditions — *Christian Contemplative*, *Early Buddhist (Pali & Theravada)*, *Hindu · Yoga & Vedanta*, *Islamic & Sufi*, *Jain*, *Jewish Contemplative*, *Secular & Philosophical*, *Sikh*, *Taoist*, *Tibetan & Vajrayana*, and *Zen & Mahayana*. Blend any combination or disable quotes entirely, synced between the app and home-screen widgets.
- **Hands-Free Voice Assistant & Google Gemini Support:** Start, pause, resume, finish & log, or quietly discard sessions by voice via Android App Actions, dynamic profile shortcuts (`core-google-shortcuts`), `quiesce://` deep links, and `MediaSession` headset/assistant controls. Intentionally omits `SET_TIMER` so everyday cooking or countdown timers stay untouched.
- **Mindful Rhythm & Companion Support:** Goal-aware **Daily Practice Reminders**, daytime **Bell of Mindfulness** (automatically skipping active sessions, phone calls, Do Not Disturb, and Silent/Vibrate speaker audio), **Always-On Display / Lock Screen** live timer, **Smartwatch Notification Bridge & Wrist Cues** (with DND-bypass diagnostics), resizable home-screen widgets, and a Quick Settings tile.
- **Practice Log & Portable Ownership:** Monthly calendar, weekly consistency chart, compassionate **Hide Streak** mode, practice tags, optional reflections, manual offline entry, optional write-only **Health Connect** sync, Android Auto Backup, and full **JSON / CSV** export and import (with 5 MB safety cap and automatic profile sanitization).
- **Accessibility-First:** Includes **High-Visibility Mode** (designed for glasses-off use), **Visual Bell Pulse**, distinct haptic cues, hands-free voice control, full TalkBack semantics, OS Bold Text & large font scaling, `48dp+` touch targets, and Reduce Motion support.

---

## Privacy & Permissions

Quiesce is **100% offline-first**. It does **not** request the Android `INTERNET` permission, has no user accounts, and includes no analytics, crash reporting, or advertising SDKs.

| Permission | Purpose | Optional? |
| :--- | :--- | :--- |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `WAKE_LOCK` | Keeps timer timing accurate and bells/ambient audio smooth while locked | Core |
| `VIBRATE` | Gentle haptic cues for bells and silent/vibe-only mode | Core |
| `RECEIVE_BOOT_COMPLETED` | Reschedules your configured reminders & Bell of Mindfulness after device reboot | Core |
| `POST_NOTIFICATIONS`, `POST_PROMOTED_NOTIFICATIONS` | Ongoing timer / AOD Live Updates, smartwatch bridge, reminders, and Bell of Mindfulness | Optional |
| `ACCESS_NOTIFICATION_POLICY` | Auto Do Not Disturb during sessions (restores prior DND state afterward) | Optional |
| `health.WRITE_MINDFULNESS` | Write-only sync of completed sessions to Android Health Connect | Optional |

Read the full [Privacy Policy](PRIVACY_POLICY.md) (or the [HTML version](docs/privacy-policy.html)).

---

## Built With

- **Kotlin** & **Jetpack Compose** (Material Design 3)
- **Room** & **Jetpack DataStore** (local persistence)
- **Foreground Service** (`MeditationTimerService`) with real-time 32-bit float `AudioTrack` stereo synthesis, live `AudioDeviceCallback` output routing, `MediaSession` transport controls, and audio-focus interruption handling
- **Android Health Connect**, **App Actions / Google Shortcuts**, **AppWidgets**, & **Quick Settings `TileService`**
- **JUnit 4** & **Robolectric** for offline JVM, voice-command, and acoustic DSP verification tests

### Project Structure

```text
app/src/main/java/com/example/
├── audio/       # Real-time 32-bit float stereo DSP ambient & bell synthesizers, output routing
├── data/        # Room entities/DAO, DataStore preferences, JSON/CSV backup, stats, quotes
├── health/      # Optional write-only Health Connect Mindfulness integration
├── reminder/    # Goal-aware Daily Reminder & Bell of Mindfulness schedulers/receivers
├── service/     # Foreground MeditationTimerService, DND manager, Quick Settings tile, Watch bridge
├── ui/          # ViewModel, screens (Timer, History, Settings, Onboarding), local icons, M3 theme
├── voice/       # Voice command parser, App Actions deep-link router, dynamic shortcut publisher
└── widget/      # Compact & Quote home-screen AppWidgets and updater
```

---

## Building & Testing Locally

### Prerequisites
- **Android Studio** (Ladybug / Meerkat or newer) or **JDK 17+**
- **Android SDK** with `compileSdk 36` (`minSdk 24`, `targetSdk 36`)

### Build & Run Tests

```bash
# Clone the repository
git clone https://github.com/<your-username>/<your-repo>.git
cd <your-repo>

# Build the debug APK
./gradlew :app:assembleDebug

# Run all local JVM & Robolectric unit tests
./gradlew :app:testDebugUnitTest

# Run offline pure-JVM suites (DSP, voice commands, and reliability regression tests)
./gradlew :app:testDebugUnitTest --tests "com.example.ExampleUnitTest" --tests "com.example.VoiceAssistantTest" --tests "com.example.AuditFixesTest"
```

> **Note:** No API keys or external services are required to build or run Quiesce.

---

## Contributing & Community

Contributions that align with Quiesce's minimalist, accessible, offline-first philosophy are warmly welcome!

- Read [CONTRIBUTING.md](CONTRIBUTING.md) before opening a pull request.
- Please follow our [Code of Conduct](CODE_OF_CONDUCT.md).
- Report security or privacy concerns privately via [SECURITY.md](SECURITY.md).
- See recent updates in [CHANGELOG.md](CHANGELOG.md).

## License

This project is licensed under the **MIT License** — see the [LICENSE](LICENSE) file for details.
