# Changelog

All notable changes to **Quiesce — Contemplative Timer** are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [38.0] - 2026-12-26

### Added
- **Focused Level-2 Quick Sit Options:** Expanded the Level-2 **Sit Options** bottom sheet with compact 1-tap **Ending Bell** & **Ambient Soundscape** pickers (with live audio preview that stops cleanly on dismiss or sit start) alongside a balanced 3×2 grid of per-sit toggles (`Auto DND`, `Keep Awake`, `Silent / Vibe`, `Overtime`, `Breath Halo`, `High Visibility`), keeping set-and-forget display preferences cleanly in App Settings.
- **Level-1 Pre-Sit Audio Safety Pills:** Quietly surfaces alarm-critical states directly on the idle Timer canvas—including **Headphones-Only** active while unplugged and **Ending Bell set to None**—alongside the muted-volume heads-up so sits never end unexpectedly in silence.
- **2-Minute & 3-Minute Silent Closing Buffer + Quiet Post-Sit Close:** Extended the Post-Bell **Cool-Off / Re-Entry** buffer from `60 s` to `180 s` (`Off · 15s · 30s · 1m · 2m · 3m`) with clean `MM:SS` formatting (defaulting *Centering Prayer 20m* to a 2-minute silent close), and added **Quiet Post-Sit Close** in App Settings to log the session, ring out the bell, and return directly to the dim OLED canvas with a subtle confirmation instead of a bright overlay.
- **Soft-Knee Bell-Over-Ambient Acoustic Balancing:** Added ambient-aware comfort-corridor bell balancing when a soundscape is actively playing (preserving exact 1:1 volume control when ambient is silent, faded out, or routed to the Alarm stream) so turning ambient up won't bury soft bells and turning ambient down with higher device volume won't produce startling bells. Upgraded bell-triggered ambient ducking with a 65 ms pre-duck look-ahead, smooth 55 ms attack, and −7.5 dB dip.

### Changed
- **Dark-Room Nocturnal Dimming & Unified Warm Dial Palette:** Preserved full WCAG 2.2 AA/AAA contrast on idle, Paused, Settings, and High-Visibility states while softly lowering dial, numeral, track, and Pause/Stop luminance during active **Keep Screen Dimly Awake** sits—fading disabled top-bar chrome near-transparent while running and dimming controls further when the clock is hidden. Unified Warm-Up (*"Settle in"*) and Cool-Off (*"Gentle re-entry"*) onto calm Alabaster digits with a softer Sandalwood Gold progress arc for seamless, warm-spectrum transitions.
- **WCAG 2.2 Contrast, TalkBack & Reduce Motion Hardening:** Raised interactive control borders, progress track, and focus outlines to ≥ 3:1 rendered contrast on both Pure Black OLED and Deep Charcoal (≥ 4.5:1 in High-Visibility Mode). Added explicit semantic traversal order on the Timer screen, discrete `LiveRegionMode.Polite` phase-transition announcements (zero ticking countdown chatter), a `CustomAccessibilityAction` for clock pause/resume, and a static opacity cross-fade fallback for Eyes-Open Grounding under Reduce Motion.
- **Switch Access Auto-Yield:** Automatically yields hardware `KEYCODE_VOLUME_UP` / `KEYCODE_VOLUME_DOWN` interception whenever Android Switch Access is active so two-switch navigation is never blocked.
- **Humane Onboarding & Alarm-Stream Clarity:** Updated Step 2 (*Daily Rhythm*) onboarding wording to match Quiesce's default *Presence & Grace* consistency model, and added calm guidance (with an inline **Test Bell** button) when **Play Bells on Alarm Stream** is used alongside ambient soundscapes.

