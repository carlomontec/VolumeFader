# Development & Architecture

Technical reference for building and contributing to **VolumeFader**.

---

## Technical Architecture & Signal Modeling

VolumeFader is written in **100% Kotlin + Jetpack Compose** using standard Android APIs (`minSdk = 26`, `compileSdk = 35`, zero Google Play Services).

### Key Engineering Details

* **Manual Mid-Fade Re-Baselining:** Using `SystemClock.elapsedRealtime()` and live `VOLUME_CHANGED_ACTION` / `ContentObserver` monitoring, if the user adjusts hardware volume buttons mid-fade, `VolumeFadeService` re-anchors the curve from the new volume to reach `0` at the same target end time without fighting the user.
* **Reliable Media Pause:** `MediaPlaybackController` briefly requests permanent `AUDIOFOCUS_GAIN` (triggering `AUDIOFOCUS_LOSS` in Tidal, Spotify, and other players) alongside dispatching `KEYCODE_MEDIA_PAUSE`, then abandons focus after `500 ms` so morning alarms remain unaffected.
* **Background Resilience:** Runs inside a `mediaPlayback` Foreground Service with a `PARTIAL_WAKE_LOCK` and `SharedPreferences` persistence (`FadePreferences`).
* **Zero-Bloat Bundled Typography:** Offline **Iosevka** (`iosevka_light.ttf` and `iosevka_regular.ttf`) subsetted to Basic Latin (`19 KB` per weight), paired with adaptive + Material You monochrome launcher icons.

### Fade Curves

Given fade duration $T$, elapsed time $t \in [0, T]$, and normalized progress $p = \frac{t}{T} \in [0, 1]$, the remaining fraction $r = 1 - p \in [1, 0]$ maps to volume factor $f(r) \in [0, 1]$:

| Curve | Formula | Behavior |
| :--- | :--- | :--- |
| **Linear** *(default)* | $f(r) = r$ | Constant step-down rate across the fade duration |
| **Perceptual (dB)** | $f(r) = \dfrac{\ln(1 + 9r)}{\ln(10)}$ | Compensates for logarithmic human loudness perception at low steps |
| **Exponential** | $f(r) = r^2$ | Drops earlier from loud levels with a gentle, lingering quiet tail |

---

## Project Structure

```text
app/src/main/
├── AndroidManifest.xml
├── java/com/carlomontec/volumefader/
│   ├── MainActivity.kt                  # Dark edge-to-edge Compose host & permissions
│   ├── audio/
│   │   ├── AudioVolumeManager.kt        # STREAM_MUSIC control & live volume Flow
│   │   ├── FadeCurve.kt                 # Linear, Perceptual (dB), and Exponential curves
│   │   └── MediaPlaybackController.kt   # AudioFocus + KEYCODE_MEDIA_PAUSE controller
│   ├── data/
│   │   └── FadePreferences.kt           # SharedPreferences persistence
│   ├── model/
│   │   └── FadeModels.kt                # FadePhase, FadeConfig, and FadeStatus
│   ├── service/
│   │   ├── FadeTileService.kt           # Quick Settings Tile
│   │   └── VolumeFadeService.kt         # Foreground Service (Hold -> Fade -> Restore)
│   └── ui/
│       ├── screens/
│       │   └── MainFaderScreen.kt       # Rotary OLED UI, Sleep Mode & Advanced Sheet
│       └── theme/
│           ├── Color.kt                 # Pure #000000 OLED + Sleep Mode palettes
│           ├── Theme.kt
│           └── Type.kt                  # Bundled subsetted Iosevka FontFamily
└── res/
    ├── drawable/                        # Adaptive icon layers & monochrome notification icon
    ├── font/                            # Subsetted iosevka_light.ttf & iosevka_regular.ttf
    └── mipmap-anydpi-v26/               # Adaptive & Material You themed launcher icons
```

---

## Building from Source

* **Toolchain:** Android Studio Rabbit 2 (`AGP 9.5.3` / `Gradle 9.6.0` / `Kotlin 2.4.0` / `Android SDK 35`, `minSdk 26`)

```bash
git clone git@github.com:carlomontec/VolumeFader.git
cd VolumeFader

# Run unit tests
./gradlew test

# Build debug APK
./gradlew assembleDebug
```
