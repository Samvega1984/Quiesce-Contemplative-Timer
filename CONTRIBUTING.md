# Contributing to Quiesce — Contemplative Timer

Thank you for your interest in contributing to **Quiesce**. This project is built to stay calm, minimalist, accessible, and completely offline-first—without accounts, ads, telemetry, or unnecessary feature bloat.

## Guiding Principles

Before proposing a feature or opening a pull request, please keep Quiesce's core design principles in mind:

- **Minimalism over bloat:** Every setting or UI element should genuinely support contemplative practice without cluttering the timer screen.
- **Offline-first & zero tracking:** Quiesce intentionally omits the Android `INTERNET` permission. Contributions must not introduce analytics, telemetry, remote APIs, or third-party tracking SDKs.
- **Accessibility by default:** Maintain clear contrast, at least `48.dp` touch targets, TalkBack semantics (`contentDescription` / `stateDescription`), large font scaling support, and Reduce Motion friendliness.
- **Tradition-inclusive & neutral:** Keep default experiences non-sectarian and welcoming to secular and multi-tradition practitioners alike.

## How to Contribute

### Reporting Bugs

Use the **Bug Report** issue template and include:
- Android version and device model
- Steps to reproduce the issue
- Expected vs. actual behavior
- Screenshots or logs (if applicable)

### Suggesting Improvements

Use the **Feature Request** issue template and describe the contemplative practice need you are solving, along with how it fits cleanly without complicating the core timer experience.

### Submitting a Pull Request

1. Fork the repository and create a branch from `main` (e.g., `fix/bell-fadeout` or `feat/stage-shortcuts`).
2. Keep changes focused and modular, following existing Kotlin and Jetpack Compose (Material 3) conventions.
3. Add or update unit/Robolectric tests in `app/src/test/` for any logic or bug fix.
4. Verify the project compiles and all local tests pass:
   ```bash
   ./gradlew :app:assembleDebug
   ./gradlew :app:testDebugUnitTest
   ```
5. Open a Pull Request using the PR template and clearly summarize what changed and why.

## Code of Conduct

All contributors and community members are expected to follow the [Code of Conduct](CODE_OF_CONDUCT.md).
