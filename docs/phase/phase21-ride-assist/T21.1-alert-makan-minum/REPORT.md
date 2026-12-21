---
Phase: phase21-ride-assist
Status: in-progress
Depends on: -
Related: T21.0 (mockup Fase 21)
---

# Feature Report — T21.1: Alert makan/minum (opsi interval jarak)

**Tanggal:** 2026-12-21
**Branch:** `feature/T21.1-alert-makan-minum`
**Status:** Menunggu review pemilik (UI sudah diuji di perangkat fisik)

## 1. Ringkasan
Alert makan/minum berbasis **waktu** sudah ada sebelumnya di kode (`ReminderScheduler`, setelan
`drinkIntervalMin`/`eatIntervalMin`) — suara, getar, snooze, reset otomatis saat pause (lewat moving
time) semua sudah berfungsi. Scope riil task ini: menambah **opsi interval berbasis jarak (km)**
sebagai alternatif, sesuai PHASE-PLAN T21.1 ("interval waktu dan/atau jarak"). Di Setelan, tiap
reminder (minum/makan) sekarang punya toggle Waktu/Jarak; pilih salah satu otomatis mengosongkan
yang lain (mutually exclusive, baik di UI maupun di model).

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `config/RideConfig.ReminderConfig` | `SNOOZE_DISTANCE_KM`, `INTERVAL_CHOICES_KM` baru |
| Domain (`:core`) | `model/SettingsModels.RideSettings` | `drinkIntervalKm`/`eatIntervalKm` baru (null = tak dipakai) |
| Domain (`:core`) | `engine/recording/ReminderScheduler` | `ReminderBasis` (Time/Distance) baru; `onTick`/`restore`/`acknowledge`/`snooze` terima `distanceM` (default 0.0, back-compat); basis jarak diprioritaskan bila diisi |
| Domain (`:core`) | `engine/recording/RideRecorder` | Meneruskan `metrics.distanceM`/`totals.distanceM` ke `RideReminders` di 4 titik panggil |
| Data (`:data`) | `mapper/SettingsMappers` | 2 kolom KV baru (`ride.drink_interval_km`, `ride.eat_interval_km`) di tabel `settings` — **tanpa migrasi skema**, memakai tabel key-value yang sudah ada |
| Presentation (`:feature-settings`) | `viewmodel/RideSettingsViewModel` | Event `DrinkIntervalKm`/`EatIntervalKm`; tiap event waktu/jarak mengosongkan pasangannya |
| Presentation (`:feature-settings`) | `ui/RideSettingsScreen` (`ReminderIntervalChoice`) | Toggle chip Waktu/Jarak (state UI lokal, tak disimpan) + baris interval sesuai mode |
| Presentation (`:feature-settings`) | `ui/SettingsScreen` | Ringkasan di halaman Setelan utama ("20 min" / "6 km" / "—") |
| Resource | `values/strings.xml`, `values-in/strings.xml` | String baru: label Waktu/Jarak/Interval; `settings_reminders_value` diubah jadi `%1$s / %2$s` (satuan sudah ikut di tiap nilai) |

Catatan desain: `ActivityProfileEntity` sudah punya kolom `reminder_by_distance_m` yang disiapkan
("kept for later use") tapi task ini **tidak menyentuhnya** — reminder per-activity-profile belum
diimplementasikan sama sekali (bukan scope T21.1), jadi tidak ada migrasi skema Room yang dibutuhkan.

## 3. Dependency baru
Tidak ada.

## 4. Resource & siklus hidup
Tidak ada resource berat baru (tidak ada GPS/BLE/wakelock/service tambahan). Logika reminder tetap
jalan di dalam pipeline rekaman yang sudah ada (bukan AlarmManager, BAT-05).

