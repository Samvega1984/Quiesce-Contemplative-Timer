# Security Policy

## Privacy & Security Architecture

**Quiesce — Contemplative Timer** is built to minimize attack surface by design:

- **Offline-only:** The app does not declare the Android `INTERNET` permission and performs zero network requests.
- **Local storage:** Practice history, notes, profiles, and preferences stay locally on the user's device via Room and Jetpack DataStore.
- **Least-privilege permissions:** Optional capabilities (Notifications, Do Not Disturb access, write-only Health Connect Mindfulness sync) are strictly opt-in.

## Supported Versions

Security fixes are provided for the latest release version of Quiesce on the `main` branch.

## Reporting a Vulnerability

If you discover a security or privacy issue—such as an unintended data leak, backup parsing issue, or permission flaw—please **do not** open a public GitHub issue.

Instead, please report it privately via email:

- **Email:** [Stewart.James.A@gmail.com](mailto:Stewart.James.A@gmail.com)

Include as much detail as possible (steps to reproduce, affected Android version, and potential impact). You can expect an initial acknowledgement within a few days and coordinated disclosure once a fix is verified.