### Fixed
- **Cool-Off Progress Ring & Phase-Aware Pause:** Animated the post-bell Cool-Off progress arc (previously frozen at 100%) and tracked the paused origin phase so pausing during Warm-Up, Cool-Off, or Overtime displays the true clock, ring color, and safe **Resume / Finish** controls without offering *Discard Quietly* on a completed sit.
- **Timer Lifecycle, Open-Ended Stages & Retreat Isolation:** Guarded asynchronous Overtime and Grounding shutdowns against stopping a newly started session, added missing ambient auto-stop fades, MediaSession sync, and exact pause elapsed tracking in open-ended final stages, prevented Retreat breaks from inheriting Cool-Off buffers (and unlinked Retreat sit blocks from inheriting active multi-stage presets), cleared linked presets when switching a Retreat block to Break, formatted pre-end watch cues under 60 seconds accurately, and restored the saved base profile if the OS terminates the service mid-session.
- **Smartwatch & Audio Engine Reliability:** Bound notification/watch **Stop** actions under 30 seconds to quiet discard (no ending bell when nothing is logged), preserved active ambient ending/auto-stop fades when preferences sync mid-fade, added missing smartwatch wrist cues for open-ended stage intervals and Cool-Off entry, removed frozen text beside the watch re-entry chronometer, and fixed natural strike-interval readouts when the ending bell is set to **None**.
- **Voice Assistant Profile Matching & Intent Guards:** Expanded `VoiceCommandParser` intent guards to accept all supported App Action extras (`exercise.name`, `exercise.duration`, `preset_name`, `open_session`) and added whole-word phrase matching so multi-word contemplative profiles (such as *"Zen Sit"* or *"Breath Focus"*) resolve reliably without hijacking generic *"meditation"* queries.
- **Daytime Mindfulness Bell Stream Restoration & Bounds:** Restored the user's preferred Alarm audio stream setting after playing daytime Mindfulness Bell chimes (while still isolating daytime chimes to the Media stream) and prevented an out-of-range crash when random bell start hours reach `23`.
- **Travel-Safe Civil Dates, Widgets & Heatmap Hit-Testing:** Aligned today's goal progress, Practice Insights, History timeframe filters (`Last 30 Days`, `This Year`), and Health Connect exports with each session's recorded local calendar day and UTC offset, rejected impossible ISO dates (such as Feb 31) during parsing, synced the Widget Configuration preview with full Quote Sanctuary settings (source mode, favorites, pins, and personal quotes), fixed 12-week Presence Heatmap tap hit-testing on wide screens, and sanitized preset updates when completing onboarding.

## [36.0] - 2026-12-25

### Changed
- **Quick Breath-Cycle Picker & 2-Tap Power Shortcuts:** Added a **Breaths** mode (`5–120 breaths` with quick presets, `-5 / -1 / +1 / +5` steppers, and live estimated duration) directly inside the Home quick duration picker. Added 2-tap shortcuts for **Retreat Rhythm** (inside the Home profile menu) and **Eyes-Open Grounding** & **Quote Sanctuary** (inside Quick Options) with zero added Home screen chrome.
- **Cleaner Settings Hierarchy:** Hid bell strike selectors when a bell is set to **None**, hid ambient volume and sound-engine controls when **Silence** is selected, grouped **Gentle Bell Onset**, **Alarm Audio Stream**, **Open Session Safety Cap**, and **Background Timer Reliability** into a collapsible **Audio & Timer Reliability** card (auto-expanding if battery optimization needs attention), and folded the 13 Quote Tradition chips behind an expandable summary row.
- **Streamlined History Layout:** Unified **Monthly Calendar** and **12-Week Presence Heatmap** behind a single 1-tap toggle and tucked the 7-day / 30-day trend chart inside the collapsible **Insights & Daily Trends** card so logged sessions sit higher on screen.

### Fixed
- **Cool-Off Audio & Focus Safety:** Extended headphone-unplug (`ACTION_AUDIO_BECOMING_NOISY`) and incoming-call audio-focus interruption handling to the post-bell **Cool-Off** phase.
- **Breath-Cycle Halo & Status Sync:** Preserved the active breath-pacer override across timer ticks on breath-cycle profiles, kept Quick Options status tiles consistent, capped Home status pill overflow icons (`+N`), and synced the Organic Breath Swell cadence label with multi-phase rhythms (Box, 4-7-8, Cyclic Sighing).
- **Grounding Screen Awake & Live Reduce Motion:** Kept the screen awake (without dimming) while viewing the eyes-open Grounding breathing wave and refreshed Reduce Motion dynamically on resume.
- **Debounced Text Persistence & Audio Polish:** Flushed pending Opening/Closing ritual text, Routine Anchor, and reminder text drafts cleanly when navigating back, showed an accurate Alarm-volume muted heads-up when Alarm Stream is active, adjusted early-stop copy when closing bells are silent, and stopped bell previews cleanly when switching Settings tabs.

