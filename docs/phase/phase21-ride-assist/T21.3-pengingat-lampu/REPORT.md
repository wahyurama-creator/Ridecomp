---
Phase: phase21-ride-assist
Status: done
Depends on: T21.2
Related: BUGS.md (BUG-1..5), DECISIONS.md D-186
---

# Feature Report — T21.3: Pengingat lampu

**Tanggal:** 2026-12-22
**Branch:** `feature/T21.3-pengingat-lampu`
**Status:** Menunggu review pemilik

## 1. Ringkasan
Alert sekali per ride "Nyalakan lampu" yang tampil mendekati atau setelah matahari terbenam (default
30 menit sebelumnya, bisa diubah 15/30/45/60 mnt di Setelan), atau saat ride dimulai dini hari sebelum
subuh. Mati secara default (opt-in). Berbagi slot banner yang sama dengan pengingat minum/makan — kalau
diambil alih sebelum sempat dilihat, alert tetap muncul lagi begitu slotnya kosong (tidak hilang
permanen), tapi tidak pernah dua kali dalam satu ride. Diumumkan lewat suara & getaran seperti
pengingat lain; dicatat sebagai event `REMINDER_LIGHT` untuk histori ride.

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `LightReminder.kt` (baru) | Logika due-check (sunset ± lead time, atau masih sebelum sunrise hari itu) + `LightReminderGate` (pending/shown/yield-slot). |
| Domain (`:core`) | `SunCalculator.kt` | Tambah `sunriseUtc()`, `localDateAt()`; generalisasi rumus sunset→`eventForDayNumber` lewat `SunEvent`. |
| Domain (`:core`) | `ReminderScheduler.kt` | `ReminderType.LIGHT`; `RideReminders` gabungkan scheduler + `LightReminderGate`, mutual-exclusion slot banner. |
| Domain (`:core`) | `RideRecorder.kt`, `RecordingSession.kt` | Pasang `RideReminders` baru; `restore()` seed `hasLightReminderFired` dari event ride yang di-recover. |
| Domain (`:core`) | `RideModels.kt`, `SettingsModels.kt`, `RideConfig.kt`, `VoiceAnnouncements.kt`, `ExportUseCases.kt` | `RideEventType.REMINDER_LIGHT`; field setelan `isLightReminderEnabled`/`lightReminderMinutesBefore`; konstanta `LIGHT_MINUTES_BEFORE_SUNSET_DEFAULT`/`LIGHT_MINUTES_CHOICES`; announcement baru. |
| Data (`:data`) | `SettingsMappers.kt` | Key baru + baca/tulis setelan lampu, konsisten dengan field setelan lain. |
| Platform (`:platform`) | `RecordingService.kt` (alert pattern), `AnnouncementSpeech.kt` (suara) | `REMINDER_LIGHT` dipetakan ke pola getar `DOUBLE` dan string suara `voice_light`. |
| Presentation (`:feature-ride`) | `RideComponents.kt` (`RideBanners`) | Banner khusus lampu: judul + detail + tombol "Sudah" saja (tanpa tunda). |
| Presentation (`:feature-settings`) | `RideSettingsScreen.kt`, `RideSettingsViewModel.kt` | Toggle + chip menit di bawah Pengingat Makan. |
| Resource | `strings.xml` (EN/ID) di `feature-ride`, `feature-settings`, `platform` | String baru untuk banner, setelan, dan suara. |

## 3. Dependency baru
Tidak ada.

## 4. Resource & siklus hidup
Tidak ada resource berat baru (GPS/BLE/wakelock/service) — fitur memakai fix GPS yang sudah diambil
`RideRecorder` untuk keperluan lain (jarak/ETA), dengan gerbang freshness yang sama
(`metrics.isFixFresh`, `SAMPLE_MAX_AGE_MS`).

