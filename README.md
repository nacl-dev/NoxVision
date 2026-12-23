<h1 align="center">NoxVision</h1>

<p align="center">
  <b>Thermal live view and field companion for Guide Sensmart cameras on Android.</b><br>
  Wi-Fi pairing, stable RTSP stream, camera control, red-light night mode and a hunting assistant that works offline.
</p>

<p align="center">
  <a href="https://play.google.com/store/apps/details?id=com.noxvision.app"><img alt="Google Play" src="https://img.shields.io/badge/Google_Play-Download-0F9D58?style=flat-square&logo=googleplay&logoColor=white"></a>
  <a href="https://github.com/nacl-dev/NoxVision/releases"><img alt="Releases" src="https://img.shields.io/github/v/release/nacl-dev/NoxVision?include_prereleases&style=flat-square&label=release"></a>
  <img alt="Android 7.0+" src="https://img.shields.io/badge/Android-7.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white">
  <img alt="Kotlin 2.4" src="https://img.shields.io/badge/Kotlin-2.4-7F52FF?style=flat-square&logo=kotlin&logoColor=white">
  <img alt="Jetpack Compose" src="https://img.shields.io/badge/Jetpack_Compose-Material_3-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white">
  <a href="LICENSE"><img alt="License: MIT" src="https://img.shields.io/badge/License-MIT-yellow?style=flat-square"></a>
</p>

<p align="center">
  <a href="https://ko-fi.com/nacl_dev">☕ Support on Ko-fi</a> ·
  <a href="docs/FAQ.md">FAQ</a> ·
  <a href="docs/device-reticle-support.md">Device reticle</a> ·
  <a href="CHANGELOG.md">Changelog</a> ·
  <a href="PRIVACY_POLICY.md">Privacy</a> ·
  <a href="https://github.com/nacl-dev/NoxVision/issues">Issues</a>
</p>

<p align="center">
  <img src="docs/screenshots/live.png" width="230" alt="Live view with HUD and blurred backdrop">
  &nbsp;
  <img src="docs/screenshots/live-redlight.png" width="230" alt="Live view in red-light mode">
  &nbsp;
  <img src="docs/screenshots/hunt.png" width="230" alt="Hunt overview with legal daytime, wind and stands">
</p>
<p align="center"><sub>Rendered from the app's UI tests with a simulated thermal image.</sub></p>

---

## Highlights

| | |
| --- | --- |
| **Live view built for the field** | Full-screen thermal stream with a HUD that fades out, large shutter and record buttons for gloved hands, zoom steps, and a blurred backdrop that fills the screen without stretching the 4:3 image. Portrait and landscape. |
| **Red-light mode** | Turns the whole interface deep red to protect night vision. On, off, or automatically between sunset and sunrise. |
| **Reliable connection** | One-tap pairing with the camera hotspot, step-by-step connection status with a specific error per step, and a stream that survives rotation and resumes after the app was in the background. |
| **Camera control** | Palettes, brightness, contrast, hotspot, image enhancement, zoom, audio, NUC, thermal measurement settings and the camera's own reticle on supported models. |
| **Hunting assistant** | Legal daytime per § 19 BJagdG, sun and moon, wind now and for the next hours, which stand suits the current wind, and the bag of the hunting year. |
| **On-device AI** | Optional detection of people, vehicles and animals in the thermal image with a distance estimate. Runs fully on the phone. |
| **Private by design** | No account, no cloud. Media, settings and hunting data stay on the device. |

## Features

### Live view and camera

- RTSP live view over TCP from the camera hotspot (default `192.168.42.1`), letterboxed in the camera's aspect ratio
- HUD with status, recording timer, zoom rail (1×–4×) and quick chips for palette, app reticle, AI detection, NUC and disconnect
- Image sheet over the live view: palette, brightness, contrast, hotspot marker, image enhancement, backdrop on/off
- Photos and video recordings, saved to the phone gallery; in-app gallery for phone and camera media
- App crosshair overlay (four styles) and the hardware reticle on models that support it — see the [Device Reticle Support Guide](docs/device-reticle-support.md)
- Thermal measurement settings: emissivity, distance, humidity, reflected temperature, NUC shutter

<p align="center">
  <img src="docs/screenshots/live-landscape.png" width="600" alt="Live view in landscape with tool rail and capture controls">
</p>

### Connection

- Joins the camera Wi-Fi from inside the app (Android 10+) and binds the app to it, so streaming and camera control use the same link
- Connection screen shows each step (Wi-Fi, video stream) with a concrete error message and a retry button
- Camera address and HTTP port can be changed; only local network addresses are accepted
- The Wi-Fi password is stored encrypted with a key in the Android Keystore

### Hunting assistant

