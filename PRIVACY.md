# Privacy Policy — VolumeFader

**Last updated:** December 10, 2026

**VolumeFader** is an open-source Android application created by **Carlo Monjaraz-Tec**.

## Data Collection

VolumeFader **does not collect, store, transmit, or share any personal data, usage analytics, telemetry, or crash reports**.

* The app does **not** request the `INTERNET` permission and makes **zero network connections**.
* There are no ads, no third-party SDKs, and no tracking of any kind.

## Local Storage

Your preferences (fade duration, hold duration, fade curve, sleep mode, and volume-restore toggle) are stored strictly locally on your device using Android `SharedPreferences` and never leave your phone.

## Permissions Used

VolumeFader requests only the minimum system permissions required to fade audio reliably:

* **`MODIFY_AUDIO_SETTINGS`**: Adjusts media stream volume during an active fade and pauses playback when the timer finishes.
* **`FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_MEDIA_PLAYBACK`**: Keeps the countdown timer running reliably while the screen is off.
* **`POST_NOTIFICATIONS`**: Displays the live timer notification with `+5 min` and `Cancel` controls.
* **`WAKE_LOCK`**: Prevents the CPU from suspending mid-fade while the screen is locked.

## Contact

If you have any questions about this policy, please open an issue on GitHub:
[https://github.com/carlomontec/VolumeFader/issues](https://github.com/carlomontec/VolumeFader/issues)
