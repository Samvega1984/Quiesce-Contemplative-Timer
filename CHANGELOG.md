# Changelog

All notable changes to **Quiesce — Contemplative Timer** are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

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
