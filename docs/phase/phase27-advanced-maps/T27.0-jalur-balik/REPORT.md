---
Phase: phase27-advanced-maps
Status: review
Depends on: T27.4
Related: D-46, D-261
---

# Feature Report — T27.0: Jalur balik ke rute

**Tanggal:** 2026-12-24
**Branch:** `feature/T27.0-jalur-balik`
**Status:** Menunggu diterima pemilik

## 1. Ringkasan
Saat pesepeda keluar dari rute yang diikuti, peta menampilkan garis putus-putus lewat jalan yang ada menuju bagian rute di depan. Banner
merah menambahkan "Jalur balik X km, ikuti garis putus-putus". Jalur dihitung di HP dari paket peta offline provinsi yang sudah diunduh,
tanpa internet dan tanpa unduhan baru.

- Arah satu arah dipatuhi, tol dihindari.
- Keluar dari jalur balik lebih dari 40 m memicu hitungan baru, paling sering tiap 3 detik.
- Tanpa paket peta, atau bila jalurnya tidak ketemu, peringatan tampil seperti sebelumnya. Mode hemat baterai tidak menghitung jalur balik.
- Tidak tampil saat mode "Ke start".

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `engine/wayback/*` | Baca petak PMTiles, sambung jalan, cari jalur terpendek |
| Domain (`:core`) | `ObserveWayBackUseCase`, `RoadTileSource` | Menghitung saat keluar rute, menyusutkan garis saat pesepeda maju |
| Platform | `AndroidRoadTileSource` | Membuka paket peta offline |
| UI | `RideScreen`, `RideViewModel`, `RouteMap`, `OfflineMapStyle` | Garis putus-putus, titik temu, teks di banner |
| Test | `RoadTilesTest`, `WayBackFinderTest`, `ObserveWayBackUseCaseTest` | Petak, jalur, dan alur saat ride |

## 3. Dependency baru
Tidak ada.

## 4. Resource & siklus hidup
File paket dibuka saat membaca petak lalu ditutup. Tidak ada GPS, BLE, wakelock, atau service baru.

## 5. Hasil testing
| Pemeriksaan | Hasil |
|---|---|
| `ktlintCheck detekt lint test koverVerify assembleDebug` | Lulus (2026-12-24) |
| Mesin di app dibanding data asli OSM, 500 rute per daerah | Panjang sama (±2%): Gunungkidul 495, Yogyakarta 465, Jakarta 404. Terlalu pendek: 0, 1, 10 |
| Memuat dan menyusun jalan di sekitar pesepeda | 9–39 ms di Mac |
| Ride simulasi keluar rute, tema gelap, mode pesawat | Garis dan jarak tampil, hilang setelah kembali ke rute |
| Ride simulasi keluar rute, tema terang | Garis tidak berkedip setelah [BUGS](BUGS.md) #1 diperbaiki |
| Layar 320 dp, huruf 1,3x | Teks utuh, garis tampil; peta tinggal sedikit dan sebagian garis tertutup tombol "Ke start" |
| "Ke start" saat keluar rute, lalu layar dimatikan dan dinyalakan | Jalur balik disembunyikan, ride tetap berjalan |
| Log | Tidak ada crash atau kebocoran; service berhenti setelah ride disimpan |
| Review | Review agent, 4 temuan: 3 diperbaiki, 1 tidak berlaku ([BUGS](BUGS.md)) |

Belum diuji: HP fisik (waktu hitung di HP lemah dan baterai) dan build release. Perilaku tanpa paket peta dan di mode hemat baterai hanya
diuji lewat unit test.

Batas: di Jakarta pusat 10 dari 500 jalur uji melewati sambungan yang salah, karena petak peta tidak memuat data simpul jalan
([EVALUATION](EVALUATION.md)).

## 6. Keamanan
File peta diperlakukan sebagai input tak tepercaya: ukuran direktori, petak, titik, dan potongan jalan dibatasi, dan kegagalan apa pun
hanya menghilangkan jalur balik. Tidak ada izin, komponen, jaringan, atau data baru.
