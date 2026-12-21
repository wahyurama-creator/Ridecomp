---
Phase: phase21-ride-assist
Status: in-progress
Depends on: -
Related: T21.0 (mockup Fase 21)
---

# Feature Report — T21.1: Alert makan/minum (opsi interval jarak)

**Tanggal:** 2026-12-21
**Branch:** `feature/T21.1-alert-makan-minum`
**Status:** Menunggu review pemilik (belum diuji di perangkat)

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
- [ ] Device test (LeakCanary/StrictMode/dumpsys) — **belum dijalankan** (lihat §6).

## 6. Hasil testing
- Unit test baru: 7 (`ReminderSchedulerTest` 4 kasus jarak; `ModelDefaultsTest` 1; `MappersTest` 1 round-trip; `SettingsViewModelsTest` 1 mutual-exclusivity)
- `./gradlew ktlintCheck detekt lint test koverVerify`: ✅ (semua modul lulus, termasuk `:core`, `:data`, `:feature-settings`)
- `./gradlew assembleDebug`: ✅
- LeakCanary / StrictMode / `dumpsys`: **belum diuji** — butuh install ke perangkat fisik (lihat catatan memory: tidak install emulator di laptop pemilik tanpa izin).
- Uji perangkat (rekam ride dengan alert jarak aktif): **belum dilakukan**.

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
