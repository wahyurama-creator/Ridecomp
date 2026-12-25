# RideComp

<img src="docs/brand/RideComp-icon-1024.png" alt="RideComp" width="96" align="right">

**RideComp turns an affordable Android phone into a bike computer, like a Garmin.** It records rides with GPS, reads Bluetooth sensors, guides you along routes you draw or import and makes FIT files ready for Strava. It is built for low-end phones (2–3 GB RAM), saves battery and works without internet.

> 🇮🇩 **Bahasa Indonesia** — RideComp mengubah HP Android murah menjadi *cycling computer*. Aplikasi tersedia dalam Bahasa Indonesia dan English. Panduan singkat berbahasa Indonesia ada di bagian [Panduan singkat (ID)](#panduan-singkat-id).

Distributed as an APK on [GitHub Releases](../../releases) (not on the Play Store yet).

[![Latest release](https://img.shields.io/github/v/release/wahyurama-creator/Ridecomp?include_prereleases&label=release)](../../releases)
[![Downloads](https://img.shields.io/github/downloads/wahyurama-creator/Ridecomp/total.svg?label=downloads)](../../releases)
[![License](https://img.shields.io/github/license/wahyurama-creator/Ridecomp)](LICENSE)
[![Platform](https://img.shields.io/badge/platform-Android%208.0%2B-3DDC84?logo=android&logoColor=white)](#installation-apk)
[![Stars](https://img.shields.io/github/stars/wahyurama-creator/Ridecomp?style=social)](../../stargazers)

<p align="center">
  <img src="docs/brand/RideComp-poster.png" alt="RideComp poster: the ride screen with speed, distance, time, heart rate and power, and six feature cards" width="540">
</p>

## Features

| | |
|---|---|
| **Ride recording** | GPS keeps recording with the screen off. Auto-pause, laps, and recovery after the phone kills the app. |
| **Bluetooth sensors** | Heart rate, speed/cadence, power meter and **smart trainer (FTMS, ERG mode)**. |
| **Data pages** | Customisable data fields, activity profiles, **saved bikes** with component wear reminders. |
| **Navigation** | **Draw your own route** on the map or import a GPX file. Turn and climb guidance, a way back when you leave the route, and **back to start**. |
| **Maps** | Online map (OpenFreeMap), **offline maps and climb data for all 38 Indonesian provinces**, and a map of every ride you made. |
| **Training** | A daily target from your goal and form, **training plans**, **interval workouts** with live guidance, records, segments and training load. |
| **Compare** | Ride against an earlier ride on the same route, or put two rides side by side. |
| **Safety** | **Voice announcements**, drink/eat and light reminders, optional rain warnings, crash detection with an optional emergency SMS. |
| **Sharing** | FIT/GPX export, a share card, optional **Strava upload** and encrypted backups. |
| **Other** | Indonesian and English, light and dark theme, a **home screen widget** and a Quick Settings tile. |

## Installation (APK)

Requirements: **Android 8.0 or newer**. GPS is required; Bluetooth sensors are optional.

1. Open the [latest release](../../releases) on your phone and download one APK:
   - `RideComp-<version>-arm64-v8a.apk` fits almost every phone made since about 2017.
   - `RideComp-<version>-armeabi-v7a.apk` is for older 32-bit phones.

   Not sure which one? Pick **arm64-v8a**. If Android says *"App not compatible"*, use armeabi-v7a.
2. Open the downloaded file. If Android asks, allow **"Install unknown apps"** for your browser or file manager.
3. Tap **Install**. Later versions install over the old one and keep your data.

**Verify the download (optional):** compare the file against `SHA256SUMS.txt` from the same release:

```bash
sha256sum -c SHA256SUMS.txt --ignore-missing      # Linux
shasum -a 256 RideComp-*.apk                      # macOS
```

The release signing certificate fingerprint (SHA-256) is
`F4:E9:68:90:CE:4D:2A:BD:48:D5:4D:38:AB:33:85:0D:1F:AE:C4:3F:50:D9:AA:CE:C1:45:43:89:CB:FA:09:41`.
An APK signed with a different key is not an official build.

## Using RideComp

1. **First launch.** After a short tour, tap **"Allow all & continue"** for the permissions. Location is required. Notifications and Bluetooth are optional. Then fill in your weight, your bike and your training goal.
2. **Your bikes.** Add more bikes under **My bikes**, then pick one before each ride.
3. **Pair sensors (optional).** Go to **Sensors → Scan** and tap **Pair** next to your heart rate strap, speed/cadence sensor, power meter or smart trainer.
4. **Ride.** Tap **Start ride** on the **Ride** tab, then **Start**. Swipe between data pages, map and route. Recording keeps going with the screen off. **Pause** and **Lap** are always on screen. Tap **Finish** to save.
5. **Afterwards.** Open **History** for the activity, map, charts and records. Export a **FIT** or **GPX** file or upload to **Strava** (connect it in Settings).
6. **Routes.** Under **Routes**, tap **Create route** and tap the map to draw one, or import a GPX file. Open the route and tap **Ride this route** to get turn guidance. Lines follow roads once the map of the province is downloaded.
7. **Training.** Set a goal in the **Training** tab to get a target for every day, or pick a training plan there. Today's session sets the target zone during the ride, and with a smart trainer it can also set ERG power.
8. **Widget.** Long-press the home screen, choose **Widgets → RideComp** to see today's session, your weekly total and a quick Start button.

Tip: some phones (Xiaomi, Oppo, Vivo, Samsung) stop apps in the background. If recording stops, set RideComp's battery mode to **"No restrictions"**. The app shows a reminder for this.

## Privacy

All data stays on your phone. There is no account, no analytics and no ads. The app goes online only for map tiles (when the online map is on), when you download a province map or climb data, when you upload to Strava, for the weather forecast (off by default, sends your location rounded to ±1 km to Open-Meteo), and for a once-a-day update check on GitHub (can be turned off). See [docs/releases/PRIVACY.md](docs/releases/PRIVACY.md).

## Building from source

Requirements: **JDK 21**, Android SDK (API 37), and Android Studio or the command line.

```bash
git clone https://github.com/wahyurama-creator/Ridecomp.git
cd Ridecomp
./gradlew assembleDebug                       # app/build/outputs/apk/debug/
./gradlew ktlintCheck detekt lint test koverVerify   # the checks every change must pass
```

- **Release signing (optional).** A release build is signed only when a `keystore.properties` file exists in the project root. That file is git-ignored; never commit it or the keystore:
  ```properties
  storeFile=/absolute/path/to/your-release.jks
  storePassword=...
  keyAlias=...
  keyPassword=...
  ```
  Then run `./gradlew assembleRelease`. One APK is produced per ABI.
- **Strava (optional).** `gradle.properties` holds the public Client ID of the official app and the address of its token server. Neither is secret: the Client Secret lives only on the server ([server/strava-token-server](server/strava-token-server)). **If you publish your own fork**, create your own Strava API app and token server, then set `ridecomp.strava.clientId` and `ridecomp.strava.tokenServerUrl` to your values. Leave both empty to hide Strava.
- **Secret scan.** Run `git config core.hooksPath scripts/git-hooks` so every commit is checked for keys and passwords.

### Project layout

Clean Architecture with Kotlin and Jetpack Compose:

```
core/            domain: models, use cases, calculations (pure Kotlin)
data/            Room database, repositories, FIT/GPX
platform/        Android: GPS, BLE, foreground service, TTS, Keystore
ui-common/       design system and shared components
feature-*/       screens: ride, history, routes, sensors, training, settings
app/             wiring (Koin), navigation, widget
server/          Strava token server (Cloudflare Worker)
docs/            specs, rules, decisions, feature reports
```

The specifications and working rules live in [`docs/`](docs), grouped by `core/` (cross-phase specs and rules) and one folder per phase: see the map in [docs/INDEX.md](docs/INDEX.md). **New contributors start with [docs/MEMORY.md](docs/MEMORY.md)**: current status, the next task and setup. Agent rules: [CLAUDE.md](CLAUDE.md).

## Contributing

Issues and pull requests are welcome. Please:
- create one branch per change (`feature/<id>-<slug>` or `fix/<id>-<slug>`) and use [Conventional Commits](https://www.conventionalcommits.org/);
- make sure `./gradlew ktlintCheck detekt lint test koverVerify` passes;
- don't add a dependency without discussing it first, and never commit keys, tokens or ride data.

## Panduan singkat (ID)

**Instal:**
1. Buka [rilis terbaru](../../releases) di HP dan unduh **arm64-v8a** (untuk HP lama 32-bit, pilih **armeabi-v7a**).
2. Buka file APK, izinkan "Instal app tidak dikenal", lalu ketuk **Instal**. Pembaruan dipasang di atasnya dan data tetap aman.

**Pakai:**
1. Setelah tur singkat, ketuk **Izinkan semua & lanjut**.
2. Isi berat badan, sepeda, dan tujuan latihan.
3. Pasangkan sensor di menu **Sensor** (opsional).
4. Ketuk **Mulai** untuk merekam. Ketuk **Selesai** untuk menyimpan.
5. Lihat hasilnya di **Riwayat**. Dari sana Anda bisa export FIT/GPX atau upload ke Strava.
6. Buat rute sendiri di menu **Rute** dengan mengetuk peta, atau import file GPX. Unduh peta provinsi di **Setelan** supaya peta dan garis rute tetap mengikuti jalan tanpa internet.

Bila rekaman berhenti sendiri, ubah mode baterai RideComp menjadi **"Tanpa batasan"**.

## License

[Apache License 2.0](LICENSE) © 2026 Wahyu Rama. Map data © OpenStreetMap contributors, tiles by OpenFreeMap.
