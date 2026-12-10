<div align="center">
  <img src="docs/assets/logo.svg" width="168" alt="VolumeFader logo" />
  <h1>VolumeFader</h1>
</div>

[![License](https://img.shields.io/badge/License-Apache_2.0-blue.svg)](LICENSE)
[![Platform](https://img.shields.io/badge/Platform-Android_8.0+-green.svg)](https://developer.android.com)
[![Releases](https://img.shields.io/github/v/release/carlomontec/VolumeFader?label=Download%20APK)](https://github.com/carlomontec/VolumeFader/releases)

This app is meant to fade out your media volume over time—practical if you want to put music or podcasts on before going to sleep. It is lightweight, non-intrusive, free, and open source; built for personal use and shared here in case it is useful to someone else.

---

## Screenshots

| Rotary Timer | Live Fade | OLED Sleep Mode | Advanced Settings |
| :---: | :---: | :---: | :---: |
| ![Idle rotary timer](docs/screenshots/idle.png) | ![Active volume fade](docs/screenshots/fading.png) | ![Ultra-dim sleep mode](docs/screenshots/sleep_mode.png) | ![Advanced settings sheet](docs/screenshots/advanced.png) |

---

## How It Fades

You choose a short constant hold (`1`, `3`, or `10 min`) followed by the fade duration (`1–60 min`) and one of three fade curves in **Advanced Settings**:

![Volume vs. time fade curves](docs/assets/fade_curves.png)

---

## What It Does

* **Rotary timer (`1–60 min`):** Drag or tap around the circle to set the fade duration.
* **Hold before fade (`1`, `3`, or `10 min`):** Keeps your current volume constant for a few minutes before starting the fade.
* **Pauses media at zero:** Sends a pause signal when the volume reaches `0` (works with Tidal, Spotify, and standard media players).
* **Restores volume after pause:** Optionally waits `2.5s` after pausing and returns your phone to its starting volume for the next day.
* **Pure `#000000` OLED + Sleep Mode:** Uses pure black pixels and low-contrast grays; toggling **`sleep: on`** dims the UI further and lowers the app window brightness.
* **Quick Settings tile & notification controls:** Start or stop your saved preset from the Quick Settings shade, or tap `+5 min` / `Cancel` from the notification.
* **Offline:** No ads, no tracking, and no internet permission.

---

## Download & Install

1. Open the [**Releases page**](https://github.com/carlomontec/VolumeFader/releases) on your Android phone and download the latest `.apk` file.
2. Tap the downloaded file and allow **"Install unknown apps"** when Android prompts you.
3. **Optional (Xiaomi, Oppo, OnePlus, Huawei):** Open VolumeFader, tap **`...`** in the top-right corner, and if `background battery` says `restricted`, tap it and set Battery to **Unrestricted** so the system does not stop the timer when the screen turns off.

*(Tip: To add the Quick Settings shortcut, swipe down twice from the top of your screen $\to$ tap the **Edit (pencil)** icon $\to$ drag **VolumeFader** into your tiles.)*

---

## Development

See [DEVELOPMENT.md](DEVELOPMENT.md) for the technical architecture, fade curve formulas, project structure, and instructions for building from source.

---

## Author & License

Created by **Carlo Monjaraz-Tec** — licensed under the [Apache 2.0 License](LICENSE).
