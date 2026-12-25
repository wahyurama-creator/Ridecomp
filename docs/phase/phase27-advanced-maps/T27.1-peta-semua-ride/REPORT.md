---
Phase: phase27-advanced-maps
Status: done
Depends on: Fase 19 (peta detail)
Related: T27.0, T27.2, BUGS.md
---

# Feature Report — T27.1: Peta semua ride

**Tanggal:** 2026-12-24
**Branch:** `feature/T27.1-ride-heatmap`
**Status:** Di-merge atas delegasi pemilik 2026-12-24, belum dicek pemilik

## 1. Ringkasan
Di Riwayat ada kartu **Peta semua ride**. Isinya satu peta dengan garis semua ride yang tersimpan. Jalan yang sering dilewati
tampak lebih pekat. Peta terisi bertahap, mulai dari ride terbaru.

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `LoadRideHeatmapUseCase`, `HeatmapRepository`, `HeatmapConfig` | Membaca ride satu per satu, memotong garis di jeda GPS, menyederhanakannya |
| Data (`:data`) | `HeatmapRepositoryImpl`, `TrackPointDao`, `ActivityDao` | Rata-rata posisi per 5 detik, dihitung di database |
| Design system (`:ui-common`) | `RideHeatmapScreen`, `DetailMap` | Memakai peta detail yang sudah ada, dengan lapisan garis baru |
| Presentation (`:feature-history`) | `RideHeatmapRoute`, `RideHeatmapViewModel`, `HistoryScreen` | Halaman dan kartu pembukanya |
| App | Koin, navigasi | Wiring |

Keputusan baru: D-241 sampai D-243.

## 3. Dependency baru
Tidak ada. Tidak ada izin, tabel, atau migrasi baru.

## 4. Resource & siklus hidup
MapView yang sama dengan peta detail: mengikuti siklus layar dan dilepas saat layar ditutup. Tidak ada GPS, BLE, atau wakelock.
Paling banyak 60.000 titik di memori. Pembacaan berhenti saat layar ditutup.

## 5. Hasil testing
- `./gradlew ktlintCheck detekt lint test koverVerify :app:assembleDebug`: BUILD SUCCESSFUL, exit 0 pada kode final.
- Test baru: `LoadRideHeatmapUseCaseTest` (4), `RideHeatmapViewModelTest` (3), satu di `RideCompDatabaseTest`.
- Test database dijalankan di emulator API 37: `RideCompDatabaseTest` lulus.
- Emulator: kartu tampil di Riwayat dengan 18 ride. Peta terbuka di area ride terbaru, jalan yang berulang tampak lebih pekat, dan
  tombol perkecil berfungsi. Tidak ada crash.
- Kecepatan di emulator, riwayat buatan 100 ride × 2 jam (720.000 titik): 10 ride pertama tampil setelah 0,8 detik, semuanya selesai
  dalam 3,8 detik, 14.116 titik tersimpan di memori. Test ini sementara dan tidak disimpan di repo.
- **Belum diuji:** HP fisik low-end, build release, dan tampilan catatan batas 60.000 titik di layar.
- `/code-review`: dua ronde `medium` (3 + 1 temuan, semuanya diperbaiki), lalu `low` tanpa temuan.
  Dua commit terakhir (navigasi dan test) direview `low` terpisah, juga tanpa temuan.

## 6. Keamanan
Data tetap di HP. Peta ini menunjukkan rumah dan kebiasaan pengendara, jadi sengaja tidak ada tombol bagikan (D-243). Tidak ada
lokasi di log. Bila peta online aktif, area yang dibuka diminta ke penyedia peta, sama seperti peta lain di app.

## 7. Penyimpangan dari spesifikasi / RULE-EXCEPTION
Tidak ada. Tidak dibuat mockup terpisah, karena halamannya memakai peta detail dan kartu yang sudah ada.

## 8. Risiko & bug yang diketahui
Lihat [BUGS.md](BUGS.md). Bila titiknya melebihi 60.000, ride terlama tidak tampil dan jumlahnya disebutkan di layar.
