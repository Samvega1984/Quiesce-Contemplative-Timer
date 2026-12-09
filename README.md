# Quiesce — Contemplative Timer

A minimalist, distraction-free OLED meditation timer and practice tracker for Android—designed for daily contemplative practice without accounts, subscriptions, ads, or clutter.

## Highlights

- **Distraction-Free OLED Interface:** Pure black (`#000000`) or deep charcoal (`#121212`) theme with subtle Sandalwood Gold accents and a breathing progress dial.
- **Flexible Sessions:** Supports timed countdowns, open-ended **Open Session** count-up sessions, **Multi-Stage Sessions** (such as Metta → Breath Awareness → Open Awareness), warm-up delays, a customizable visual **Breath Pacer**, and optional **Overtime** tracking past the ending bell.
- **Custom Synthesized Stereo Audio:** Procedural stereo bells (Tibetan Bowl, Tingsha Cymbals, Zen Gong, Soft Woodblock, Chime) and seamless stereo ambient soundscapes (Rain, Stream, Brown Noise, Pink Noise) with independent volume sliders, configurable strike counts, custom strike intervals (e.g., for bowing between strikes), and random mindfulness bells.
- **Per-Session Profiles & Quick Toggles:** Save distinct presets for different times of day and override Do Not Disturb, Overtime, or Keep Screen Awake per session directly on the timer screen, plus optional eyes-closed volume-key controls.
- **Multi-Tradition Contemplative Quotes:** Curated reflections across Early Buddhist (Pali & Theravada), Zen & Mahayana, Christian Contemplative, Hindu · Yoga & Vedanta, Islamic & Sufi, Jewish Contemplative, Taoist, and Secular & Philosophical traditions. Blend any combination of traditions or disable quotes completely—automatically synced between the app and home-screen widgets.
- **Adaptive Dark-Room & AOD Support:** Keep Screen Dimly Awake respects lower system/Adaptive Brightness in dark rooms, paired with an optional silent Always-On Display / Lock Screen countdown notification.
- **Practice Log, Reminders, Widgets & Backup:** Monthly calendar, optional streak hiding (gentle 7-day consistency view), weekly summary charts, practice tags, optional session notes, offline manual entry, Health Connect sync, goal-aware daily reminders, resizable home-screen widgets, Quick Settings tile, Android Auto Backup, and full JSON/CSV export and import.
- **Accessibility-First:** Includes **High-Visibility Mode** (designed for glasses-off use), **Visual Bell Pulse**, distinct eyes-closed haptic cues, TalkBack semantics, OS Bold Text & large font scaling, and Reduce Motion support.

## Privacy

Quiesce is completely offline-first. No user accounts, no analytics, and no remote tracking. Your sessions and presets live locally in Room and DataStore, with optional Android Auto Backup, optional Health Connect sync, and user-controlled JSON/CSV export. See the full [Privacy Policy](PRIVACY_POLICY.md).

## Built With

- **Kotlin** & **Jetpack Compose** (Material 3)
- **Room** & **Jetpack DataStore**
- **Foreground Service** (`MeditationTimerService`) with `AudioTrack` stereo synthesis & audio-focus interruption handling
- **Health Connect**, **AppWidgets**, & **Quick Settings TileService**