## 5. Checklist kode
- [x] Dependency rule: `SunCalculator`/`LightReminder` murni Kotlin, tanpa `android.*`.
- [x] Logika di `:core` (`LightReminder`, `RideReminders`), bukan di ViewModel/Composable/Service.
- [x] Mapper eksplisit (`SettingsMappers`), UDF di layar Setelan tidak berubah.
- [x] Penamaan sesuai konvensi (`isLightReminderEnabled`, `lightReminderMinutesBefore`, `ReminderType.LIGHT`).
- [x] Tidak ada `!!`; tidak ada magic number baru di luar `RideConfig`/`SettingsKeys`.
- [x] `when` atas `RideEventType`/`ReminderType` tetap exhaustive tanpa `else` di semua pemanggil yang disentuh.
- [x] Tidak ada catch kosong / `CancellationException` ditelan.
- [x] Tidak ada `GlobalScope`/`runBlocking` baru; waktu dari `Clock` yang diinjeksi (tidak ada akses `System.currentTimeMillis()` baru).
- [x] Tidak ada resource berat baru untuk didaftar di tabel siklus hidup.
- [x] Tidak ada perubahan skema DB (setelan lampu lewat key/value `SettingEntity` yang sudah ada).
- [x] Tidak ada data sensitif/lokasi ditulis ke log.
- [x] Checklist keamanan manual §D: tidak ada input eksternal baru (lat/lon sudah divalidasi GPS), tidak ada komponen baru, tidak ada jaringan baru.
- Detekt: `LightReminder.kt` dapat `@Suppress("ReturnCount")` dua kali (early-out berlapis, pola yang sama dipakai di reminder lain) — bukan RULE-EXCEPTION, konsisten dengan kode sejenis di file ini. `RideSettingsViewModel.onEvent` dan `SettingsMappers.toRideSettings()` disesuaikan (lihat §8/catatan di bawah untuk `RideRecorder`).

## 6. Hasil testing
- Unit test baru:
  - `LightReminderTest` — due-check sunset/lead-time/GPS, termasuk regresi tanggal lokal-vs-UTC.
  - `SunCalculatorTest` — 3 test baru untuk `sunriseUtc` (ekuator, Jakarta, polar night).
  - `RideRemindersTest` — interaksi slot banner (scheduled vs light), termasuk regresi "pre-empted lalu muncul lagi tanpa event baru".
  - `LightReminderRecorderTest` — integrasi lewat `RideRecorder`/`RideSimulator` nyata (fire + acknowledge, tetap mati saat disabled).
  - `MappersTest` — round-trip setelan lampu.
- `./gradlew ktlintCheck detekt lint test koverVerify assembleDebug`: ✅ (bersih, dijalankan ulang setelah setiap ronde review).
- LeakCanary / StrictMode: tidak ada temuan baru selama uji perangkat (lihat §10).
- Uji perangkat: realme RMX3830, build debug, 2026-12-22 — lihat §10 untuk langkah & hasil lengkap.

## 7. Keamanan
- Checklist §D (ringkas): tidak ada input eksternal baru selain lat/lon GPS yang sudah divalidasi jalur
  existing; tidak ada komponen ter-export; tidak ada PendingIntent baru; tidak ada penyimpanan baru
  (pakai `SettingEntity` existing); tidak ada jaringan; tidak ada log data lokasi/posisi (hanya
  boolean/menit disimpan, lat/lon tidak pernah di-log).
- Android Lint Security: 0 temuan baru.
- Secret scan: bersih (pre-commit hook).
- Dependency baru: tidak ada.
- Komponen ter-export / izin baru: tidak ada.
- Risiko keamanan sisa: tidak ada yang spesifik ke fitur ini.

## 8. Penyimpangan dari spesifikasi / RULE-EXCEPTION
- `@Suppress("LargeClass")` pada `RideRecorder` — kelas ini sudah melebihi ambang detekt (300 baris)
  sebelum T21.3 dimulai (dikonfirmasi lewat `git stash` A/B test); menambahkan wiring `RideReminders`
  menambah beberapa baris lagi. Memecah `RideRecorder` adalah refactor tersendiri, di luar scope task
  ini. **Disetujui pemilik** (lihat `docs/reports/DECISIONS.md` D-186); dicatat sebagai utang teknis.

