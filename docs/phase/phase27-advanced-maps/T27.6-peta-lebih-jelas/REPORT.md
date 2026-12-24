---
Phase: phase27-advanced-maps
Status: in-progress
Depends on: T27.4
Related: D-64, D-90, D-259
---

# Feature Report — T27.6: Jalan kecil dan bangunan di peta lebih jelas

**Tanggal:** 2026-12-24
**Branch:** `feature/T27.6-peta-lebih-jelas`
**Status:** Menunggu diterima pemilik

## 1. Ringkasan
Gang dan bangunan sekarang terlihat di tema gelap dan terang. Jalan melebar saat peta diperbesar. Berlaku untuk peta online dan offline
di semua layar peta, tanpa mengunduh ulang paket.

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Warna (`:ui-common`) | `MapColors`, `Palette` | Nilai dari [PLAN](PLAN.md), ditambah garis tepi bangunan dan jalan |
| Gaya peta (`:ui-common`) | `OfflineMapStyle` | Lebar jalan mengikuti zoom, garis tepi jalan (tema terang), garis tepi rute dan jejak ride |
| UI | `HistoryScreen`, `RoutesScreen` | Sketsa jalur saat offline (BUGS #4) |
| Test | `ThemeContrastTest` | Kontras gang dan bangunan minimal 1,5:1 di kedua tema |

Tambahan di luar rencana, supaya jalur tetap menonjol di atas jalan yang lebih terang:
- Rute, jejak ride, dan garis kecepatan diberi garis tepi.
- Garis "Peta semua ride" dari 3 px / 35% menjadi 5 px / 60%.
- Bangunan 3D sedikit lebih gelap di tema gelap.
- Di zoom 10 jalan kecil 0,5 px dan jalan besar 1,5 px.

## 3. Dependency baru
Tidak ada.

## 4. Resource & siklus hidup
Tidak ada GPS, BLE, wakelock, service, atau file baru.

## 5. Hasil testing
| Pemeriksaan | Hasil |
|---|---|
| `ktlintCheck detekt lint test koverVerify assembleDebug` | Lulus (2026-12-24) |
| Ride simulasi di kota, tema gelap dan terang | Gang, bangunan, dan jejak ride jelas |
| Peta aktivitas 2D dan 3D, Peta semua ride, gambar di Riwayat | Sesuai setelah perbaikan di [BUGS.md](BUGS.md) |
| Peta offline (mode pesawat, paket DI Yogyakarta) | Gaya sama dengan online |
| Zoom jauh | Jalan kecil dan bangunan menghilang, hanya jalan besar |
| Menggeser peta aktivitas, versi lama dan baru, 2 kali | Sekitar 61 fps, 0 frame hilang di keduanya; CPU naik sekitar 7% (277 menjadi 296) |
| Log | Tidak ada crash |
| Review | Review agent, tidak ada temuan |

Belum diuji: HP fisik (terutama HP lemah), build release, garis rute yang sedang diikuti saat ride, peta di kartu bagikan (memakai gaya dan pembuat gambar yang sama dengan Riwayat).

## 6. Keamanan
Tidak ada input, izin, komponen, jaringan, atau data baru.
