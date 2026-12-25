# MEMORY — status proyek (mulai di sini)

**Diperbarui:** 2026-12-24 · Perbarui file ini setiap task selesai ([core/10-FEATURE-CHECKLIST.md](core/10-FEATURE-CHECKLIST.md)).

## Lanjut dari sini
- **Branch kerja:** `development` (`main` khusus rilis, berhenti di T21.2). T21.3, T21.4, Fase 22, 23, 26–29 baru ada di `development`; rilis terakhir 0.11.0. Catatan lama di bawah yang menyebut T21.3–Fase 22 "di `main`" ditulis sebelum strategi branch D-200.
- **Sedang dikerjakan:** T27.3 koreksi tanjakan (D-252, dibagi a/b/c). T27.3a (paket `.rcel` dan mesin hitung di `:core`) selesai ([Report](phase/phase27-advanced-maps/T27.3-koreksi-tanjakan/REPORT-T27.3a.md)). T27.3b diterima pemilik dan di-merge: 38 provinsi dengan pencarian provinsi/kota ([mockup](https://claude.ai/artifact/E7zLd7yEQnLEyyHL812Wvg)); paket sudah diunggah (`elevation-2026-12`) ([Report](phase/phase27-advanced-maps/T27.3-koreksi-tanjakan/REPORT-T27.3b.md)). T27.3c (hitung ulang, Room v17) diterima pemilik dan di-merge ([Report](phase/phase27-advanced-maps/T27.3-koreksi-tanjakan/REPORT-T27.3c.md)). T27.5 redesain halaman detail ride (D-256, [mockup](https://claude.ai/artifact/45sP929AqKYUhFE6XeznaN) diterima pemilik dan di-merge: [Report](phase/phase27-advanced-maps/T27.5-redesain-detail-ride/REPORT.md)). T27.4 peta offline 38 provinsi (D-258, D-260; paket di rilis `maps-2026-12`) diterima pemilik ([Report](phase/phase27-advanced-maps/T27.4-peta-38-provinsi/REPORT.md)). T27.6 peta lebih jelas (D-259) diterima pemilik ([Report](phase/phase27-advanced-maps/T27.6-peta-lebih-jelas/REPORT.md)).
- **Task terakhir:** T26.3 saran hujan di Latihan, diterima pemilik 2026-12-24, di `development` ([Report](phase/phase26-weather/T26.3-saran-cuaca-latihan/REPORT.md)).
- **Perlu HP fisik:** T28.2 uji baterai ride panjang, termasuk panas dan baterai pembaruan ramalan (T26.2).
- **Wajib sebelum rilis:** satu Phase Gate gabungan untuk semua yang belum dirilis, termasuk Fase 26 (lokasi ±1 km ke Open-Meteo) dan 27: CVE, lisensi, update tooling, MobSF, threat model, uji HP fisik.
- **Belum dicek pemilik:** T26.1, T26.2, T27.1, T28.0, T28.1, T29.3 (di-merge atas delegasi).
- **Kesepakatan kerja:** review agent wajib sebelum setiap merge ke `development`; uji di emulator; keputusan praktis didelegasikan ke agent dan dicatat di
  [DECISIONS](reports/DECISIONS.md); push, akun baru, layanan berbayar, dependency baru, dan unggah paket data ke GitHub harus ditanyakan dulu.

## Cara baca docs ini
1. Baca file ini dulu.
2. Cek **fase aktif** (di bawah).
3. Buka HANYA [`core/`](core) (aturan wajib dan spesifikasi lintas fase) + folder `docs/phase/phaseXX-aktif/` (fase yang sedang berjalan: `PHASE-PLAN.md`, `STATUS.md`, folder task).
4. JANGAN buka folder fase lain kecuali ada link eksplisit dari dalam fase aktif atau dari file ini (misal `Depends on` ke task fase sebelumnya).
Peta lengkap: [INDEX.md](INDEX.md).

## Posisi saat ini
- **Strategi branch (D-200, 2026-12-22):** kerja harian di **`development`**; `main` khusus rilis stabil, diperbarui dari `development` hanya saat merilis. Task baru dicabang dari `development`, MR/PR ke `development`. Detail: `CLAUDE.md` §"Strategi branch".
- **Rilis terakhir:** **0.11.0** (beta), 2026-12-11 · [GitHub Releases](https://github.com/wahyurama-creator/Ridecomp/releases) · [Release notes](releases/RELEASE-NOTES-0.11.0.md). Skema DB rilis **v11**; `development` sekarang **v16** (T29.1a, belum dirilis ke `main`).
- **Fase selesai:** 0–5, 7, 9, 10 (rilis beta & masukan pengguna, termasuk Fase 8), 11, 12 (5/7, sisanya ditunda), 13, 14 (device verification dilewati, D-153), 15, **16** (coach latihan — ditutup tanpa screenshot layar baru, D-171), **17** (Live Update Notification, 3/4, T17.3 di-skip total D-176), **18** (redesign UI, 4/4 + revisi lanjutan, lihat di bawah), **19** (peta detail interaktif), **20** (redesign layar ride), **21** (bantuan saat ride), **22** (setelah ride — ride jadi rute, garasi sepeda, rekap tahunan, tantangan & badge), **23** (workout terstruktur), dan **29** (ghost, bandingkan ride, laju segmen). Ringkasan: [core/06-ROADMAP.md](core/06-ROADMAP.md).
- **Fase 18 — Redesign UI (Riwayat, Latihan, Rute, Setelan) SELESAI TOTAL, di-merge ke `main` 2026-12-11.** Dikerjakan 2026-12-10—11 mendahului Fase 17 atas permintaan pemilik. Palet warna tidak berubah
  (`RideCompColors` tetap), murni restyle komponen & layout. Komponen baru reusable: `Badge`,
  `RideCompDialog`/`RideCompBottomSheet` (ui-common). Ringkasan tiap task:
  - T18.1 Riwayat: kartu ride + track-sketch/peta tile asli + Badge status ekspor; Lap jadi kartu per-lap; kartu "Ringkasan bulan ini" pakai `StatGrid`.
  - T18.2 Latihan: Badge pada PR/segmen, section header analisis, bar zona pill; kartu "Hari ini" netral; `PlansUi.kt` jadi timeline per-hari; semua dialog/sheet bawaan di app (termasuk editor halaman data `:feature-ride`, share card, date picker event) diganti komponen reusable; bottom sheet "Ganti tujuan" diperbaiki isinya.
  - T18.3 Rute: list `ListRow` polos → kartu dengan peta tile asli (bukan placeholder) + Badge jarak/elevasi.
  - T18.4 Setelan: 6 iterasi berdasar feedback langsung pemilik (label grup → icon rainbow "norak" →
    grup fungsional + hero → hero "kurang eye-catch" → hero solid-accent "masih slop" → **hero &
    warning card dihapus total**, semua jadi `ListCardRow` konsisten dalam 5 grup fungsional).
  - **D-175** (RULE-EXCEPTION): kartu Rute & Riwayat pakai `rememberRouteSnapshot` (bitmap statis
    off-screen `MapSnapshotter`, bukan `MapView` live) + garis rute, fallback `TrackSketch` kalau
    offline tanpa tile, fallback placeholder netral kalau titik < 2. Risiko performa (satu snapshot
    render per kartu di list) sudah diberi tahu, pemilik tetap pilih ini.
  - Detail lengkap tiap putaran revisi: [REPORT T18.2 §11–17](phase/phase18-ui-redesign/T18.2-redesign-latihan/REPORT.md).
  - Semua `ktlintCheck detekt lint test koverVerify assembleDebug` ✅, diuji berkali-kali di HP
    fisik (realme RMX3830) via adb, tanpa crash di logcat sepanjang sesi.
  - **Belum dicek (gap diketahui):** light theme untuk perubahan §13–15, layar 320 dp, kondisi
    training load terisi, ride indoor/tanpa GPS (fallback track-sketch), unit test untuk
    `ActivityRoutePreviewRepositoryImpl` (gap, lihat REPORT §15.3), performa dengan riwayat ride
    yang jauh lebih panjang/banyak.
  - [PHASE-PLAN](phase/phase18-ui-redesign/PHASE-PLAN.md) · [STATUS](phase/phase18-ui-redesign/STATUS.md)
    · Mockup acuan: `docs/design/RideComp.figcraft` (halaman "Redesign Mockups — Fase 18").
- **Fase 17 — Live Update Notification (rekaman ride) DITUTUP (3/4; T17.3 di-skip total, D-176),
  2026-12-11.** T17.1 & T17.2 di-merge ke `main`. `build()` memakai `NotificationCompat.ProgressStyle`
  (1 `Segment` berwarna oranye brand, ikon sepeda yang mengikuti posisi progress, ikon awal/akhir
  segmen; progress generik wrap tiap 1 jam waktu bergerak via `NotificationProgress.segmentProgress`
  baru di `:core`/`NotificationProgressConfig`), plus `setRequestPromotedOngoing(true)` untuk
  promosi Android 16+. Semua fungsi lama (judul per status, data, Pause/Resume, incident, channel)
  **tidak berubah**. **D-173:** warna & ikon dikonfirmasi *tidak terlihat* di Android 15 (realme
  RMX3830) **maupun** Android 11 (vivo 1904, Funtouch OS) — rendering kaya `ProgressStyle` baru
  didukung System UI Android 16+; bukan bug, dikonfirmasi di 2 versi/OEM berbeda. Pemilik pilih
  tetap simpan kode ini (tanpa biaya, otomatis aktif di Android 16+). **D-174 (lihat `BUGS.md`):**
  mode layar mati tidak tampil di lock screen kalau setting sistem "Hide silent notifications on
  lock screen" aktif — akar masalah setting privasi device-wide, tidak diperbaiki karena
  satu-satunya fix melanggar BAT-06. **D-176:** T17.3 (verifikasi & uji perangkat) **di-skip total**
  atas keputusan pemilik — butuh emulator Android 16 yang dilarang install (laptop lag), dan
  sub-cek lain (battery mode/incident/layar mati) dinilai risiko regresinya rendah karena T17.2
  cuma ganti gaya tampilan `build()`, bukan fungsi. Fase ditutup di 3/4 tanpa uji perangkat
  tambahan. 7 unit test baru (`NotificationProgressTest`), semua lint/detekt/test lulus.
  [Report](phase/phase17-live-update-notification/T17.2-redesign-recording-notification/REPORT.md).
  [PHASE-PLAN](phase/phase17-live-update-notification/PHASE-PLAN.md) ·
  [STATUS](phase/phase17-live-update-notification/STATUS.md).
- **Fase 20 — Redesign layar ride & ikon Play tab Ride (2/2, di `main`, regression check penuh lulus 2026-12-11, D-180).** Layar ride: kartu datar bulat per data field, pil REC/JEDA, tombol LAP tonal; tab tengah "Ride" memakai ikon Play. Palet & logika tidak berubah, diuji merekam ride di RMX3830 (simulator GPS), gelap/terang. [PLAN](phase/phase20-ride-screen-redesign/PHASE-PLAN.md) · [STATUS](phase/phase20-ride-screen-redesign/STATUS.md).
- **Fase 19 — Halaman peta detail interaktif (4/4, di `main`, regression check penuh di perangkat lulus 2026-12-11).** Tap peta kartu
  Rute/Riwayat membuka `RouteMapDetailScreen` (MapView hidup: zoom, recenter, 2D/3D dengan bangunan 3D dari tile yang sama,
  marker Mulai/Selesai, garis gradient kecepatan di Riwayat). Tanpa dependency baru (D-177–D-179). Diuji di RMX3830 (debug dan
  release R8): gelap/terang, 320 dp, landscape, offline (cache + region), ride simulasi dan ride asli (REPORT §11). Fix bug
  `ListCardRow` (judul Setelan "Peta" terpecah) ikut masuk. [PHASE-PLAN](phase/phase19-map-detail/PHASE-PLAN.md) ·
  [STATUS](phase/phase19-map-detail/STATUS.md) · [Report](phase/phase19-map-detail/T19.1-T19.3-peta-detail-interaktif/REPORT.md).
- **Task terakhir:** T22.2 — Garasi sepeda + pengingat servis (D-190). T7.3 (fase sebelumnya) sudah
  membangun dasar garasi sepeda; T22.2 menambah **notifikasi sistem** sungguhan setelah ride
  disimpan (bukan sekadar banner sebelum ride) dan **restyle UI** komponen mengikuti mockup T22.0
  (status 3-tingkat Aman/Mendekati batas/Lewat batas + tombol "Sudah diganti" inline dengan dialog
  konfirmasi) — scope diperluas atas pilihan pemilik saat ditanya. Migrasi DB **v12→v13**
  (`bike_components.notified_due`); notifikasi hanya ditandai terkirim setelah benar-benar tampil
  (`FindDueComponentsUseCase` baca + `MarkComponentsNotifiedUseCase` tulis terpisah, bukan satu
  use case gabungan); ID notifikasi per-sepeda agar tidak saling timpa. Code review
  (`/code-review medium`) nemu 7 temuan (4 penting: race timing notifikasi vs `stopRide()`,
  flag ditulis sebelum notifikasi dipastikan tampil, tombol replace tanpa konfirmasi, rename
  komponen ikut reset notifikasi; 3 nit) — 6 diperbaiki, 1 (duplikasi string jenis komponen
  `:platform`/`:feature-ride`, dibatasi ARCH-02) diterima wontfix. `ktlintCheck detekt lint test
  koverVerify assembleDebug` lulus; 11/11 test migrasi (termasuk v12→v13) lulus di RMX3830.
  **Diuji di perangkat fisik** (realme RMX3830, Android 15, build debug): status 3-tingkat tampil
  benar (Aman/Lewat batas), tombol "Sudah diganti" inline + dialog konfirmasi + reset jarak ke 0
  semua jalan, `logcat` bersih. **Belum diuji**: notifikasi sistem setelah ride GPS sungguhan
  (butuh mock-location, pemilik pilih tidak instal tooling tambahan sekarang) — dicatat di
  [BUGS.md T22.2](phase/phase22-post-ride/T22.2-garasi-servis/BUGS.md). **Menunggu review
  pemilik**. Code review kedua (4 temuan: try/catch pelindung sebelum `stopRide()`, cek level
  channel notifikasi, ID notifikasi anti-tabrakan `bikeId.hashCode()`, update kolom `notified_due`
  tunggal anti-race via `BikeComponentDao.markNotified()`) — semua diperbaiki & diverifikasi ulang.
  **Diterima pemilik 2026-12-22**, merge ke `main`.
  [REPORT T22.2](phase/phase22-post-ride/T22.2-garasi-servis/REPORT.md).
- **Task terakhir:** T22.3 — Rekap tahunan "Year in Ride". Kartu baru di tab Riwayat (di bawah ringkasan bulan
  ini) membuka layar rekap tahun berjalan: total jarak/waktu/tanjakan, jumlah ride, jumlah PR, bulan terbaik
  (jarak terjauh), ride terpanjang; navigasi ◀/▶ antar tahun kalender (zona lokal); tombol "BAGIKAN" merender
  kartu jadi PNG off-screen dan membuka share sheet Android (pola `rememberGraphicsLayer` sama dengan share
  card ride Fase 10/11, dibangun sendiri di `:feature-history` — bukan impor dari `:feature-training`, ARCH-02).
  **Tanpa migrasi DB** (tetap skema v13; query baca saja — `ActivityYearRepository` baru dipisah dari
  `ActivityRepository` pola sama `ActivityDayRepository`, plus `BestEffortRepository.countRecordsBetween`).
  13 unit test (`GetYearSummaryUseCaseTest` 6, `YearInRideViewModelTest` 7). `ktlintCheck detekt lint test
  koverVerify assembleDebug` lulus. **Diuji di perangkat fisik** (realme RMX3830, Android 15, build debug):
  kartu entri tampil, rekap tahun berjalan benar untuk data ride yang ada, navigasi tahun kosong menampilkan
  empty state, tombol Bagikan membuka share sheet dengan gambar PNG, `logcat` bersih (satu-satunya StrictMode
  log dari `MapLibre MapSnapshotter` pihak ketiga, bukan kode task ini). Satu bug ditemukan & diperbaiki saat
  uji perangkat: baris navigasi tahun rusak (dua `BigButton` `fillMaxWidth()` tanpa `weight` di `Row` yang sama)
  — diperbaiki dengan `Modifier.weight(1f)`, diverifikasi ulang. Code review medium (6 temuan): race kondisi
  navigasi tahun cepat (job lama dibatalkan + `requestedYear` terpisah dari state), kegagalan query rekap tidak
  lagi crash, semantik `countRecordsBetween` diperjelas (baris rekor, bukan jumlah ride, fake disamakan dengan
  DAO), navigasi "berikutnya" dibatasi ke tahun berjalan, kegagalan capture share (OOM) ditangani, string
  concatenation/magic number dibersihkan — semua diperbaiki & diverifikasi ulang, 4 unit test baru. **Diterima
  pemilik 2026-12-22**, merge ke `main`. [REPORT T22.3](phase/phase22-post-ride/T22.3-year-in-ride/REPORT.md).
- **Task terakhir:** T22.4 — Tantangan & badge lokal. Rencana disetujui pemilik ("pilih yang terbaik dan
  efisien"): target tetap (bukan diatur user) — jarak 100 km/tanjakan 1000 m/8 ride per bulan
  (`core.config.MonthlyChallengeConfig`); status dihitung ulang dari `PeriodTotals` bulan berjalan yang
  sudah ada (`ObserveMonthTotalsUseCase`, dipakai juga kartu "Bulan ini") — **tanpa migrasi DB, tanpa
  repository/use case baru**, fungsi murni `monthlyChallengeProgress()` di `:core`; kartu baru
  "Tantangan bulan ini" di tab Riwayat (antara "Bulan ini" dan "Year in Ride"), progress bar + badge
  "Tercapai" per target. Scope dipersempit: tanpa histori badge bulan-bulan lalu (keputusan efisiensi, lihat
  [REPORT T22.4 §2](phase/phase22-post-ride/T22.4-tantangan-badge/REPORT.md)). 4 unit test baru
  (`MonthlyChallengeTest`), `ktlintCheck detekt lint test koverVerify assembleDebug` lulus. **Diuji di
  perangkat fisik** (realme RMX3830, Android 15, build debug): kartu tampil benar di Riwayat dengan data
  ride nyata (Jarak 7,51/100,00 km, Tanjakan 20/1000 m, Jumlah ride 5/8), progress bar proporsional, tidak
  ada crash (`logcat` bersih dari `FATAL`/`AndroidRuntime`; satu StrictMode saat startup app tidak terkait
  kode task ini). Badge "Tercapai" sendiri belum terlihat di uji ini (tidak ada target tercapai pada data
  yang ada) tapi sudah tercakup unit test. **Diterima pemilik 2026-12-22**, merge ke `main`. **Fase 22
  selesai total (5/5).** **Task berikutnya:** belum ada Fase 23 di roadmap — minta pemilik pilih fase/fitur
  berikutnya; cek `core/06-ROADMAP.md` untuk fase
  berikutnya.
- **Riwayat (task sebelumnya):** T22.1 — Simpan ride jadi rute ("Jadikan rute"). Tombol baru di
  detail Riwayat (bagian "LAINNYA"): track GPS ride disederhanakan (Douglas-Peucker, util yang
  sudah ada) dan disimpan sebagai rute baru, muncul otomatis di tab Rute. Migrasi DB **v11→v12**
  (`routes.source_ride_id`, tanpa foreign key, pola sama `bike_id`, D-189); tap ulang pada ride
  yang sama **mengganti** rute lama (bukan duplikat) — keputusan pemilik. Diterima pemilik
  2026-12-22, merge ke `main`. [REPORT T22.1](phase/phase22-post-ride/T22.1-ride-jadi-rute/REPORT.md).
- **Riwayat (sebelum itu):** T22.0 — Mockup Fase 22 (D-188, lanjutan pola D-184). Halaman baru
  "7 · Fase 22 — Setelah ride" ditambahkan ke canvas live claude.ai yang sama dengan Fase 21
  ("RideComp — Alur Desain Aplikasi"), pakai token & komponen design system "RideComp" yang sudah
  ada. 4 layar: jadikan rute, garasi sepeda & komponen, rekap tahunan "Year in Ride", tantangan &
  badge bulanan. Disetujui pemilik tanpa revisi 2026-12-22.
- **Riwayat (3 task sebelum itu):** T21.4 — Tile Quick Settings "Mulai ride". `RideTileService` baru
  (`android.service.quicksettings.TileService`): pengguna menambahkan tile sendiri ke panel Quick
  Settings, tap membuka layar persiapan ride ("Siap berangkat?") lewat aksi `ACTION_START_RIDE`
  yang sudah ada (sama dengan tombol widget T9.2) — tidak memulai rekaman otomatis (keputusan
  pemilik: lebih aman, izin/kondisi GPS tetap dicek seperti alur biasa). Komponen manifest wajib
  `exported="true"` + `android:permission="BIND_QUICK_SETTINGS_TILE"` (izin sistem, hanya System UI
  yang bisa bind) — **RULE-EXCEPTION disetujui pemilik sebelum implementasi**, dicatat di
  [D-187](reports/decisions/phase21-22-ride-assist-post-ride.md) + entri baru di threat model
  (`core/11-SECURITY-RULES.md` §E). Tanpa logika bisnis baru, tanpa dependency baru, tanpa test
  unit baru (TileService murni kelas framework, tidak ada logic untuk diuji terisolasi).
  `ktlintCheck detekt lint test koverVerify assembleDebug` lulus (1 lint error awal —
  `StartActivityAndCollapseDeprecated` pada overload `Intent` untuk API < 34 — diselesaikan dengan
  `@SuppressLint`, satu-satunya overload yang ada di rentang API itu). **Diuji di perangkat fisik**
  (realme RMX3830, Android 15): tile ditambahkan via `adb shell cmd statusbar add-tile` (perlu
  nama paket **debug** `com.ridecomp.app.debug`, beda dari `com.ridecomp.app` rilis, karena
  `applicationIdSuffix`), tampil dengan label "Mulai ride" + ikon sepeda, tap membuka layar
  persiapan ride dan panel collapse otomatis, `logcat` bersih. **Android 11 (vivo 1904) tidak
  diuji** — keputusan pemilik, dicatat sebagai gap diketahui. Code review (`/code-review medium`)
  nemu 1 bug penting — `onClick()` tidak cek `isLocked`, tile tidak jalan dari lock screen — sudah
  diperbaiki (`unlockAndRun`) + 1 nit (request code PendingIntent bentrok dengan widget), 3 nit lain
  di luar scope tile diterima tanpa diperbaiki (lihat
  [BUGS.md](phase/phase21-ride-assist/T21.4-tile-quick-settings/BUGS.md)). Diuji ulang di perangkat
  setelah fix, semua lint/test lulus lagi. **Sudah di-merge ke `main`**
  (`feature/T21.4-tile-quick-settings`, merge commit tanpa konflik; regression check
  `ktlintCheck detekt lint test koverVerify assembleDebug` + check-docs-links + check-status-sync
  lulus di `main`). **Fase 21 sekarang 4/5** (T21.0 mockup belum direview visual, T21.1–T21.4 di
  `main`). [REPORT T21.4](phase/phase21-ride-assist/T21.4-tile-quick-settings/REPORT.md).
- **Task sebelumnya:** T21.3 — Pengingat lampu (depends on T21.2). Alert sekali per ride "Nyalakan
  lampu", mendekati/setelah matahari terbenam (default 30 mnt sebelumnya, pilihan 15/30/45/60 di
  Setelan) atau saat ride dimulai dini hari sebelum subuh; mati secara default (opt-in). Berbagi slot
  banner dengan pengingat minum/makan — `LightReminderGate` baru (`isPending`/`shownAtMs`/
  `yieldSlot()`) memastikan alert yang keburu "diambil alih" sebelum sempat dilihat tetap muncul lagi
  begitu slotnya kosong, tanpa pernah dua kali dalam satu ride. `SunCalculator` dapat fungsi baru
  `sunriseUtc()` (generalisasi rumus sunset lewat `SunEvent`) untuk deteksi "masih gelap dari malam
  sebelumnya". Unit test baru di `LightReminderTest`, `SunCalculatorTest`, `RideRemindersTest`,
  `LightReminderRecorderTest`, `MappersTest`; `ktlintCheck detekt lint test koverVerify assembleDebug`
  lulus. Code review (`/code-review medium`) **4 ronde**: 7 bug ditemukan & diperbaiki total (lihat
  [BUGS.md](phase/phase21-ride-assist/T21.3-pengingat-lampu/BUGS.md)) — termasuk bug yang baru muncul
  dari perbaikan ronde sebelumnya (fix mutual-exclusion ronde 2 sempat bikin alert hilang permanen
  kalau pre-empted; diperbaiki ronde 3 lewat redesign gate di atas). Ronde ke-4 cuma sisa temuan
  "nit" (diterima, didokumentasikan). **Diuji di perangkat fisik** (realme RMX3830, 2026-12-22): GPS
  palsu (`adb shell cmd location providers set-test-provider-location`, koordinat dipilih agar jam
  lokal di bujur itu dekat sunset saat pengujian — lokasi statis perlu di-nudge sedikit tiap push
  karena koordinat identik tidak selalu diteruskan sebagai fix baru) + setelan lampu aktif (lead 60
  mnt) → banner "Nyalakan lampu" / "Matahari akan terbenam" dengan tombol "Sudah" terbukti **muncul**
  tepat setelah fix GPS pertama segar, dan **tidak muncul lagi** setelah di-"Sudah"-kan sepanjang
  ride. `logcat` bersih. Mock location & izin dicabut, ride uji dibuang setelah selesai. Sekalian
  merombak halaman Setelan "Ride, layar & baterai" (atas permintaan pemilik, digabung di branch yang
  sama): dari daftar flat jadi 5 kartu berjudul (Rekaman, Pengingat, Suara, Layar & Baterai, Satuan)
  memakai `SectionHeader`+`RideCompCard` yang sudah ada di `:ui-common` — tanpa komponen baru, tanpa
  ubah logika/state; diuji di perangkat fisik, tampil benar tanpa crash (detail §11 di REPORT).
  **Sudah di-merge ke `main`** (`feature/T21.3-pengingat-lampu`, merge commit tanpa konflik;
  regression check `ktlintCheck detekt lint test koverVerify assembleDebug` + check-docs-links +
  check-status-sync lulus di `main`). Detail:
  [REPORT T21.3](phase/phase21-ride-assist/T21.3-pengingat-lampu/REPORT.md).
- **Riwayat (4 task sebelum itu):** T21.2 — ETA & jam sunset. Dua field data baru di kategori Navigasi: "Jam tiba"
  (`ARRIVAL_ETA`, jam kedatangan = sekarang + sisa waktu rute, hanya saat rute aktif) dan "Matahari
  terbenam" (`SUNSET`, dihitung offline dari GPS + tanggal lewat `SunCalculator` baru di `:core`, algoritma
  NOAA/Sunrise Equation). Field lama `ROUTE_ETA` (durasi "Sisa waktu") tidak diubah — keputusan dari
  klarifikasi sebelum implementasi. 9 unit test baru, `ktlintCheck detekt lint test koverVerify
  assembleDebug` lulus. Diuji di perangkat fisik (realme RMX3830) dengan GPS palsu (`adb shell cmd
  location providers set-test-provider-location`, koordinat Jakarta): field "Matahari terbenam" tampil
  **18:05**, cocok ekspektasi sunset Jakarta Desember — mengonfirmasi akurasi algoritma di kondisi nyata.
  "Jam tiba" terverifikasi tampil "--" tanpa rute aktif (sesuai spesifikasi). LeakCanary & StrictMode
  bersih. Build release (R8) juga diverifikasi jalan tanpa crash di perangkat yang sama. **Catatan:** APK
  hasil build release task ini sempat di-install menimpa APK produksi resmi di HP uji tsb — pemilik setuju
  dibiarkan sampai rilis berikutnya (data ride pengguna di HP itu tidak tersentuh). Code review
  (`/code-review medium`) nemu 1 bug penting — `SunCalculator` salah hari UTC untuk bujur jauh dari
  Greenwich (mis. Hawaii) — sudah diperbaiki + test regresi (lihat
  [BUGS.md](phase/phase21-ride-assist/T21.2-eta-sunset/BUGS.md)), diverifikasi ulang, semua lint/test
  lulus lagi. **Sudah di-merge ke `main`** (`feature/T21.2-eta-sunset`, merge commit, tanpa konflik;
  regression check `ktlintCheck detekt lint test koverVerify assembleDebug` + check-docs-links +
  check-status-sync lulus di `main`).
  [REPORT T21.2](phase/phase21-ride-assist/T21.2-eta-sunset/REPORT.md).
- **Riwayat (5 task sebelum itu):** T21.1 — alert makan/minum, opsi interval jarak (D-185). Fitur basis-waktu
  ternyata sudah ada sebelumnya; task ini cuma nambah `ReminderBasis.Distance` di `ReminderScheduler`
  (`:core`), setelan `drinkIntervalKm`/`eatIntervalKm` (mutually exclusive dgn basis menit), UI toggle
  Waktu/Jarak di `:feature-settings`. Tanpa dependency/migrasi skema baru (kolom
  `reminder_by_distance_m` di `ActivityProfileEntity` sudah ada tapi di luar scope). 7 unit test baru,
  `ktlintCheck detekt lint test koverVerify assembleDebug` lulus. Diuji di perangkat fisik (realme
  RMX3830): UI toggle Waktu/Jarak berfungsi, LeakCanary bersih, StrictMode bersih dari kode kita,
  tanpa crash. Code review (`/code-review medium`) nemu 1 bug penting — toggle tidak clear basis
  lama — sudah diperbaiki & diverifikasi ulang di perangkat. Sudah **di-merge ke `main`**
  (`feature/T21.1-alert-makan-minum`). Alert jarak disimulasikan end-to-end: (1) test baru
  `RideRecorderTest` (GPS fix asli + tick satu per detik, bukan cuma `ReminderScheduler` terisolasi)
  — lulus; (2) simulasi GPS beneran di perangkat fisik (`adb shell cmd location providers
  set-test-provider-location`, 3 km bertahap sambil ride sungguhan jalan di HP) — banner "Waktunya
  minum" terbukti muncul tepat di 3,05 km, sesuai setelan. **T21.1 selesai** (pemilik pilih simulasi
  sebagai pengganti rekam ride beneran di jalan). Detail:
  [REPORT T21.1](phase/phase21-ride-assist/T21.1-alert-makan-minum/REPORT.md).
- **Fase aktif:** 27 (peta lanjutan), 28 (baterai adaptif). Fase 23, 26, dan 29 selesai di `development`; Phase Gate Fase 23 sebagian (sisa: update tooling, cek update dependency, MobSF, sensor BLE sungguhan), Fase 26 dan 29 belum. Fase 24 dibatalkan pemilik ([D-219](reports/decisions/phase24-intervals-icu.md)).
  Fase 19 dan 20 belum diuji langsung oleh pemilik. Fase 25 dan 30 baru berupa kerangka; urutannya bukan wajib.
- **Task terakhir:** T26.2 peringatan hujan saat ride, di-merge 2026-12-24 ([Report](phase/phase26-weather/T26.2-peringatan-hujan/REPORT.md)). Laporan task lain ada di STATUS tiap fase (tabel di bawah).
- **Task berikutnya:** T31.2 aturan mengedit rute menunggu review pemilik ([REPORT](phase/phase31-route-builder/T31.2-aturan-edit/REPORT.md)), sesudah itu T31.3 layar Buat rute. Fase 31 Buat rute sendiri ([PLAN](phase/phase31-route-builder/PHASE-PLAN.md)), D-266. Sesudah itu: jenis sepeda aktif untuk Latihan (BUGS T10.16 #8), lalu persiapan rilis. T10.16 onboarding baru diterima pemilik 2026-12-25 ([Report](phase/phase10-beta-release/T10.16-onboarding-baru/REPORT.md)). T22.5 redesign Year in Ride diterima pemilik 2026-12-25 ([Report](phase/phase22-post-ride/T22.5-redesign-year-in-ride/REPORT.md)). T16.12 kartu latihan dan peta di homepage diterima pemilik 2026-12-24 ([Report](phase/phase16-training-coach/T16.12-kartu-homepage/REPORT.md)). T27.0 jalur balik ke rute (D-261) diterima pemilik 2026-12-24 ([Report](phase/phase27-advanced-maps/T27.0-jalur-balik/REPORT.md)).
- **Alur kerja baru (2026-12-22):** setiap task sekarang mengikuti ① Rencana → ①b **Desain UI** (wajib
  bila task menyentuh tampilan, direview pemilik sebelum lanjut) → ② Implementasi + test → ③ Code
  review → ④ Uji device fisik/simulasi → ⑤ **Create MR** → ⑥ Feature Report. Detail lengkap:
  `core/10-FEATURE-CHECKLIST.md`.
- Catatan analytics (sesi 2026-12-09): Firebase/SDK analytics pihak ketiga **tetap dilarang** (DEP-03/SUP-09) — pakai logging lokal + tombol kirim laporan bug manual, dan GitHub Release download count sebagai proxy jumlah unduhan (belum diimplementasi, bukan task terjadwal).
- Ditunda: T12.5c, T12.4 Wear OS.

## Status semua fase
| Fase | Nama | Status | Detail |
|---|---|---|---|
| 0 | Fondasi | Selesai (13/13) | [STATUS](phase/phase00-foundation/STATUS.md) |
| 1 | Perekam GPS (MVP-a) | Selesai (19/20, T1.16 ditunda) | [STATUS](phase/phase01-gps-recorder/STATUS.md) |
| 2 | Sensor BLE, keselamatan & backup | Selesai (17/17) | [STATUS](phase/phase02-sensors-safety-backup/STATUS.md) |
| 3 | Navigasi rute | Selesai (13/13) | [STATUS](phase/phase03-route-navigation/STATUS.md) |
| 4 | Latihan & analisis | Selesai (9/9) | [STATUS](phase/phase04-training-analysis/STATUS.md) |
| 4G | Panduan pengguna | Selesai (3/3) | [STATUS](phase/phase04g-user-guide/STATUS.md) |
| 5 | Strava API | Selesai (5/5) | [STATUS](phase/phase05-strava/STATUS.md) |
| 6 | iOS | Belum mulai (0/6) | [STATUS](phase/phase06-ios/STATUS.md) |
| 7 | Fitur lanjutan | Selesai | [STATUS](phase/phase07-advanced-features/STATUS.md) |
| 9 | Trainer & widget | Selesai | [STATUS](phase/phase09-trainer-widget/STATUS.md) |
| 10 | Rilis beta & masukan pengguna (termasuk Fase 8) | Selesai | [STATUS](phase/phase10-beta-release/STATUS.md) |
| 11 | Analisa ride, usaha terbaik, tema & peta offline | Selesai (15/15) | [STATUS](phase/phase11-ux-analysis-maps/STATUS.md) |
| 12 | Detak jantung dari smartwatch | Ditutup (5/7; T12.4 & T12.5c ditunda) | [STATUS](phase/phase12-smartwatch-hr/STATUS.md) |
| 13 | Tampilan responsif layar kecil | Selesai (8/8; rilis gabungan 0.10.0, D-147) | [STATUS](phase/phase13-small-screen/STATUS.md) |
| 14 | Akurasi perhitungan fisik (power, kecepatan) | Selesai (2/2; verifikasi ride nyata dilewati, D-152, D-153) | [STATUS](phase/phase14-physics-accuracy/STATUS.md) |
| 15 | Strava webhook & deauthorization | Selesai (2/2) | [STATUS](phase/phase15-strava-webhook/STATUS.md) |
| 16 | Latihan — rekomendasi & pengingat (coach) | Selesai (9/9; ditutup tanpa screenshot, D-171) | [PHASE-PLAN](phase/phase16-training-coach/PHASE-PLAN.md) |
| 17 | Live Update Notification (rekaman ride) | Ditutup (3/4; T17.3 di-skip total, D-176) | [PHASE-PLAN](phase/phase17-live-update-notification/PHASE-PLAN.md) |
| 18 | Redesign UI (Riwayat, Latihan, Rute, Setelan) | Selesai total (4/4 + revisi lanjutan) | [PHASE-PLAN](phase/phase18-ui-redesign/PHASE-PLAN.md) |
| 19 | Halaman peta detail interaktif | Selesai (4/4, di `main`, regression check lulus) | [PHASE-PLAN](phase/phase19-map-detail/PHASE-PLAN.md) · [STATUS](phase/phase19-map-detail/STATUS.md) |
| 20 | Redesign layar ride & ikon Play tab Ride | Selesai (2/2, di `main`, regression check lulus) | [PHASE-PLAN](phase/phase20-ride-screen-redesign/PHASE-PLAN.md) · [STATUS](phase/phase20-ride-screen-redesign/STATUS.md) |
| 21 | Bantuan saat ride | Selesai total (5/5, T21.3–T21.4 baru di `development`, mockup T21.0 disetujui pemilik) | [PHASE-PLAN](phase/phase21-ride-assist/PHASE-PLAN.md) · [STATUS](phase/phase21-ride-assist/STATUS.md) |
| 22 | Setelah ride | Selesai total (5/5), di `development` | [PHASE-PLAN](phase/phase22-post-ride/PHASE-PLAN.md) · [STATUS](phase/phase22-post-ride/STATUS.md) |
| 23 | Workout terstruktur | Selesai (7/7), di `development`; Phase Gate sebagian | [PHASE-PLAN](phase/phase23-structured-workout/PHASE-PLAN.md) · [STATUS](phase/phase23-structured-workout/STATUS.md) |
| 24 | Integrasi intervals.icu | Dibatalkan pemilik (D-219) | [PHASE-PLAN](phase/phase24-intervals-icu/PHASE-PLAN.md) · [STATUS](phase/phase24-intervals-icu/STATUS.md) |
| 25 | BLE sosial | Dijadwalkan, belum mulai (kerangka awal) | [PHASE-PLAN](phase/phase25-ble-social/PHASE-PLAN.md) · [STATUS](phase/phase25-ble-social/STATUS.md) |
| 26 | Cuaca | Selesai (4/4), di `development`; Phase Gate belum | [PHASE-PLAN](phase/phase26-weather/PHASE-PLAN.md) · [STATUS](phase/phase26-weather/STATUS.md) |
| 27 | Peta lanjutan | Selesai (7/7) | [PHASE-PLAN](phase/phase27-advanced-maps/PHASE-PLAN.md) · [STATUS](phase/phase27-advanced-maps/STATUS.md) |
| 28 | Baterai adaptif ride panjang | Berjalan (2/3) | [PHASE-PLAN](phase/phase28-adaptive-battery/PHASE-PLAN.md) · [STATUS](phase/phase28-adaptive-battery/STATUS.md) |
| 29 | Analisis lanjutan | Selesai (5/5, Phase Gate belum) | [PHASE-PLAN](phase/phase29-advanced-analysis/PHASE-PLAN.md) · [STATUS](phase/phase29-advanced-analysis/STATUS.md) |
| 30 | Backup otomatis Google Drive | Dijadwalkan, belum mulai (kerangka awal) | [PHASE-PLAN](phase/phase30-gdrive-backup/PHASE-PLAN.md) · [STATUS](phase/phase30-gdrive-backup/STATUS.md) |
| 31 | Buat rute sendiri | Berjalan, mulai T31.1 | [PHASE-PLAN](phase/phase31-route-builder/PHASE-PLAN.md) · [STATUS](phase/phase31-route-builder/STATUS.md) |

## Setup di device baru
1. `git clone https://github.com/wahyurama-creator/Ridecomp.git` (atau `git pull`), lalu `git switch development`.
2. JDK **21** + Android SDK (API 37). `./gradlew assembleDebug` harus berhasil.
3. `git config core.hooksPath scripts/git-hooks` (cek secret sebelum commit).
4. Baca berurutan: [`../CLAUDE.md`](../CLAUDE.md) → file ini → [`core/`](core) (aturan wajib) → folder fase aktif.
5. Dengan Claude Code: *"Baca CLAUDE.md dan docs/MEMORY.md, lalu kerjakan task berikutnya. Tampilkan rencananya dulu."*

## Alur setiap task (ringkas)
Branch `feature/<TaskID>-<slug>` → rencana disetujui pemilik → kode + test → `./gradlew ktlintCheck detekt lint test koverVerify assembleDebug` → uji perangkat (HP low-end, build rilis untuk performa) → `T<id>/REPORT.md` di folder fasenya → keputusan baru di `reports/DECISIONS.md` → perbarui `phaseXX/STATUS.md` dan file ini → `scripts/check-docs-links.sh` + `scripts/check-status-sync.py` → review agent → merge `--no-ff` ke `development`.

## Hanya di laptop pemilik (tidak ada di repo)
- **Kunci rilis** `~/.ridecomp/ridecomp-release.jks` + `keystore.properties`: hanya pemegangnya yang bisa membuat APK rilis yang menimpa versi pengguna. Simpan cadangan di dua tempat; jangan pernah di-commit. Kolaborator cukup build debug.
- Login `gh` untuk membuat GitHub Release; secret token server Strava (Cloudflare Worker).

## Membuat rilis
Naikkan `versionCode`/`versionName` di `app/build.gradle.kts` → catatan rilis `releases/RELEASE-NOTES-x.y.z.md` → `./gradlew … assembleRelease` → cek sertifikat sama (`apksigner`, SHA-256 `F4:E9:68:90…:09:41`) → `SHA256SUMS.txt` → tag `vX.Y.Z` → `gh release create … --prerelease` dengan APK per ABI, checksum, `releases/PRIVACY.md`. Pengguna 0.9.1+ otomatis melihat kartu "Versi … tersedia".

## Catatan terbuka
- Data uji di HP: ride simulasi "Gowes Siang" (tanpa HR) ditambahkan atas izin pemilik saat uji T11.5.
- Anggaran performa Fase 11 (§8 di [phase/phase11-ux-analysis-maps/PHASE-PLAN.md](phase/phase11-ux-analysis-maps/PHASE-PLAN.md)): T11.1–T11.2 baru diukur dengan build debug (indikasi); pengukuran build rilis + pembanding sebelum Fase 11 di akhir fase.
- Strava: kapasitas atlet 10 (self-service); pengajuan kenaikan menunggu 10 slot penuh (formulir sudah diisi, belum dikirim).
- Uji lapangan nyata (bukan simulasi) untuk smart trainer dan ride panjang belum dilakukan ([testing/field-tests.md](testing/field-tests.md)).