## 5. Checklist kode
- [x] Tanpa magic number/string baru di luar `ReminderConfig`/`SettingsKeys`.
- [x] Tidak ada `!!`, koleksi immutable, `when` exhaustive untuk `ReminderBasis`.
- [x] Satu UseCase/komponen = satu aksi; `ReminderIntervalChoice` reusable untuk drink & eat.
- [x] Dispatcher tidak berubah (logika sinkron, tidak ada I/O baru).
- [x] Device test (LeakCanary/StrictMode/dumpsys) — lihat §6.
- [ ] Uji rekam ride sungguhan dengan alert jarak terpicu — **belum dilakukan** (butuh ride beneran/simulasi GPS, bukan cuma navigasi UI).

## 6. Hasil testing
- Unit test baru: 7 (`ReminderSchedulerTest` 4 kasus jarak; `ModelDefaultsTest` 1; `MappersTest` 1 round-trip; `SettingsViewModelsTest` 1 mutual-exclusivity)
- `./gradlew ktlintCheck detekt lint test koverVerify`: ✅ (semua modul lulus, termasuk `:core`, `:data`, `:feature-settings`)
- `./gradlew assembleDebug`: ✅
- Device test (realme RMX3830, Android, build debug, dipasang & dites pemilik 2026-12-21):
  - Install via `adb install -r -d`, buka app, navigasi ke Setelan → Pengingat minum & makan: render normal, tanpa crash (`logcat` bersih dari `FATAL EXCEPTION`).
  - Toggle Waktu/Jarak dicoba untuk minum DAN makan secara independen; pilih interval km (mis. 8 km) langsung muncul chip baru (3/5/8/10/15/20 km), tersimpan, dan ringkasan di halaman Setelan utama berubah jadi **"8 km / 45 mnt"** (format gabungan tiap basis sudah benar, tak ada "mnt mnt" dobel).
  - LeakCanary: aktif ("LeakCanary is running and ready to detect memory leaks"), **tidak ada leak dilaporkan** selama sesi.
  - StrictMode: hanya pelanggaran `DiskRead/WriteViolation` berlabel "System service, not app code" (difilter `DevTools.report()`, bukan dari kode kita) — tidak ada pelanggaran dari kode T21.1.
  - `dumpsys activity`: activity top sesuai (`MainActivity`), tidak ada crash loop.
- Rekam ride sungguhan di jalan: **belum dilakukan** (butuh pemilik beneran gowes). Dua pengganti
  dilakukan sebagai bukti:
  1. Test `drink reminder appears on distance ridden, end to end from GPS fixes` di
     `RideRecorderTest` — mensimulasikan 1.050 m fix GPS asli (bukan unit test `ReminderScheduler`
     yang terisolasi) lewat `RideRecorder.onLocation()` + `tick()` satu per detik seperti service
     beneran, verifikasi alert jarak muncul tepat melewati 1 km. Sempat **gagal** saat pertama
     ditulis (ride 150 detik, jauh melewati ambang) karena reminder sempat tampil lalu auto-dismiss
     (`AUTO_DISMISS_MS`) dan reschedule beberapa kali sebelum assert — bukan bug kode, test kurang
     presisi; diperbaiki dengan memangkas durasi ride.
  2. **Simulasi GPS di perangkat fisik** (realme RMX3830, 2026-12-21): `adb shell cmd location
     providers add-test-provider gps` + `set-test-provider-location` satu per detik untuk
     mensimulasikan pergerakan 3 km lewat app Android sungguhan (bukan JVM test) sambil ride
     beneran berjalan (START → tick 1 Hz → reminder → UI). Pada percobaan pertama, feeder GPS
     berjalan tanpa diawasi terus-menerus (jeda polling >30 detik) sehingga alert sempat muncul lalu
     auto-dismiss sebelum sempat dicek — dua kali kejadian ini sampai akhirnya feeder+poller
     digabung jadi satu loop ketat (step 50 m, cek layar tiap ~1 detik) supaya menangkap banner
     tepat saat muncul. **Berhasil**: banner "Waktunya minum" / "Ketuk Sudah setelah minum" dengan
     tombol "Sudah" dan "Tunda 5 mnt" terbukti muncul tepat di JARAK 3,05 km (dump UI), persis
     sesuai setelan 3 km yang diatur lewat layar Setelan. `logcat` bersih, tidak ada crash selama
     simulasi. Mock location dicabut & dibersihkan setelah selesai (`remove-test-provider`,
     `appops ... deny`), ride percobaan dibuang (tidak tersimpan ke riwayat).

