# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

## [2.2.0] - 2026-12-23

### Added
- Hunting seasons for each of the 16 German states instead of the federal seasons for all, with legal basis, version date, link to the source and the day it was compared with the official text (Bremen: gazette of 2019 only, marked as such). Seasons that depend on a condition are marked and never shown as open; temporary rules disappear when they end; from April 2027 the screen warns that the data may be outdated. A notice above the list excludes liability for accuracy.
- Backup: kills with photos, stands, waypoints and tracks as one zip file; importing adds to the existing data and skips duplicates.
- Map source "TopPlusOpen", the official map of the BKG, and saving the visible area for offline use with it (OpenStreetMap's servers do not permit that).
- Tracking (Nachsuche): record the walked track, assign waypoints and tracks to a kill, tracks shown on the map.
- The live stream reconnects by itself after a drop (up to six attempts); a running recording is saved first. A camera that vanished without closing the connection is noticed after about 20 seconds.

### Fixed
- Photos of kill records are copied into the app; before, they could no longer be opened after a restart.
- "Connect automatically" connects when the app starts, once a camera has been connected before. Wi-Fi name and password stay visible when it is off.
- The display stays on while the live view is running.
- Map: the required source notice is shown on every map.
- About dialog shows the real app version instead of 1.0.

### Changed
- Map tiles are kept in the app's data instead of its cache, so the system does not remove saved areas.
- The chosen federal state is remembered.

## [2.1.1] - 2026-12-14

### Fixed
- Map: the MapView is now detached when the map screen is left, so osmdroid's tile loader and the GPS location provider no longer outlive the screen; a late first GPS fix no longer animates a map that is gone, and saving the last map position can no longer crash.

### Changed
- "What's new" is not shown again for a 2.1.x patch update.
- Privacy policy: lists exactly when location is used (foreground only, no background location) and no longer mentions a microphone permission the app does not request.

## [2.1.0] - 2026-11-29

### Added
- Floating, translucent bottom dock instead of the standard navigation bar; content scrolls behind it. A round connect button in the middle pulses while idle, shows progress and a cancel icon while connecting, and a red dot after an error. The active tab shows its label with a thermal-gradient glow and a haptic tick; red-light mode stays red.
- Map opens centered on the user's position and remembers the last view instead of always showing all of Germany.
- Own map symbols for hunting stands and tracking waypoints in the accent color that grow with the zoom level.
- Shared controls in `NoxComponents.kt`: continuous `NoxSlider`, `NoxSwitchRow`, `NoxChoiceChips`, `NoxButton`.
- Hunt tab reworked around what matters on a sit:
  - **Legal daytime** for hoofed game (§ 19 BJagdG: 1.5 h before sunrise to 1.5 h after sunset; wild boar excepted), with sunrise, sunset and moon.
  - **Wind now and over the next hours** (direction arrows, speed, compass sector) from the hourly forecast.
  - **Stands for this wind**: each stand stores the wind directions it can be hunted with; the overview marks stands as good, unfavourable or calm for the current wind. Directions can be set when adding a stand on the map or edited in the overview.
  - **Bag of the current hunting year** (1 April – 31 March) per game type and sex/age class.
- Kill records: date and time can be set (entries made later keep the real time), plus stand, shot distance, calibre (prefilled from the last entry), game tag / certificate number, Trichinella sample number (wild boar, badger) and "tracking required". A short weather note is stored when the cached weather matches the kill time.
- Bag list grouped by hunting year with a year selector; CSV and PDF exports include the new fields and a per-year summary.
- New app layout with bottom navigation: Live, Gallery, Hunt (when the hunting assistant is on) and More. Back navigation and predictive back work through Navigation Compose instead of stacked full-screen dialogs.
- Live view redesign: full-screen video with a HUD (status, zoom steps, tool chips for palette, reticle, AI and NUC, large shutter and record buttons) that hides after a few seconds and returns on tap. Landscape layout with side rails; the navigation bar is hidden there.
- Image bleed on the live view: a blurred, dimmed copy of the stream (sampled at 32×24 about eight times per second) fills the letterbox areas and the video edges are feathered, so the 4:3 picture appears to cover the screen without being stretched or cropped. Tinted red and dimmer in red-light mode; can be turned off in the image sheet.
- Connection screen with steps (Wi-Fi, video stream), a specific error message per step and a retry button.
- Image sheet over the live view for palette, brightness, contrast, hotspot and image enhancement.
- "Today" card in the Hunt tab with sunrise, sunset and wind from the last weather lookup.
- Red-light mode (Settings → App features → Appearance): Off, On, or Automatic between sunset and sunrise at the location of the last weather lookup. Turns the whole UI deep red to protect night vision.
- Design system in `ui/theme` (color tokens for dark and red-light, type scale with Barlow Condensed and IBM Plex Mono, spacing, shapes) and reusable components in `ui/components/NoxComponents.kt` (HUD chip, shutter and record buttons, zoom rail, segmented control, settings row, status stepper, bottom sheet).
- Offline sunrise/sunset calculation (`SunCalculator`) with unit tests.
- `LiveViewModel` unit tests with a fake camera session (rotation keeps the stream, background stops and resumes it, recording toggle, IP validation, red-light setting).
- Accessibility checks: every tappable HUD control has a TalkBack label; screenshots at 200 % font size.
- GitHub Actions workflow running unit tests, lint and the R8 release build on pushes and pull requests to `main`.
- Robolectric screenshot tests that render the components in both palettes to `app/build/outputs/screenshots/`.

- "Support NoxVision" page under More: three optional one-time tips via Google Play. No features are locked; after 20 live sessions a single, dismissible hint appears on the connection screen.
- "What's new" dialog for 2.1.0, localised in all eight languages.

- Latency to the camera in the live status chip ("LIVE · TE211M · 38 ms"), measured every 5 s with a TCP handshake.
- "Not working? Connection help" link on the connection screen; FAQ section on connection problems.
- Settings rows show the current value (Wi-Fi and IP, emissivity and distance, red-light mode).
- Baseline profile and ProfileInstaller: start-up and live-view code is compiled ahead of time on install, including sideloaded APKs.

### Fixed
- Hunting stands looked smaller and smaller when zooming in on the map (fixed-size default pin); map labels and symbols were tiny on high-density screens.
- Hard-coded texts in the video preview and gallery (play, stop, loading, download messages) are translated into all eight languages.
- Black picture after rotating the phone during a stream: the old video surface was detached after the new one had been attached.
- "App gestartet" was logged again after every rotation.

### Removed
- Feature bounty system (credits, voting, Play Integrity check). It was hidden and never finished.

### Planned
- Improved AI model
- Temperature measurement display overlay
- Custom color palette support

### Changed
- Sliders, switches, choices and buttons across the app follow the live view's controls. Settings → Camera: brightness, contrast and reticle brightness are sliders instead of 1–5 boxes (sent when the slider is released), reticle type is a segmented control, crosshair style and reticle color are choice chips. Thermal settings use the same sliders; emissivity presets are chips.
- Preview release workflow uses `softprops/action-gh-release@v3` (Node 24).
- The bottom navigation is hidden on the Live tab while a stream is open; the HUD has buttons for gallery, settings and disconnect. Without a stream the bar stays.
- Recording uses the running live stream (LibVLC record) instead of a second RTSP session, so the camera serves only one client. If that is not possible, the old method is used as a fallback.
- Map tiles that are not cached load over mobile data while the camera is connected, like the weather.
- Wind force names (Beaufort scale) in the weather screen are translated into all eight languages.
- Settings are stored in Jetpack DataStore. Existing settings are migrated automatically; reads stay in memory, writes go to disk in the background, and a damaged file no longer crashes the app.
- Weather and hourly wind now come from MET Norway (Locationforecast 2.0, CC BY 4.0) instead of Open-Meteo, whose free tier is non-commercial only. No API key; sunrise and sunset are calculated offline.
- Closer to the design mockups: true black background with graphite surfaces instead of blue-black; brightness and contrast as thin sliders in the image sheet; AI detections with a filled label ("Reh · 87 % · 64 m"); gallery button shows the latest photo; settings and disconnect as icons at the top right of the live view.
- Version 2.1.0 (`versionCode` 7). README rewritten with current features, screenshots, install channels and build instructions.
- Preview builds: `./gradlew assembleRelease -PpreviewBuild` produces an installable R8 build (`com.noxvision.app.preview`, "NoxVision Preview", debug-signed) that installs next to the Play version. Pushing a `v*-preview*` tag publishes it as a GitHub pre-release.
- Weather now comes from Open-Meteo (public API, no key; data CC BY 4.0, attributed in the app). The OpenWeather API key and its build setting were removed. Coordinates are rounded to about 1 km before the request. Weather descriptions are shown in the app language.
- Database schema v2 with a tested migration from v1 (existing kill records and stands are kept).
- Release builds are shrunk with R8 (code 60 MB → 6 MB dex); unused BouncyCastle post-quantum tables are excluded. Keep rules cover LibVLC, LiteRT and PDFBox.
- APK signing uses scheme v2 only (v1 is not needed for minSdk 24).
- Credit balances are trusted only with a valid Keystore HMAC; the old salted SHA-256 checksum and the "trust first use" path were removed.
- Remaining hard-coded UI texts (log dialog, gallery, preview, toasts) use string resources; device-reticle texts are translated into all eight languages.
- Tappable HUD chips and zoom steps have 48 dp touch targets.
- New accent color: amber replaces green. All screens take their colors from the theme tokens.
- Edge-to-edge layout: content stays clear of the status bar, navigation bar and display cutouts via window insets instead of a fixed top padding.
- Camera connection, stream, recording and camera controls moved out of the stream screen into `CameraSession` and `LiveViewModel`. Rotating the device, switching dark mode or changing the window size no longer stops the stream or a running recording.
- The camera REST client uses one shared OkHttp client (connection reuse, transparent gzip) instead of `HttpURLConnection`.
- The object-detection model is loaded on first use in the background instead of at app start; inference uses up to four threads depending on the CPU.
- The camera Wi-Fi password is stored encrypted with an Android Keystore key. Existing plain-text passwords are migrated on first read.
- Room exports its schema to `app/schemas/`; the destructive migration fallback was removed so a missing migration can no longer wipe the shot log.
- Palette, hotspot, brightness, contrast, zoom, audio, and image enhancement now go through `CameraApiClient`. Saved image controls are applied once after the camera is identified.
- Documentation updated for Google Play rollout and closed-alpha testing links.
- Contribution guide updated to Play-first release/testing workflow.

### Fixed
- Weather while connected to the camera: requests now go through mobile data instead of the camera Wi-Fi (which has no internet), with a clear message when no other network is available. Failed requests are no longer retried several times per second.
- NUC on cameras without the shutter endpoint (HTTP 501): the app says the camera does not support it and hides the NUC control; "not supported" answers are logged as info instead of errors.
- Automatic red-light mode works from the first start: choosing "Automatic" (in the setup or in settings) asks once for approximate location and stores a rounded position (~1 km) for the sunset calculation, instead of depending on an earlier weather lookup.
- First-run setup replaced: a full-screen, four-step setup (welcome, camera Wi-Fi name, password and IP, features, done) instead of a stretched dialog; it can connect right away.
- The system log can be copied and shared (with app version, device and Android version) and its text selected; it now keeps 500 entries.
- Editing a kill record no longer resets its date to the time of editing or recomputes the moon phase for today.
- Object detection treats `person` and `Person` as the same class, so distance estimation works with the lowercase label map.
- Detection results are logged only when the set of detected classes changes.
- Wi-Fi auto-connect releases the previous network request before a new attempt, stops waiting as soon as Android reports the network unavailable, handles a lost connection, and accepts open hotspots without a password.
- The in-app log is thread-safe; entries written from background threads can no longer crash the log dialog.
- A custom camera IP now works for camera controls: cleartext HTTP is allowed for the camera, and the IP field only accepts private (local) addresses.
- Recordings are copied to the gallery only after the player reports that the file is finished, instead of after a fixed delay, and the temporary copy in app storage is deleted afterwards.
- Billing reconciles open purchases on every connection, so purchases finished outside the app or paid later are consumed and credited instead of being refunded by Play.

### Removed
- Microphone permission (it was requested but never used) and the location request at app start. Location is requested only when a hunting screen needs it. Android 9 and older now get the storage permission needed to save photos and videos.

## [1.3.0] - 2026-02-20

### Added
- 🧭 Hunting Assistant hub with:
  - Abschuss-Dokumentation (Einträge, CSV/PDF Export)
  - Wetteransicht mit Cache
  - Jagdzeiten-Kalender
  - Offline-Karten und Wegpunkte
  - Nachsuche-Ansicht mit Kompassunterstützung
- 👋 Onboarding/Welcome-Dialog for first app start
- 📊 System Log Viewer with color-coded entries

### Changed
- 🏷️ App version bumped to `1.3.0` (`versionCode 4`)
- 📦 Play-Store release workflow improved with optional upload-key signing via `local.properties`/env vars
- 📚 README and build/release docs updated to match the current project layout

### Fixed
- ✅ 16 KB page-size compatibility for arm64 native libraries (Android 15+/Play requirement)
- 🖼️ Launcher mipmap resources corrected to valid PNG format for release builds
- 🌤️ Weather API error handling now reports missing/invalid API key and HTTP errors in app logs

## [1.2.0] - 2026-01-25

### Added
- 🌡️ **Thermal Measurement Settings Dialog**
  - Emissivity control (0.01-1.0) with material presets (Skin/Fabric, Painted, Metal)
  - Distance compensation slider (0-100m)
  - Humidity settings (0-100%)
  - Reflected temperature adjustment (-40°C to 100°C)
- 🔄 **Shutter/NUC Calibration Button** - Manual sensor calibration
- 📱 **Automatic Camera Detection** - Identifies connected camera model
- 🔌 **REST API Client** (`CameraApiClient.kt`) - Full integration with Guide camera API
- 📊 **Device Info Display** - Shows camera model, resolution, and available features
- 💾 **Settings Persistence** - Thermal settings are saved locally

### Changed
- Extended camera support from TE-Series only to full Guide Sensmart lineup
- Updated Settings dialog with new "Thermische Einstellungen" button
- Improved project structure with separate files for API client and device info

### Supported Camera Models (NEW)
- **C-Series**: C640, C400, C800 (Focus, GPS, Radiometry, Audio)
- **D-Series**: D400, D384, D192, D160 (Focus, Radiometry)
- **B-Series**: B320, B256, B160 (Radiometry)
- **TE-Series**: TE211M, TE-Mini (Radiometry)
- **PS-Series**: PS600, PS400 (Radiometry)

### Technical
- New files: `CameraApiClient.kt`, `DeviceInfo.kt`
- Extended `CameraSettings.kt` with thermal measurement persistence
- REST API endpoints: `/api/v1/measure/*`

## [1.1.0] - 2026-01-24

### Added
- Settings screen with configurable camera IP address
- System log viewer for debugging
- About dialog with app information

### Changed
- Improved connection stability
- Better error handling for WiFi connection

## [1.0.0] - 2026-01-24

### Added
- Live thermal video stream via RTSP (LibVLC)
- YOLO object detection with TensorFlow Lite
- Multiple thermal palettes (Whitehot, Blackhot, Bluehot, Greenhot, Ironred, etc.)
- Screenshot function with gallery storage
- Video recording function
- Integrated media gallery
- Auto-WiFi connect to Guide TE-Series camera
- Real-time detection overlay with bounding boxes
- Dark theme for night use

### Supported Hardware
- Guide TE211M (primarily tested)
- Other Guide TE-Series cameras (compatible)

### Technical Details
- Android 7.0+ (API 24)
- arm64-v8a architecture
- Jetpack Compose UI
- TensorFlow Lite for AI inference
