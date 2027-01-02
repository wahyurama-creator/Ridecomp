<p align="center">
  <img src="docs/brand/RideComp-banner.webp" alt="RideComp: your Android phone is now a bike computer. A rider on a road bike in front of the speed in big numbers." width="100%">
</p>

<h1 align="center">RideComp</h1>

<p align="center">
  <b>Turns an affordable Android phone into a bike computer, like a Garmin.</b><br>
  Records rides with GPS, reads Bluetooth sensors, guides you along routes you draw or import, and makes FIT files ready for Strava.<br>
  Built for phones with 2–3 GB RAM. Saves battery and works without internet.
</p>

<p align="center">
  <a href="../../releases"><img src="https://img.shields.io/github/v/release/wahyurama-creator/Ridecomp?include_prereleases&filter=v*&label=release" alt="Latest release"></a>
  <a href="../../releases"><img src="https://img.shields.io/badge/APK_downloads-2.9k%2B-FC6A1E" alt="More than 2,900 APK downloads"></a>
  <a href="LICENSE"><img src="https://img.shields.io/github/license/wahyurama-creator/Ridecomp" alt="License"></a>
  <a href="#installation-apk"><img src="https://img.shields.io/badge/platform-Android%208.0%2B-3DDC84?logo=android&logoColor=white" alt="Platform"></a>
  <a href="../../stargazers"><img src="https://img.shields.io/github/stars/wahyurama-creator/Ridecomp?style=social" alt="Stars"></a>
</p>

<p align="center">
  <a href="../../releases"><b>⬇️ Download APK</b></a> ·
  <a href="https://ridecomp.ai.id"><b>Website</b></a> ·
  <a href="#screenshots">Screenshots</a> ·
  <a href="#features">Features</a> ·
  <a href="#using-ridecomp">How to use</a> ·
  <a href="https://ridecomp.ai.id/#roadmap">Roadmap</a> ·
  <a href="#building-from-source">Build</a> ·
  <a href="#panduan-singkat-id">🇮🇩 Panduan Indonesia</a>
</p>

<!-- Counted by hand per release: .apk files only. The automatic GitHub total also counts map files. -->
<p align="center"><b>Downloaded more than 2,900 times</b> since the first beta (APK files, all versions, 2 January 2027).</p>

> [!NOTE]
> RideComp is in beta and is distributed as an APK on [GitHub Releases](../../releases), not on the Play Store yet. The app is available in Indonesian and English.

## Screenshots

<table>
  <tr>
    <td align="center" width="33%"><img src="docs/brand/screens/ride-data.webp" alt="Ride screen with speed, distance, time and estimated power" width="240"><br><b>Ride</b><br>Big numbers, with the fields you choose</td>
    <td align="center" width="33%"><img src="docs/brand/screens/ride-map.webp" alt="Map page with the route and the ghost of an earlier ride" width="240"><br><b>Navigate</b><br>Follow a route and race an earlier ride</td>
    <td align="center" width="33%"><img src="docs/brand/screens/create-route.webp" alt="Two ways to the same place on the map, with a climb chart coloured by grade" width="240"><br><b>Draw a route</b><br>Pick a way and see the climbs before you go</td>
  </tr>
  <tr>
    <td align="center"><img src="docs/brand/screens/badges.webp" alt="Badges page: 60 badges, a weekly streak and a passport map of Indonesia" width="240"><br><b>Badges</b><br>Collect them from your rides and keep your streak</td>
    <td align="center"><img src="docs/brand/screens/ride-detail.webp" alt="Ride detail with map, distance, time and best efforts" width="240"><br><b>Analyse</b><br>Speed, climbing, heart rate and laps</td>
    <td align="center"><img src="docs/brand/screens/year-in-ride.webp" alt="Year in Ride with distance per month" width="240"><br><b>Year in Ride</b><br>Your whole year on one screen</td>
  </tr>
</table>

<sub>Screens show sample data.</sub>

## Features

| | |
|---|---|
| 🔴 **Ride recording** | GPS keeps recording with the screen off. Auto-pause, laps, and recovery after the phone kills the app. **Lock the screen** against rain and pockets. Finished too soon? **Resume the ride** up to 12 hours later. |
| 📡 **Bluetooth sensors** | Heart rate, speed/cadence, power meter with zero offset, and **smart trainer (FTMS, ERG mode)**. See the live value before you pair. |
| 📊 **Data pages** | Customisable data fields, activity profiles, **saved bikes** with component wear reminders. |
| 🧭 **Navigation** | **Draw your own route** on the map and pick from up to three ways to get there, or import a GPX file. Save any route as GPX. Turn and climb guidance, a way back when you leave the route, and **back to start**. |
| 🗺️ **Maps** | Online map (OpenFreeMap), **offline maps and climb data for all 38 Indonesian provinces**, names of streets and places such as bike shops and tyre repair, and a map of every ride you made. |
| 🎯 **Training** | A daily target from your goal and form, **training plans**, **interval workouts** with live guidance, records, segments and training load. |
| 🏅 **Badges** | Badges from your rides, a **weekly streak** with an optional reminder, missions, city badges for well-known climbs (Semarang first), and seasonal events such as Ramadan. |
| 👻 **Compare** | Ride against an earlier ride on the same route, or put two rides side by side. |
| 🛟 **Safety** | **Voice announcements**, drink/eat and light reminders, optional rain warnings, crash detection with an optional emergency SMS. |
| 📤 **Sharing** | FIT/GPX export, **share cards** you can restyle with your own photo and colours, and optional **Strava upload**. |
| ☁️ **Backup** | Optional **automatic backup to your own Google Drive**, locked with your password, or a backup file you keep yourself. |
| 📱 **Other** | Indonesian and English, light and dark theme, a **home screen widget** and a Quick Settings tile. |