## [35.0] - 2026-12-25

### Added
- **Eyes-Free 0.1 Hz Somatic Breath Pacer & Cycle-Count Targets:** Added fixed **Resonance 0.1 Hz** (`4.5s / 5.5s`), **Cyclic Sighing** (`3.0s + 1.5s / 6.0s` double-crest), **Box** (`4-4-4-4`), **4-7-8**, and a **0.1-second precision custom breath editor** with three eyes-free cues: amplitude-modulated haptic waves (with crisp 12 ms fallback taps on devices without amplitude control), soft harmonic tone swells, and an ultra-dim OLED breathing halo. Sessions can also target a **breath-cycle count** (`10–60 breaths`) instead of a fixed clock duration.
- **Startle-Free Acoustics, Alarm Stream & Local Custom Bell Import:** Added **Gentle Bell Onset** (30–60 ms half-cosine attack ramp, enabled by default to prevent acoustic startle), optional **Alarm Audio Stream** routing (so bells still ring when media volume is muted), and local `.wav` / `.ogg` / `.flac` custom bell import via Android Storage Access Framework (zero storage permissions required).
- **Multi-Stage Ritual Frames, Cool-Off & Open-Ended Final Stages:** Added optional 15–60 s post-end silent **Cool-Off / Re-Entry** phases (signaled by a half-strength soft transition chime), optional silent **Opening & Closing text frames** displayed briefly before screen dim, open-ended final stages (`durationSec = -1`) inside multi-stage rituals, and a configurable **Wake-Lock safety cap** (`1–8 hours`, default 4 h) to protect overnight battery life.
- **Non-Punitive Consistency Engine & 12-Week Presence Heatmap:** Replaced rigid zero-day streaks as the default metric with **Rolling 30-Day Presence** (`X of 30 days`), **Weekly Rhythm with 1–2 Grace Days**, a low-contrast monochrome **12-Week Presence Heatmap** (timezone-safe civil dates, never red for empty days), opt-in classic streaks, and a master **Hide All Statistics** toggle.
- **Routine-Anchored If–Then Cues & Random Mindfulness Bell:** Added 1-line implementation-intention **Routine Anchors** (*"After I [routine], I will sit [X min / breaths]"*) with a direct 1-tap **"Begin [Preset]"** notification action, automatic cue backoff after 3 consecutive un-sat dismissals, and randomized daytime **Bell of Mindfulness** chimes (`1–6` chimes/day inside your quiet window).
- **Trauma-Informed Grounding, Neutral Affect Tags & Insight Timer Migration:** Added a 2-tap (and hands-free voice) **Eyes-Open Grounding** screen (4 s / 6 s Sage Mist exhale wave + exteroceptive sensory anchors), guilt-free early exit (*"Log X min?"* with zero *"Incomplete"* or *"Failed"* labels), optional 1-tap neutral post-sit **Affect Tags** (*Settled*, *Restless*, *Clear*, *Heavy*, *Grateful*), a 1-tap **Insight Timer CSV** migration importer, and full-fidelity JSON/CSV backup including civil dates, affect tags, rituals, and retreats.
- **Retreat Planner & Personal Quote Sanctuary:** Added multi-block **Retreat Schedules**, personal custom quotes, quote pinning, and favorites alongside the 11 curated contemplative traditions.

### Fixed
- **Cold-Start Audio & Schedule Restoration:** Restored 0.1 s breath cadence, Gentle Bell Onset, Alarm audio stream routing, and randomized Bell of Mindfulness schedules reliably on cold launch from app, widgets, Quick Settings tile, and `BOOT_COMPLETED`.
- **Custom Bell Tail & Reminder Dismissal:** Ensured imported custom bells ring out through their full natural decay tail without clipping, and auto-dismissed the Daily Practice Reminder notification when tapping its direct **"Begin [Preset]"** action.
- **Smartwatch, Accessibility & Older-API Hardening:** Passed resolved durations (including breath-cycle targets) to `MediaSession` metadata for smartwatch progress bars, added full TalkBack live-region/heading semantics and 200% font-scale scrollability to the Grounding screen, and guarded Android API 24–25 haptic amplitude and notification channel settings for zero Lint errors.

