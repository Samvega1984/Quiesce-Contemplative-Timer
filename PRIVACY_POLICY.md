# Privacy Policy — Quiesce — Contemplative Timer

**Effective Date:** December 25, 2026  
**App Name:** Quiesce — Contemplative Timer  
**Package Name:** `com.aistudio.stillness.kvrxmp`  
**Contact:** [Stewart.James.A@gmail.com](mailto:Stewart.James.A@gmail.com)

---

## Summary

**Quiesce — Contemplative Timer** ("Quiesce", "the app") is designed to be completely private and offline-first.

- **No accounts or sign-ins**
- **No internet permission requested**
- **No analytics, telemetry, crash tracking, or advertising SDKs**
- **No personal data collected, sold, or shared with the developer or any third party**

All meditation logs, presets, and settings remain strictly on your device unless you choose to back them up using your own Android system backup, export them manually, or opt into Android Health Connect sync.

---

## 1. Data Stored Locally on Your Device

To provide timer functionality and track your personal practice, Quiesce stores the following information **locally on your device** (using Android's local Room database and Jetpack DataStore):

- **Practice Session History:** Session start time, timezone-safe civil date and UTC offset, duration, preset name, optional practice tags, optional neutral post-sit affect tags (*Settled*, *Restless*, *Clear*, *Heavy*, *Grateful*), and any optional session notes you choose to enter.
- **Custom Presets, Retreats, Quotes & Preferences:** Your saved timer profiles, multi-stage session sequences, breath-pacer timings, optional opening/closing text frames, retreat schedules, custom or favorited quotes, bell and ambient sound settings, volume levels, routine anchor text, reminder and Bell of Mindfulness schedules, and display/accessibility preferences.
- **Optional Imported Custom Bell Audio:** If you choose to import a local `.wav`, `.ogg`, or `.flac` bell via Android's system file picker (Storage Access Framework), a copy is stored strictly inside Quiesce's private local app storage for offline playback without requesting broad storage permissions.

Quiesce does not transmit any of this data off your device. The app does not even request the Android `INTERNET` permission.

---

## 2. Optional Android Health Connect Integration

Quiesce includes an **optional** Health Connect Sync feature that is **off by default**.

- **Permission Used:** `android.permission.health.WRITE_MINDFULNESS` (write-only).
- **What Is Written:** Only when you explicitly enable Health Connect Sync in Settings and grant permission, Quiesce writes completed mindfulness session records (`MindfulnessSessionRecord`) to Android Health Connect on your device, including session start and end times, timezone offsets, mindfulness session type (meditation, breathing, or movement based on your practice tags), preset title, and any optional tags or notes you added.
- **No Reading of Health Data:** Quiesce never requests read access to Health Connect and never reads your other health or fitness records.
- **Health Connect Limited Use Policy:** The use of information received from Health Connect will adhere to the [Health Connect Permissions Policy](https://support.google.com/googleplay/android-developer/answer/9888170), including the **Limited Use** requirements. Quiesce does not read, store externally, sell, share, or use Health Connect data for advertising, analytics, or any purpose other than writing your completed meditation sessions at your request.
- **Managing or Revoking Access:** You can turn off Health Connect Sync at any time inside Quiesce's Settings, or revoke permission directly in Android's Health Connect system settings.

---

## 3. Backups & Manual Exports

- **Android Auto Backup:** Quiesce supports standard Android Auto Backup for your local database and preferences. If you have Android device backup enabled in your phone's system settings, Android may automatically back up your app data to your private Google Drive account in accordance with Google's Privacy Policy. The developer has no access to your backups.
- **Manual Export & Import (JSON / CSV / Insight Timer CSV):** You may export or import your practice history, presets, and settings—or migrate historical sessions from an Insight Timer CSV export—using Android's standard system file picker (Storage Access Framework). All file parsing happens strictly on your device; exported files are saved only to the location you choose and are never uploaded by Quiesce.

---

## 4. Android Permissions Explained

Quiesce requests only the permissions required for its features:

- **Foreground Service (`FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`) & Wake Lock (`WAKE_LOCK`):** Keeps the timer accurate and plays bells and ambient audio smoothly while your screen is dimmed or locked.
- **Notifications (`POST_NOTIFICATIONS`, `POST_PROMOTED_NOTIFICATIONS`):** Displays optional ongoing timer countdown notifications, optional daily practice reminders, and optional daytime Bell of Mindfulness alerts that you configure.
- **Restart Scheduling (`RECEIVE_BOOT_COMPLETED`):** Automatically reschedules your optional daily reminder and Bell of Mindfulness after a device restart.
- **Vibration (`VIBRATE`):** Provides optional gentle haptic cues for bell strikes and eyes-free somatic breath pacing.
- **Do Not Disturb Access (`ACCESS_NOTIFICATION_POLICY`):** Optional, user-enabled feature that silences distractions during a session and automatically restores your previous Do Not Disturb state when the session ends.
- **Health Connect Mindfulness (`health.WRITE_MINDFULNESS`):** Optional, write-only sync of completed meditation sessions to Android Health Connect.

---

## 5. Data Retention & Deletion

Because all data is stored locally on your device, you have full control over it at all times:

- Delete individual sessions or presets directly inside the app.
- Clear all app data via **Android Settings → Apps → Quiesce → Storage → Clear storage**.
- Uninstall Quiesce to remove all locally stored app data.
- Any sessions previously synced to Android Health Connect can be managed or deleted directly inside Android's Health Connect app.

---

## 6. Children's Privacy

Quiesce does not collect personal information from anyone, including children under the age of 13 (or the applicable age of digital consent in your jurisdiction).

---

## 7. Changes to This Privacy Policy

If future updates to Quiesce introduce changes that affect how data is handled, this Privacy Policy will be updated at this URL with a revised effective date before those changes take effect.

---

## 8. Contact

If you have any questions about this Privacy Policy or Quiesce — Contemplative Timer, please contact:

**Email:** [Stewart.James.A@gmail.com](mailto:Stewart.James.A@gmail.com)