- **Today:** legal shooting time for hoofed game (1.5 h before sunrise to 1.5 h after sunset, wild boar excepted; state law may differ), sunrise, sunset and moon phase — calculated offline
- **Wind:** current direction and speed, gusts, and an hourly wind timeline for the evening
- **Stands for this wind:** each stand stores the wind directions it can be hunted with; the overview marks stands as good or unfavourable for the current wind
- **Kill records:** date and time, game type and sex/age class, weight, position, stand, shot distance, calibre, game tag, Trichinella sample number, tracking flag, photo, notes; moon phase and weather are added automatically
- **Bag list** per hunting year (1 April – 31 March) with CSV and PDF export
- **Tracking (Nachsuche):** waypoints for the shot site, blood trail, last seen and recovery, with compass
- **Hunting seasons** for each of the 16 German states with source and date (no liability for accuracy; the official ordinance decides), **offline maps** with stands, waypoints and tracks
- **Follow-up search:** compass, waypoints and recorded track, assigned to a kill
- **Backup** of kills with photos, stands, waypoints and tracks to a file
- Weather and hourly wind from [MET Norway](https://api.met.no) — no API key; data licensed CC BY 4.0

<p align="center">
  <img src="docs/screenshots/connect.png" width="230" alt="Connection screen with step status and error message">
  &nbsp;
  <img src="docs/screenshots/design-system.png" width="230" alt="NoxVision design system components">
</p>

### Languages

German, English, French, Spanish, Italian, Dutch, Polish, Ukrainian.

## Supported cameras

NoxVision targets Guide Sensmart thermal cameras. Compatibility varies by model and firmware.

| Series | Examples | Notes |
| --- | --- | --- |
| TE | TE211M (primary test device), TE211, TE411, TE421 | Monoculars; TE211M has no hardware reticle |
| C | C400, C640, C800 | Handheld |
| D | D160, D192, D384, D400 | Industrial modules |
| B | B160, B256, B320 | Entry-level modules |
| PS | PS series | Compact models |

Cameras that expose RTSP at `192.168.42.1:8554` typically work for streaming. Advanced features depend on the model and firmware. See the [FAQ](docs/FAQ.md) for details.

## Install

| Channel | For | Package |
| --- | --- | --- |
| [Google Play](https://play.google.com/store/apps/details?id=com.noxvision.app) | Everyone | `com.noxvision.app` |
| [GitHub pre-releases](https://github.com/nacl-dev/NoxVision/releases) | Testers | `com.noxvision.app.preview` |

Preview builds install as **NoxVision Preview** next to the Play version, with their own settings and hunting data. They are release builds (R8) signed with a debug key, so Android asks to allow installing from your browser or file manager. Devices with a 64-bit ARM CPU (arm64-v8a) and Android 7.0 or newer are supported.

## Build from source

**Requirements:** JDK 21, Android SDK with platform 37. No API keys are needed.

```bash
git clone https://github.com/nacl-dev/NoxVision.git
cd NoxVision
./gradlew assembleDebug                      # debug APK
./gradlew testDebugUnitTest lintDebug        # unit, Robolectric and screenshot tests, lint
./gradlew assembleRelease -PpreviewBuild     # installable R8 preview build (debug-signed)
```

Store releases are signed with an upload key read from `local.properties` or environment variables (`UPLOAD_STORE_FILE`, `UPLOAD_STORE_PASSWORD`, `UPLOAD_KEY_ALIAS`, `UPLOAD_KEY_PASSWORD`).

Screenshot tests write PNGs of the UI in both palettes to `app/build/outputs/screenshots/`. CI runs tests, lint and the release build on every pull request; pushing a tag like `v2.1.0-preview.1` — or a commit with `[preview-release]` in its message — publishes a preview APK as a GitHub pre-release.

### Architecture

```
ui/            Compose screens (NoxApp shell, live/, hunting/, dialogs/), LiveViewModel
ui/theme/      NoxTheme design tokens: colors (dark, red-light), type scale, spacing, shapes
ui/components/ Reusable components: HUD chip, shutter, zoom rail, status stepper, bottom sheet
camera/        CameraSession: LibVLC player, Wi-Fi request, REST client, recording
network/       Camera Wi-Fi pairing (WifiNetworkSpecifier)
hunting/       Room database (schema in app/schemas), weather, sun and moon, bag list logic
detection/     LiteRT object detection
```

The camera session lives in the ViewModel, so the stream and a running recording survive rotation and other configuration changes. Room schemas are exported to `app/schemas/` and migrations are tested against them.

## Support NoxVision

NoxVision is free and open source. Because it talks directly to physical thermal cameras, development and compatibility testing need the actual hardware — and thermal cameras are expensive.

Community support helps fund cameras for compatibility testing, hardware for additional Guide models, Android test devices, and continued maintenance.

**[☕ Support NoxVision on Ko-fi](https://ko-fi.com/nacl_dev)** · more in [Hardware & Community Support](docs/SUPPORT.md)

NoxVision remains free and open source whether or not you contribute.

## Documentation

- [FAQ](docs/FAQ.md) — downloads, compatibility, troubleshooting
- [Device Reticle Support Guide](docs/device-reticle-support.md) — hardware reticle support and testing
- [Support & Hardware Fund](docs/SUPPORT.md) — hardware goals and funding
- [Changelog](CHANGELOG.md)
- [Contributing Guide](CONTRIBUTING.md)
- [Privacy Policy](PRIVACY_POLICY.md)

## Contributing

Bug reports and feature requests: [GitHub Issues](https://github.com/nacl-dev/NoxVision/issues).
Please include the camera model and firmware, Android device and version, NoxVision version, and the steps to reproduce.

Contributions are welcome — see [CONTRIBUTING.md](CONTRIBUTING.md).

## License

MIT — see [LICENSE](LICENSE). Bundled fonts (Barlow Condensed, IBM Plex Mono) are licensed under the SIL Open Font License; weather data from MET Norway is licensed under CC BY 4.0.

## Disclaimer

NoxVision is an independent open-source project and is **not affiliated with, endorsed by, or sponsored by Guide Sensmart / Guide Infrared**. Camera functionality varies between models and firmware versions; features marked experimental or model-dependent should be verified on the actual hardware. Hunting-law information in the app is guidance only and does not replace the law of your state.