## [34.0] - 2026-12-24

### Added
- **Hands-Free Voice Assistant & Google Gemini Compatibility:** Added Android App Actions (`shortcuts.xml` capabilities for `START_EXERCISE`, `PAUSE_EXERCISE`, `RESUME_EXERCISE`, `STOP_EXERCISE`, and `OPEN_APP_FEATURE`), dynamic per-profile Google Assistant shortcuts via `androidx.core:core-google-shortcuts`, a `quiesce://` deep-link router, and active-session `MediaSession` transport controls for voice and Bluetooth headsets. Saying *"Stop"* finishes and logs the session by default, while explicit phrases like *"Stop and discard"* or *"Stop without logging"* discard quietly. Generic `SET_TIMER` intents are intentionally omitted so cooking or kitchen timers are never intercepted.
- **Offline Regression Test Suites:** Added `VoiceAssistantTest`, `AuditFixesTest`, `PowerFeaturesTest`, and `Tier1And2FeaturesTest` pure-JVM suites verifying voice parsing, 0.1 Hz breath timing, non-punitive consistency, Insight Timer CSV import, ambient fade handoff timing, ringer-mode gating, concurrent profile seeding, bounded backup imports, and watch DND diagnostics without requiring network access.

### Fixed
- **Ambient Audio Pause/Resume & Preview Handoff:** Switched manual ambient stops to a smooth, click-free 45 ms exponential fade (~320 ms to silence, leaving 15–60 s session ending fades untouched) and moved cross-stream handoff coordination off the single-threaded ambient audio dispatcher so rapid pause/resume or preview transitions start immediately.
- **Mindfulness Bell Ringer-Mode Respect:** Daytime Bell of Mindfulness chimes now stay muted on device Silent mode and mute speaker chimes on Vibrate mode (while still allowing private headphone bells on Vibrate).
- **Voice Session Reset & Open Session Handling:** Discarding a voice-overridden session now restores the underlying saved profile's duration and stages on the idle dial, and requesting a timed voice session while **Open Session** is active automatically runs under a timed profile so ending bells and logged titles remain accurate.
- **Startup Profile Seeding Race:** Guarded `MeditationRepository.ensureDefaultPresets()` with a `Mutex` so concurrent app and ViewModel startup cannot insert duplicate default profiles.
- **Hardened Backup Imports:** Added a 5 MB bounded UTF-8 stream reader to prevent out-of-memory crashes on oversized files, and normalized/sanitized imported profile sound IDs, stages, and pre-ending bell intervals.
- **Reminders, Quick Settings Tile & Watch DND Reliability:** Ensured the daily reminder notification channel exists prior to posting, respected **Quiet Watch** (`setLocalOnly`) on daily reminders, added Mindfulness Bell schedule self-healing to the Quick Settings tile, deferred Watch channel creation until Watch bridging is enabled, and added an actionable **Channel DND Settings** hint in Watch settings when Auto Do Not Disturb is active.

## [33.0] - 2026-12-23

### Added
- **Reference-Grade 32-Bit Float Ambient DSP Engine:** Rebuilt offline real-time ambient synthesis with dual-seed `xoshiro256++` stereo decorrelation, Gaussian amplitude shaping, sample-rate-calibrated IIR filters (44.1 / 48 kHz native DAC rates), 25 Hz Butterworth DC/subsonic protection, and 1-LSB TPDF dither on 16-bit fallback.
- **Eight Equal-Loudness Soundscapes (−20 LUFS):** Added **Green Noise** (500 Hz mid-band with subtle stereo breeze), **Grey Noise** (volume-adaptive inverse ISO 226 equal-loudness contour), **Soft White** (de-sibilated above 8 kHz), and **Velvet Noise** (smooth sparse impulse noise) alongside rebuilt **Rain**, **Stream**, **Brown**, and **Pink** (7-pole Kellet cascade), all loudness-matched with seamless 40 ms crossfades.
- **Contemplative & Sleep-Health Sound Controls:** Added smooth logarithmic ending fades, configurable **REM-protective auto-fade timers**, optional **breath-synced ambient modulation**, gentle high-volume listening guidance, and a redesigned ambient soundscape card with live preview and inline **Test Bell** balance check.
- **Bell-Triggered Ambient Ducking:** Ambient soundscapes gently duck by −6 dB when meditation bells strike so bells always remain clear and warm even at high ambient volume.

