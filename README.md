# Stillness

A minimalist, distraction-free OLED meditation timer and practice tracker for Android—designed for daily practice without accounts, subscriptions, ads, or clutter.

## Highlights

- **Distraction-Free OLED Interface:** Pure black (`#000000`) or deep charcoal (`#121212`) theme with subtle Sandalwood Gold accents and a breathing progress dial.
- **Flexible Sessions:** Supports timed countdowns, open-ended **Free Sit** count-up sessions, warm-up delays, and optional **Overtime** tracking past the ending bell.
- **Custom Synthesized Stereo Audio:** Procedural stereo bells (Tibetan Bowl, Tingsha Cymbals, Zen Gong, Soft Woodblock, Chime) and seamless ambient soundscapes (Rain, Stream, Brown Noise, Pink Noise) with independent volume sliders, configurable strike counts, and custom strike intervals (e.g., for bowing between strikes).
- **Per-Session Profiles & Quick Toggles:** Save distinct presets for different times of day and override Do Not Disturb, Overtime, or Keep Screen Awake per session directly on the timer screen.
- **Multi-Tradition Contemplative Quotes:** Curated reflections across Buddhism (Pali & Theravada), Zen & Mahayana, Christian Contemplative, Hindu · Yoga & Vedanta, Islamic & Sufi, Jewish Contemplative, Taoist, and Secular & Philosophical traditions. Blend any combination of traditions or disable quotes completely.
- **Adaptive Dark-Room & AOD Support:** Keep Screen Dimly Awake respects lower system/Adaptive Brightness in dark rooms, paired with an optional silent Always-On Display / Lock Screen countdown notification.
- **Practice Log, Widgets & Backup:** Monthly calendar, streak tracking, weekly summary charts, optional session notes, offline manual entry, resizable 1×1 and quote home-screen widgets, Quick Settings tile, Android Auto Backup, and full JSON/CSV export and import.
- **Accessibility-First:** Includes **High-Visibility Mode** (designed for glasses-off use), **Visual Bell Pulse**, distinct eyes-closed haptic cues, TalkBack semantics, OS Bold Text & large font scaling, and Reduce Motion support.

## Privacy

Stillness is completely offline-first. No user accounts, no analytics, and no remote tracking. Your sessions and presets live locally in Room and DataStore, with optional Android Auto Backup and user-controlled JSON/CSV export.

## Built With

- **Kotlin** & **Jetpack Compose** (Material 3)
- **Room** & **Jetpack DataStore**
- **Foreground Service** (`MeditationTimerService`) with `AudioTrack` stereo synthesis & audio-focus interruption handling
- **AppWidgets** & **Quick Settings TileService**