## 9. Risiko & bug yang diketahui
Lihat `BUGS.md` di folder task ini untuk daftar lengkap (5 bug ditemukan lewat `/code-review medium`,
semua sudah diperbaiki, 4 ronde review) dan bagian "Catatan" untuk batasan yang diterima:
- `hasFired` tidak di-restore langsung setelah crash — bergantung event yang sudah ter-flush ke DB
  (jendela ~5 detik); risiko kecil, re-fire sekali di skenario langka.
- Fix GPS basi (>3 detik, mis. di dalam gedung) menunda alert sampai fix segar — konsisten dengan
  field GPS lain di recorder, bukan pengecualian khusus.
- Polar night/midnight sun (lat ekstrem): `sunsetUtc`/`sunriseUtc` sama-sama `null` → alert tidak
  pernah menyala. Di luar area penggunaan utama (cycling computer).
- `lightReminderMinutesBefore` dari storage tidak divalidasi ke daftar pilihan UI — konsisten dengan
  field reminder minum/makan yang juga begitu, bukan regresi baru.

## 10. Cara menguji (untuk pemilik proyek)
1. **Unit test:** `./gradlew :core:test --tests "com.ridecomp.core.engine.recording.*ReminderTest" --tests "com.ridecomp.core.engine.sun.SunCalculatorTest"`.
2. **Setelan:** Setelan → Ride, layar & baterai → gulir ke "Pengingat lampu" (di bawah Pengingat Makan)
   → aktifkan → pilih menit sebelum matahari terbenam (default 30, bisa 15/30/45/60).
3. **Uji perangkat fisik** (realme RMX3830, Android, 2026-12-22): GPS palsu (`adb shell cmd location
   providers set-test-provider-location gps --location <lat>,<lon> --accuracy 5`, koordinat dipilih
   agar waktu matahari terbenam di bujur itu dekat dengan jam perangkat saat uji) + setelan lampu
   aktif (lead time 60 mnt) → mulai ride → banner "Nyalakan lampu" / "Matahari akan terbenam" dengan
   tombol "Sudah" **muncul** tepat setelah fix GPS pertama kali segar, field "MATAHARI TERBENAM" di
   layar ride menunjukkan jam yang konsisten. Tekan "Sudah" → banner hilang dan **tidak muncul lagi**
   sepanjang ride, meski kondisi "due" tetap benar pada tick berikutnya. `logcat` bersih, tidak ada
   crash. Ride uji dibuang, mock location & izin dicabut (`remove-test-provider`, `appops ... deny`)
   setelah selesai.
4. **Regresi slot banner:** `RideRemindersTest` (`a light alert pre-empted before it was seen
   reappears once the slot frees up, without a new event`) membuktikan alert tidak hilang permanen
   kalau diambil alih pengingat minum/makan sebelum sempat dilihat.

## 11. Catatan tambahan: redesign halaman "Ride, layar & baterai" (digabung di branch ini atas permintaan pemilik)
Halaman Setelan ini sebelumnya cuma daftar flat `SwitchRow`/`ChoiceChips` tanpa pengelompokan visual.
Atas permintaan pemilik, dirombak jadi 5 kartu berjudul (`SectionHeader` + `RideCompCard`, komponen
desain yang sudah ada, dipakai juga di layar Setelan lain seperti `DisplayUi.kt`) — Rekaman, Pengingat,
Suara, Layar & Baterai (termasuk Satuan di kartu yang sama, tanpa header terpisah untuk menghindari
label dobel "Satuan"). Tidak ada komponen baru, tidak ada perubahan logika/state — murni pengelompokan
visual + judul section baru (string `ride_settings_section_*`). Diuji di perangkat fisik (realme
RMX3830): semua 5 kartu tampil dengan judul section, konten (chip/switch) tidak berubah fungsinya,
tidak ada crash (`logcat` bersih). `ktlintCheck detekt lint test koverVerify assembleDebug` lulus
setelah perubahan ini.