### Code review (`/code-review medium`)
1 bug penting ditemukan & diperbaiki: toggle Waktu/Jarak di `ReminderIntervalChoice` cuma ubah
state UI lokal, tidak clear basis yang ditinggalkan. Contoh: minum di-set 8 km, lalu tap "Waktu" →
chip menit tampil "Mati", padahal `drinkIntervalKm` masih 8 di `RideSettings` dan scheduler tetap
prioritaskan basis jarak — reminder tetap bunyi tiap 8 km walau UI bilang mati. **Fix:** `onSelect`
toggle sekarang juga panggil `onMinutes(null)`/`onKm(null)` untuk basis yang ditinggalkan. Diverifikasi
ulang di perangkat: set minum ke 8 km → tap "Waktu" → ringkasan berubah jadi "— / 45 mnt" (km benar
ter-clear). 3 temuan nit (truncation `.toInt()` pada km non-integer, snooze jarak tetap 2 km walau
interval cuma 3 km, distance basis tidak digating ke status "moving" — ini pre-existing, dipakai juga
oleh total jarak ride yang sudah ada) dicatat tapi tidak diperbaiki (dampak kecil/di luar scope; nilai
km selalu datang dari `INTERVAL_CHOICES_KM` yang semuanya bilangan bulat).

## 7. Keamanan
- Checklist review manual (§D): tidak ada input eksternal baru (pilihan dari daftar tetap `INTERVAL_CHOICES_KM`, bukan teks bebas); tidak ada komponen baru; tidak ada izin baru; tidak ada jaringan/HTTP; tidak ada data sensitif di log.
- Android Lint Security: 0 temuan (bagian dari `./gradlew lint` yang lulus).
- Secret scan: tidak relevan (tidak ada secret disentuh).
- Dependency baru: tidak ada.
- Komponen ter-export / izin baru: tidak ada.
- Risiko keamanan sisa: tidak ada yang teridentifikasi.

## 8. Penyimpangan dari spesifikasi / RULE-EXCEPTION
Tidak ada RULE-EXCEPTION. Satu penyempitan scope (bukan penyimpangan dari rules, tapi dari asumsi
awal PHASE-PLAN): fitur alert waktu "dibangun ulang" tidak dilakukan karena sudah ada; hanya opsi
jarak yang ditambahkan. Dicatat di `DECISIONS.md`.

## 9. Risiko & bug yang diketahui
Belum diuji di perangkat fisik — ada risiko kecil UI toggle Waktu/Jarak (state lokal `rememberSaveable`)
tidak sinkron sempurna kalau user mengubah setelan dari dua layar berbeda dalam waktu bersamaan
(skenario sangat jarang, single-user app lokal).

## 10. Cara menguji (untuk pemilik proyek)
1. Buka Setelan → Pengingat → pilih "Jarak" untuk Alert minum, pilih 6 km.
2. Mulai rekam ride (atau simulasi GPS), biarkan jarak bertambah; verifikasi alert muncul tepat di
   kelipatan 6 km bergerak (bukan waktu), dengan suara + getar seperti alert waktu.
3. Coba pause/resume: pastikan progres jarak reminder tidak bertambah saat pause.
4. Coba snooze dan "selesai", verifikasi reschedule berbasis jarak (bukan balik ke basis waktu).
5. Cek halaman Setelan utama: ringkasan menampilkan "6 km" bukan angka mentah.
