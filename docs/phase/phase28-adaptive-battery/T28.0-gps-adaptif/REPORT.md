---
Phase: phase28-adaptive-battery
Status: done
Depends on: -
Related: T28.1 (setelan dan indikator), T28.2 (uji baterai nyata), BUGS.md
---

# Feature Report — T28.0: Mesin jeda GPS adaptif

**Tanggal:** 2026-12-24
**Branch:** `feature/T28.0-adaptive-gps`
**Status:** Di-merge atas delegasi pemilik 2026-12-24, belum dicek pemilik

## 1. Ringkasan
Pada ride panjang, app mengukur seberapa cepat baterai turun. Bila baterai tidak akan cukup sampai ride selesai, GPS dibaca
tiap 3 lalu 5 detik, bukan tiap detik. Bila baterai ternyata cukup atau HP diisi, GPS kembali tiap detik. Tanpa perkiraan
lama ride (setelannya dibuat di T28.1), tidak ada yang berubah.

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `AdaptiveGpsPolicy`, `AdaptiveGpsConfig` | Mengukur laju baterai dan memilih jeda GPS |
| Domain | `SampleSpreader`, `RecordingSession` | Membagi rata posisi dan jarak di antara dua fix sebelum disimpan |
| Domain | `RideRecorder`, `RideMetricsAccumulator`, `DistanceTracker` | Jeda otomatis, jarak, kecepatan maksimum, tanjakan, ghost, dan segmen benar saat GPS jarang |
| Domain | `RideEventType.GPS_RATE_CHANGED`, `RideSettings.longRideHours` | Event dan setelan baru |
| Data (`:data`) | `SettingsMappers` | Menyimpan setelan |

Spesifikasi §3.1 (baru) dan BAT-03 diperbarui. Keputusan baru: D-235 sampai D-240.

## 3. Dependency baru
Tidak ada. Tidak ada izin, tabel, atau migrasi baru.

## 4. Resource & siklus hidup
Tidak ada resource baru. Permintaan GPS yang sudah ada dipasang ulang dengan jeda baru oleh service, sama seperti saat
ride dijeda. Memori berbatas: paling banyak 10 detik ditahan.

## 5. Hasil testing
- `./gradlew ktlintCheck detekt lint test koverVerify :app:assembleDebug`: BUILD SUCCESSFUL, exit 0 pada kode final.
- Test baru: `AdaptiveGpsPolicyTest` (9), `SlowGpsRideTest` (9), `SampleSpreaderTest` (4), `MappersTest`.
- Emulator API 37, baterai disimulasikan: setelah 21 menit dan baterai turun ke 75%, permintaan GPS ke sistem berubah dari
  1 ke 3 detik; saat HP diisi kembali ke 1 detik. Kecepatan dan segmen live tetap tampil. Tidak ada crash. Uji ini memakai versi
  sebelum perbaikan review ronde 2–4.
- **Belum diuji:** penghematan baterai sebenarnya (T28.2, butuh HP fisik), jeda 5 detik di perangkat, sensor roda, HP tanpa
  barometer di tanjakan, build release.
- `/code-review`: ronde 1–4 `medium` dengan temuan di [BUGS.md](BUGS.md); ronde 5 `low` atas perbaikan terakhir
  memberi 1 temuan yang diterima sebagai batasan (#21).

## 6. Keamanan
Tidak ada input luar, komponen, atau jaringan baru. Log tidak memuat lokasi.

## 7. Penyimpangan dari spesifikasi / RULE-EXCEPTION
BAT-03 (GPS 1 Hz saat ride) diberi pengecualian tertulis untuk ride panjang, hanya bila pengendara memilihnya.

## 8. Risiko & batasan
- Penghematannya belum terbukti. Bila uji T28.2 menunjukkan GPS jarang tidak menghemat di HP pengguna, fitur ini tidak
  berguna di HP itu, tetapi juga tidak merugikan ride lain karena mati secara default.
- Jejak di tikungan lebih kasar, dan waktu segmen bisa meleset beberapa detik.
- Segmen live yang dilewati di atas ±36 km/jam pada jeda 5 detik bisa tidak muncul (D-239).
- Geseran pendek di antrean tidak dihitung. Bila HP mati mendadak, paling banyak 10 detik terakhir hilang (D-240).