### Changed
- **Adaptive Speaker, Bluetooth & Headphone Routing:** Live `AudioDeviceCallback` routing automatically engages **Phone Speaker Mode** (80 Hz subsonic protection + 185 Hz warmth shelf) on built-in phone speakers while delivering full-range 25 Hz audio to headphones, Bluetooth A2DP/LE Audio speakers, USB DACs, AUX, and HDMI—while keeping **Headphones-Only Audio Safety** strictly personal.
- **Battery & Older-Hardware Optimizations (Zero Quality Impact):** Increased session render chunks to 4096 frames with deeper underrun-safe buffering (keeping low-latency previews in Settings), capped synthesis at 48 kHz, put settled speaker/headphone filters to sleep automatically, and replaced per-sample transcendental calls with exact multiplicative recurrences and control-rate LFO interpolation.
- **Leaner Builds & Codebase Cleanup:** Replaced `material-icons-extended` with 28 lightweight local Material vector icons (`AppIcons`), removed unused Compose preview dependencies, deleted vestigial template colors, and cleaned up unreferenced strings and legacy audio helpers.

### Fixed
- **Compiler Warnings:** Removed redundant null checks in `MeditationTimerService` early-stop handling for a zero-warning release build.

## [30.0] - 2026-12-22

### Added
- **Per-Profile Behavior Overrides:** Customize **Auto Do Not Disturb**, **Overtime**, and **Keep Screen Dimly Awake** per session profile in **Session Settings** and **Quick Sit Options**, inheriting global **App Settings** defaults unless overridden.
- **Early-Stop Confirmation Dialog:** Ending an active session early now presents a calm choice to **Finish & Log** (when at least 30 seconds have elapsed), **Discard Quietly** (silent, no bell, no history entry), or **Resume**.
- **Collapsible App Settings:** Advanced and hardware-specific sections (**Reminders & Bell of Mindfulness**, **Sensors & Physical Controls**, **Smartwatch & Always-On Display**, and **Health Connect & Backup**) now fold into collapsible cards with concise live status summaries.
- **Tap-to-Edit Multi-Stage Sessions:** Tapping the timer clock on a multi-stage profile jumps directly to the expanded Multi-Stage Sequence editor in Session Settings.
- **Open-Source Repository Documentation:** Added MIT `LICENSE`, `CONTRIBUTING.md`, `CODE_OF_CONDUCT.md`, `SECURITY.md`, `CHANGELOG.md`, GitHub issue/PR templates, and README screenshots.

### Fixed
- **Reboot Persistence for Reminders:** Added `BOOT_COMPLETED` handling so both Daily Practice Reminders and the Bell of Mindfulness automatically reschedule after device restarts.
- **Notification ID Isolation:** Resolved a notification/request-code collision between Daily Practice Reminders and the Bell of Mindfulness.
- **Mindfulness Bell Call Safety & Smooth Fade-Out:** The Bell of Mindfulness now skips chiming during active phone/VoIP calls or incoming ringtones and smoothly tapers long bells before the broadcast window completes.
- **Headphones-Only USB Routing:** Excluded generic USB audio devices/DACs from personal headphone detection while preserving wired headsets, USB headsets, Bluetooth headphones, and hearing aids.
- **Active Session Guards:** Disabled History/Settings top-bar navigation and Settings audio previews during active sessions, and made Volume Up/Down eyes-closed controls consistent across Warmup, Running, Overtime, and Paused phases.
- **Pre-Ending Bell Polish:** Automatically clears stale pre-ending bell values when shortening a profile or switching to Open Session, and suppresses non-stage interval bells within 10 seconds of the pre-ending bell.
- **Improved Dimmed Contrast:** Raised contrast on active-session controls, touch-lock pills, and muted labels to meet WCAG AA readability on OLED backgrounds.
