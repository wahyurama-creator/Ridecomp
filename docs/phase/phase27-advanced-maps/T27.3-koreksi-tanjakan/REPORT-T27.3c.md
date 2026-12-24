---
Phase: phase27-advanced-maps
Status: in-progress
Depends on: T27.3a (mesin hitung), T27.3b (unduhan data)
Related: T27.5, D-148, D-252, D-253, D-256, D-257
---

# Feature Report — T27.3c: Hitung ulang tanjakan ride

**Tanggal:** 2026-12-24
**Branch:** `feature/T27.3c-hitung-ulang-tanjakan`
**Status:** Menunggu diterima pemilik

## 1. Ringkasan
Di HP tanpa barometer, tanjakan dan penurunan ride dihitung dari data ketinggian yang sudah diunduh. Ride yang baru disimpan dikoreksi otomatis.
Ride lama hanya berubah lewat tombol "Hitung ulang tanjakan" di kartu Elevasi. Angka baru dipakai juga di riwayat, total bulan, dan rekor tanjakan;
angka GPS asli tetap disimpan dan ditampilkan. Garis bantu semua grafik ride lebih terang di tema gelap.

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `ClimbUseCases.kt`, `TerrainSource`, `AnalyzeActivitiesUseCase`, `Activity.gpsClimb` | Koreksi berjalan sebelum rekor dihitung |
| Data | Room v17 (`gps_ascent_m`, `gps_descent_m`), `SavedRideEdits` | Ride tersimpan diubah per kolom |
| Platform | `AndroidElevationPackStore.read` | Membuka paket hanya selama menghitung |
| UI | `ClimbFooter`, `ActivityDetailViewModel`, `RideChart` | Sesuai [mockup](https://claude.ai/artifact/Lv4n4z9Ce9jfMNmuZb4dX1) B1–B7 |
| App | `AppViewModel` | Upload Strava menunggu analisis (D-257) |

## 3. Dependency baru
Tidak ada.

## 4. Resource & siklus hidup
File data ketinggian ditutup di `finally` (tabel 09 §1). Tidak ada GPS, BLE, wakelock, atau service.

## 5. Hasil testing
| Pemeriksaan | Hasil |
|---|---|
| `ktlintCheck detekt lint test koverVerify assembleDebug` | BUILD SUCCESSFUL (2026-12-24) |
| Tes migrasi di emulator (`RideCompMigrationTest`) | 15 dari 15 lolos; angka GPS asli bertahan walau dihitung dua kali |
| Database app di emulator, v16 ke v17 | Ride lama tidak berubah |
| Ride contoh Yogyakarta–Kaliurang (jalur lurus buatan) | 1012/321 m menjadi 747/0 m; riwayat dan total bulan ikut; tetap setelah app dibuka ulang |
| Ride baru dengan data tersimpan | Terkoreksi otomatis dalam 3 detik setelah app terbuka |
| Ride keluar data, ride tanpa GPS | Angka tidak berubah; pesan dan tombol sesuai mockup |
| Tampilan | Tema gelap dan terang; 720 × 1280 dengan huruf 1,3×: tidak terpotong; tidak ada crash |
| Review | Review agent, semua temuan ada di [BUGS.md](BUGS.md) |

Emulatornya punya barometer, jadi layar diuji dengan build sementara yang menganggap tidak ada barometer (tidak di-commit).
Tidak diuji: HP fisik, build release, TalkBack, ride rekaman asli di app, upload Strava sungguhan, tampilan saat sedang menghitung (terlalu cepat untuk terlihat)
dan pesan gagal (hanya unit test).

## 6. Keamanan (checklist §D)
| Poin | Jawaban |
|---|---|
| Input luar | Paket sudah diperiksa saat diunduh; blok rusak dianggap tidak diketahui |
| Data keluar | Tidak ada; perhitungan di HP |
| Penyimpanan | Internal storage; kolom baru ikut cadangan app |
| Lainnya | Tidak berubah |

## 7. Penyimpangan dari spesifikasi / RULE-EXCEPTION
Tidak ada.

## 8. Risiko & batas yang diketahui
- Grafik, elevasi maks/min, dan tanjakan per lap tetap dari GPS.
- Ringkasan sebelum ride disimpan masih memakai angka GPS.
- Ride yang sudah ada di Strava tidak berubah.
- Ride lebih dari 86.400 titik (sekitar 24 jam) tidak dikoreksi.
