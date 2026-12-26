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
  <a href="https://sites.google.com/view/quiesce"><img src="https://img.shields.io/badge/Website-Philosophy%20%26%20Research-8AA899" alt="Philosophy and Research Whitepaper" /></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-blue.svg" alt="MIT License" /></a>
</p>

> [!NOTE]
> **Google Play Closed Testing (Android 7.0+)** — Quiesce is always offline (zero `INTERNET` permission), always free, and MIT open source. Anyone in the contemplative community is welcome to join the closed test and share feedback.

### Join the Android Closed Test

1. **Join the Testers Google Group:** [Quiesce Testers Group](https://groups.google.com/g/quiesce-testers) *(sign in with the same Google account you use in the Google Play Store).*
2. **Opt in on the Web (try this first):** [Google Play Web Opt-In](https://play.google.com/apps/testing/com.aistudio.stillness.kvrxmp) and click **Become a tester**.
3. **Install on Android:** [Download on Google Play](https://play.google.com/store/apps/details?id=com.aistudio.stillness.kvrxmp)

> [!TIP]
> If the Android Play Store link shows *"App not available"* right after joining the Google Group, **opt in using the web link (Step 2) first**, then reopen the Play Store link on your device.

**Philosophy & Research Whitepaper:** [sites.google.com/view/quiesce](https://sites.google.com/view/quiesce)

---

## Screenshots

<table>
  <tr>
    <td align="center" width="20%">
      <img src="play-store-assets/phone-screenshot-1-timer.png" alt="Timer screen with Morning Practice profile, quick DND/Overtime/Awake toggles, rolling 30-day presence, breathing dial, and contemplative quote" width="100%" />
      <br />
      <sub><strong>Timer &amp; Quick Options</strong></sub>
    </td>
    <td align="center" width="20%">
      <img src="play-store-assets/phone-screenshot-2-active-session.png" alt="Active multi-stage session showing 0.1 Hz resonance breath halo, stage countdown, Rain ambient indicator, and Switch to Grounding link" width="100%" />
      <br />
      <sub><strong>Active Sit &amp; 0.1 Hz Halo</strong></sub>
    </td>
    <td align="center" width="20%">
      <img src="play-store-assets/phone-screenshot-3-soundscapes.png" alt="Session Settings showing Gentle Onset bells, imported Custom Bowl, 8 equal-loudness ambient soundscapes, breath cycle targets, and multi-stage rituals" width="100%" />
      <br />
      <sub><strong>Bells &amp; Soundscapes</strong></sub>
    </td>
    <td align="center" width="20%">
      <img src="play-store-assets/phone-screenshot-4-history.png" alt="Practice Log showing 30-day presence, weekly grace-day rhythm, 12-week monochrome presence heatmap, consistency chart, and neutral affect tags" width="100%" />
      <br />
      <sub><strong>Presence Log &amp; Heatmap</strong></sub>
    </td>
    <td align="center" width="20%">
      <img src="play-store-assets/phone-screenshot-5-grounding.png" alt="Trauma-informed Eyes-Open Grounding screen with 4s/6s Sage Mist breath wave and sensory anchors" width="100%" />
      <br />
      <sub><strong>Eyes-Open Grounding</strong></sub>
    </td>
  </tr>
</table>

---

## Highlights

- **Distraction-Free OLED Interface & Two-Level Simplicity:** Pure black (`#000000`) or deep charcoal (`#121212`, softer for astigmatism) theme with Sandalwood Gold and Sage Mist accents, a focused Level-2 **Sit Options** sheet (per-sit toggles plus quick **Ending Bell** and **Ambient Soundscape** pickers), Level-1 pre-sit audio safety cues (muted volume, unplugged Headphones-Only, ending bell off), dark-room nocturnal dimming during active sits, OLED burn-in pixel shift, and tap-to-hide clock digits.
- **Multi-Stage Rituals, 2-Minute Silent Close & Open-Ended Practice:** Supports timed countdowns, untimed **Open Sessions**, **Multi-Stage Sequences** (including open-ended final stages with configurable `1–8 h` wake-lock safety cap), settle-in warm-up delays, optional `15s–3m` post-end silent **Cool-Off / Re-Entry** buffers (including a 2-minute silent close for Centering Prayer), optional **Quiet Post-Sit Close** (zero post-sit popups), silent **Opening & Closing text frames**, pre-ending transition chimes, and optional **Overtime** tracking.
- **Eyes-Free 0.1 Hz Somatic Breath Pacer & Cycle Targets:** Built-in **Resonance 0.1 Hz** (`4.5s / 5.5s`), **Cyclic Sighing** (`3.0s + 1.5s / 6.0s` double-crest), **Box** (`4-4-4-4`), **4-7-8**, and a **0.1 s custom cadence editor**. Pace completely eyes-free using amplitude-modulated haptic waves (with crisp 12 ms fallback taps), soft harmonic tone swells, or an ultra-dim OLED halo—and set sessions by **breath-cycle count** (`5–120 breaths`) directly from the quick duration picker on the timer screen.
- **Startle-Free Procedural Audio Engine & Bell-Over-Ambient Balance:** Real-time synthesized stereo bells (*Tibetan Bowl*, *Tingsha Cymbals*, *Zen Gong*, *Soft Woodblock*, *Chime*) with **Gentle Bell Onset** (30–60 ms half-cosine attack ramp, on by default), optional **Alarm Audio Stream** routing (rings even when media is muted), and local `.wav` / `.ogg` / `.flac` custom bell import via Android SAF. Paired with an offline 32-bit floating-point stereo ambient synthesizer featuring 8 equal-loudness (−20 LUFS) non-repeating soundscapes (*Rain*, *Stream*, *Brown*, *Pink*, *Green*, volume-adaptive *Grey*, *Soft White*, and *Velvet*), automatic soft-knee bell-over-ambient gain balancing, −7.5 dB pre-ducked bell headroom, logarithmic ending fades, REM-protective auto-fade timers, automatic **Phone Speaker Mode**, and optional **Headphones-Only Audio Safety**.
- **Non-Punitive Consistency & 12-Week Presence Heatmap:** Built around frequency over fragile streaks: **Rolling 30-Day Presence** (`X of 30 days`), **Weekly Rhythm with 1–2 Grace Days**, a unified **Calendar / 12-Week Presence Heatmap** switcher (never red for empty days), collapsible **Insights & Daily Trends** with travel-safe local civil dates and timezone offsets, opt-in classic streaks, and a master **Hide All Statistics** toggle.
- **Trauma-Informed Safety & Neutral Affect Logging:** Ending a session early never labels a sit *"Incomplete"* or *"Failed"*—calmly choose **Log X min**, **Discard Quietly**, **Switch to Grounding**, or **Resume**. Access **Eyes-Open Grounding** (4 s / 6 s visual exhale wave + sensory anchors) in 2 taps from Quick Options, during any active session, or by voice, alongside optional 1-tap neutral post-sit **Affect Tags** (*Settled*, *Restless*, *Clear*, *Heavy*, *Grateful*), **Walking Touch-Lock**, **Face-Down Blackout**, **Eyes-Closed Volume-Key Controls** (automatically yielding to Android Switch Access), and automatic pause on incoming calls.
- **Routine-Anchored If–Then Cues & Random Mindfulness Bell:** Replace nagging alarms with a 1-line implementation-intention **Routine Anchor** (*"After I [routine], I will sit [X min / breaths]"*) featuring a 1-tap **"Begin [Preset]"** notification action and automatic backoff after 3 consecutive dismissals. Includes a scheduled or randomized daytime **Bell of Mindfulness** (`1–6` chimes/day inside quiet hours, skipping calls, DND, and Silent/Vibrate speaker output).
- **Retreat Planner & Multi-Tradition Quote Sanctuary:** Launch multi-block **Retreat Schedules** straight from the Home profile menu and open **Quote Sanctuary** in 2 taps from Quick Options to browse curated reflections across 11 traditions (*Christian Contemplative*, *Early Buddhist*, *Hindu · Yoga & Vedanta*, *Islamic & Sufi*, *Jain*, *Jewish Contemplative*, *Secular & Philosophical*, *Sikh*, *Taoist*, *Tibetan & Vajrayana*, and *Zen & Mahayana*), plus personal custom quotes, pinning, and favorites synced with home-screen widgets and their live setup preview.
- **Hands-Free Voice Assistant, Smartwatch & Quick Launch:** Control sessions and launch Grounding by voice via Android App Actions, dynamic Google Assistant shortcuts (`core-google-shortcuts`), `quiesce://` deep links, and `MediaSession` headset/watch transport controls (intentionally omitting `SET_TIMER` so cooking timers stay untouched). Includes **Always-On Display / Lock Screen** live updates, **Smartwatch Notification Bridge & Wrist Cues** (across warm-up, intervals, open-ended stages, and re-entry cool-off), per-profile Quick Sit Options, resizable home-screen widgets, and a Quick Settings tile.
- **Portable Data Ownership & Migration:** Practice tags, private reflections, manual offline entry, optional write-only **Health Connect** sync (preserving each session's original timezone offset), Android Auto Backup, full-fidelity **JSON / CSV** export & import (5 MB bounded safety cap), and a 1-tap **Insight Timer CSV** migration importer.
- **Accessibility-First (WCAG 2.2 AA/AAA):** Includes **High-Visibility Mode** (designed for glasses-off use), ≥ 3:1 non-text contrast borders and timer tracks, **Visual Bell Pulse**, distinct haptic cues, automatic **Switch Access** volume-key yielding, ordered TalkBack traversal with discrete phase announcements and custom clock actions, hands-free voice control, OS Bold Text & 200% font scaling, `48dp+` touch targets, and live Reduce Motion support.

---

## Privacy & Permissions

Quiesce is **100% offline-first**. It does **not** request the Android `INTERNET` permission, has no user accounts, and includes no analytics, crash reporting, or advertising SDKs.

| Permission | Purpose | Optional? |
| :--- | :--- | :--- |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `WAKE_LOCK` | Keeps timer timing accurate and bells/ambient audio smooth while locked | Core |
| `VIBRATE` | Gentle haptic cues for bells, silent/vibe-only mode, and eyes-free somatic breath pacing | Core |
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
├── audio/       # Real-time 32-bit float stereo DSP ambient, gentle-onset bells, custom bell loader, routing
├── data/        # Room entities/DAO, DataStore preferences, JSON/CSV & Insight Timer import, presence stats, quotes
├── health/      # Optional write-only Health Connect Mindfulness integration
├── reminder/    # Routine-anchored Daily Reminder & scheduled/random Bell of Mindfulness schedulers
├── service/     # Foreground MeditationTimerService, DND manager, Quick Settings tile, Watch bridge
├── ui/          # ViewModel, screens (Timer, Grounding, History, Settings, Retreat, Onboarding), icons, M3 theme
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

# Run offline pure-JVM suites (DSP, breath pacing, voice, consistency, and reliability tests)
./gradlew :app:testDebugUnitTest \
  --tests "com.example.ExampleUnitTest" \
  --tests "com.example.VoiceAssistantTest" \
  --tests "com.example.AuditFixesTest" \
  --tests "com.example.PowerFeaturesTest" \
  --tests "com.example.Tier1And2FeaturesTest"
```

> **Note:** No API keys or external services are required to build or run Quiesce.

---

## Contributing & Community

Contributions that align with Quiesce's minimalist, accessible, offline-first philosophy are warmly welcome!

- Explore the philosophy and research whitepaper at [sites.google.com/view/quiesce](https://sites.google.com/view/quiesce).
- Read [CONTRIBUTING.md](CONTRIBUTING.md) before opening a pull request.
- Please follow our [Code of Conduct](CODE_OF_CONDUCT.md).
- Report security or privacy concerns privately via [SECURITY.md](SECURITY.md).
- See recent updates in [CHANGELOG.md](CHANGELOG.md).

## License

This project is licensed under the **MIT License** — see the [LICENSE](LICENSE) file for details.
