---
Phase: phase27-advanced-maps
Status: in-progress
Depends on: T27.2 (sumber data)
Related: D-148, D-252, D-253, D-254, EVALUATION.md
---

# Feature Report — T27.3a: Paket ketinggian dan mesin hitung

**Tanggal:** 2026-12-24
**Branch:** `feature/T27.3-koreksi-tanjakan`
**Status:** Menunggu review pemilik

## 1. Ringkasan
Skrip membuat paket ketinggian per provinsi, dan `:core` bisa membaca paket itu serta menghitung tanjakan sebuah ride dari posisinya. Belum
dipakai app, jadi belum ada yang berubah bagi pengguna.

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `ElevationPack`, `TerrainClimb`, `TerrainConfig` | Baca paket; rata-rata 200 m, ambang 3 m |
| Skrip | `scripts/dem/pack.js` | Membuat `<provinsi>.rcel` dari Copernicus GLO-30 |

## 3. Dependency baru
Tidak ada. Dekompresi memakai `java.util.zip`.

## 4. Resource & siklus hidup
Paling banyak 8 blok di memori (1 MB). `Inflater` ditutup di `finally`. Membuka dan menutup file menjadi bagian T27.3b/c.

## 5. Hasil testing
| Pemeriksaan | Hasil |
|---|---|
| `ktlintCheck detekt lint test koverVerify assembleDebug` | BUILD SUCCESSFUL (3 menit 8 detik) |
| Unit test baru | 13: `ElevationPackTest` (7), `TerrainClimbTest` (6) |
| Paket asli Jawa Tengah dengan ride pemilik (±18 km) | 119 m naik, 119 m turun; acuan file Strava 116 m; skrip uji 119 m |
| Waktu dan data yang dibaca | 7 ms di laptop, 30 KB dari 8,75 MB |
| Titik tinggi | Merapi 2903 m (±2900) |
| Ride di luar paket | Tidak dihitung |
| Review agent | 1 putaran: file yang terpotong bisa membuat crash, diperbaiki dan ada test-nya; catatan kecil lain tidak mengubah hasil |

Tidak diuji: HP, provinsi lain, ride lain.

## 6. Keamanan (checklist §D)
| Poin | Jawaban |
|---|---|
| Input luar | Ya: file paket. Penanda, versi, ukuran, dan panjang blok diperiksa; blok rusak = ketinggian tidak diketahui, bukan crash. SHA-256 diperiksa saat unduh (T27.3b). |
| Lainnya | Tidak berubah |

## 7. Penyimpangan dari spesifikasi / RULE-EXCEPTION
Tidak ada.

## 8. Risiko & bug yang diketahui
- Jembatan panjang terbaca sebagai lembah.
- Tanjakan di celah GPS > 500 m tidak dihitung, supaya perjalanan dengan mobil di tengah ride tidak ikut. Tanjakan di celah seperti itu hilang.
- Setelan dipilih dari satu ride.