## Installation (APK)

Requirements: **Android 8.0 or newer**. GPS is required; Bluetooth sensors are optional.

1. Open the [latest release](../../releases) on your phone and download **`RideComp-<version>.apk`**. It fits every phone.

   Want a smaller download? `RideComp-<version>-arm64-v8a.apk` fits almost every phone made since about 2017,
   `RideComp-<version>-armeabi-v7a.apk` older 32-bit phones. The wrong one of these two only says *"App not installed"*.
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
3. **Pair sensors (optional).** Go to **Sensors → Scan** and tap **Check** next to your heart rate strap, speed/cadence sensor, power meter or smart trainer. Move or turn the pedals to see that the value is yours, then tap **Save**.
4. **Ride.** Tap **Start ride** on the **Ride** tab, then **Start**. Swipe between data pages, map and route. Recording keeps going with the screen off. **Pause** and **Lap** are always on screen. Tap **Finish** to save.
5. **Afterwards.** Open **History** for the activity, map, charts and records. Tap the pencil to change the title or bike, or to write a note. Export a **FIT** or **GPX** file or upload to **Strava** (connect it in Settings).
6. **Routes.** Under **Routes**, tap **Create route** and tap the map to draw one, or import a GPX file. Open the route and tap **Ride this route** to get turn guidance. Lines follow roads once the map of the province is downloaded. If there are other good ways, you can choose: balanced, shortest, flatter, main roads or small roads.
7. **Training.** Set a goal in the **Training** tab to get a target for every day, or pick a training plan there. Today's session sets the target zone during the ride, and with a smart trainer it can also set ERG power.
8. **Widget.** Long-press the home screen, choose **Widgets → RideComp** to see today's session or the ride being recorded, with a quick Start button. Resize it from 2×2 to the full width.

> [!TIP]
> Some phones (Xiaomi, Oppo, Vivo, Samsung) stop apps in the background. If recording stops, set RideComp's battery mode to **"No restrictions"**. The app shows a reminder for this.

## Privacy

Your data stays on your phone unless you use one of the features below. There is no RideComp account, no analytics and no ads. The app goes online only for map tiles (when the online map is on), when you download a province map or climb data, when you upload to Strava, when you connect Google Drive for backups (locked on the phone before they are sent), for the weather forecast (off by default, sends your location rounded to ±1 km to Open-Meteo), and for two once-a-day checks that can be turned off: new versions on GitHub and seasonal events on ridecomp.ai.id. See [docs/releases/PRIVACY.md](docs/releases/PRIVACY.md).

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

## Roadmap

The [roadmap on the website](https://ridecomp.ai.id/#roadmap) shows every finished phase, the releases in between, what is being worked on now and what comes next. Missing something? [Open an issue](../../issues).

## Contributing

Issues and pull requests are welcome. Please:
- create one branch per change (`feature/<id>-<slug>` or `fix/<id>-<slug>`) and use [Conventional Commits](https://www.conventionalcommits.org/);
- make sure `./gradlew ktlintCheck detekt lint test koverVerify` passes;
- don't add a dependency without discussing it first, and never commit keys, tokens or ride data.

## Panduan singkat (ID)

**Instal:**
1. Buka [rilis terbaru](../../releases) di HP dan unduh **`RideComp-<versi>.apk`**. File ini cocok untuk semua HP.
2. Buka file APK, izinkan "Instal app tidak dikenal", lalu ketuk **Instal**. Pembaruan dipasang di atasnya dan data tetap aman.

**Pakai:**
1. Setelah tur singkat, ketuk **Izinkan semua & lanjut**.
2. Isi berat badan, sepeda, dan tujuan latihan.
3. Pasangkan sensor di menu **Sensor** (opsional).
4. Ketuk **Mulai** untuk merekam. Ketuk **Selesai** untuk menyimpan.
5. Lihat hasilnya di **Riwayat**. Ketuk pensil untuk mengubah judul, sepeda, atau catatan. Dari sana Anda bisa export FIT/GPX atau upload ke Strava.
6. Aktifkan backup otomatis di **Setelan → Backup & export data** (opsional), lalu catat kata sandinya. Di HP baru, ketuk **Sudah punya backup?** di layar pertama.
7. Buat rute sendiri di menu **Rute** dengan mengetuk peta, atau import file GPX. Unduh peta provinsi di **Setelan** supaya peta dan garis rute tetap mengikuti jalan tanpa internet. Kalau ada jalan lain yang cukup beda, pilih di **Pilih rute**: Seimbang, Terpendek, Landai, Jalan besar, atau Jalan kecil. Rute yang sudah disimpan bisa diambil sebagai file dengan **Simpan file GPX**.

Bila rekaman berhenti sendiri, ubah mode baterai RideComp menjadi **"Tanpa batasan"**.

## License

RideComp is licensed under the [Apache License 2.0](LICENSE), © 2026 Wahyu Rama.

It is built with open source libraries (Apache 2.0 and BSD) and open data. The full notices are in the app under **Settings → Open source licenses**.

| Data | Source | License |
|---|---|---|
| Maps | © [OpenStreetMap](https://www.openstreetmap.org/copyright) contributors, via [OpenFreeMap](https://openfreemap.org), [OpenMapTiles](https://openmaptiles.org) and [Protomaps](https://protomaps.com) | ODbL 1.0 |
| Climb data | [Copernicus WorldDEM-30](feature-settings/src/main/res/raw/license_copernicus_dem.txt) © DLR e.V. 2010-2014 and © Airbus Defence and Space GmbH 2014-2018, provided under COPERNICUS by the European Union and ESA; all rights reserved | Copernicus |
| Weather | [Weather data by Open-Meteo.com](https://open-meteo.com/) | [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) |
