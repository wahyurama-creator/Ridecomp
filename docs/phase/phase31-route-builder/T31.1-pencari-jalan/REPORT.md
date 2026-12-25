---
Phase: phase31-route-builder
Status: in-progress
Depends on: T27.0
Related: D-261, D-266
---

# Feature Report — T31.1: Pencari jalan antara dua titik

**Tanggal:** 2026-12-25
**Branch:** `feature/T31.1-pencari-jalan`
**Status:** Menunggu review pemilik

## 1. Ringkasan
`LegFinder` di `:core` menempelkan ketukan ke jalan terdekat dan mencari jalan terpendek antara dua titik dari paket peta offline. Kalau tidak bisa, hasilnya garis lurus beserta alasannya: peta belum ada, titik jauh dari jalan, tidak ada jalan yang nyambung, atau terlalu jauh. Belum ada tampilan di task ini.

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `engine/planner/LegFinder`, `RoadArea`, `PlannerConfig` | API baru. Jalan yang terakhir dibaca disimpan, jadi ketukan di sekitarnya cepat. |
| Domain (`:core`) | `RoadNetwork.wayBetween`, `placeNear` | Pencarian A* titik ke titik. Potongan jalan terisolasi di bawah 500 m dilewati saat menempelkan ketukan. |
| Domain (`:core`) | `RoadJoiner` | Pencatatan petak memakai array biasa. Hasil sama, lebih cepat dan hemat memori. Dipakai juga jalur balik T27.0. |
| Platform | `RoadTileSource`, `AndroidRoadTileSource` | Membaca semua paket yang menyentuh suatu daerah, supaya batas provinsi bisa dilewati. |

## 3. Dependency baru
Tidak ada.

## 4. Resource & siklus hidup
| Resource | Diakuisisi | Dilepas | Diverifikasi dengan |
|---|---|---|---|
| Berkas paket peta | Saat jalan dibaca | `finally` di `AndroidRoadTileSource` (tidak berubah) | Kode |
| Jaringan jalan di memori | `place` atau `leg` | `LegFinder.release()`, dipanggil layar di T31.3 | Unit test |

## 5. Checklist kode
Tidak ada `!!`, dispatcher diinjeksi, satu pencarian dalam satu waktu (`Mutex`), konstanta di `PlannerConfig`.

## 6. Hasil testing
- Unit test baru: `LegFinderTest` (8). Semua tes jalur balik T27.0 tetap lulus.
- `./gradlew ktlintCheck detekt lint test koverVerify assembleDebug`: lulus.
- Pencatatan petak lama dan baru dibandingkan di 200 pasang titik Jakarta dengan peta asli: hasilnya sama semua.
- Perbatasan Jakarta–Banten: 476 petak ada di kedua paket dan isinya sama semua, jadi cukup dibaca dari satu paket. Pencarian yang menyeberang provinsi belum diuji langsung.

Waktu satu potongan di emulator (memuat, menempelkan, dan mencari), memori dibatasi 48 MB:

| Daerah | 1 km | 5 km | 10 km | 20 km |
|---|---|---|---|---|
| Desa (Gunungkidul) | 5 ms, maks 11 | 11 ms, maks 22 | 26 ms, maks 33 | 87 ms, maks 176 |
| Yogyakarta | 24 ms, maks 37 | 43 ms, maks 65 | 93 ms, maks 122 | 9 dari 15 ditolak |
| Jakarta | 34 ms, maks 49 | 73 ms, maks 100 | 171 ms, maks 217 | 14 dari 15 ditolak |

- Angka pertama median, dari 40 potongan (1 dan 5 km) atau 15 potongan (10 dan 20 km). Potongan paling awal lebih lambat, sampai 200 ms, karena kode belum panas.
- Dengan batas lama 200.000 ruas dan sebelum pencatatan petak diringankan, 20 km di Jakarta kehabisan memori pada 48 dan 64 MB. Karena itu dibatasi 100.000 ruas jalan.
- **Belum diukur di HP low-end.** Emulator berjalan di prosesor Mac. Kalau HP-nya 10 kali lebih lambat, 5 km butuh sekitar 0,1–0,7 detik (sasaran 1 detik).

## 7. Keamanan
Peta dianggap tidak tepercaya: jumlah ruas dibatasi, peta rusak menghasilkan garis lurus. Tidak ada jaringan, izin, dependency, atau log koordinat.

## 8. Penyimpangan dari spesifikasi
- Batas potongan 20 km garis lurus. Di kota padat berhenti lebih awal karena jumlah jalannya, tapi 10 km selalu bisa di daerah yang diukur.
- Batas menempel ke jalan bisa lebih dari 60 m (paling jauh 500 m) saat peta diperkecil, karena ujung jari menutup area lebih luas. Dipakai di T31.3.

## 9. Risiko & bug yang diketahui
- Sambungan jalan yang salah tetap mungkin, sekitar 2% di Jakarta (uji T27.0).
- Kadang jalan tidak ketemu walau kedua titik ada di jalan: 1 dari 136 potongan 1 km di Yogyakarta, 1 dari 127 di Jakarta, dan 4 dari 122 potongan 5 km di Jakarta. Jadinya garis lurus dengan pemberitahuan.

## 10. Cara menguji
Belum ada tampilan. `./gradlew :core:test --tests '*LegFinderTest*'`.
