---
Phase: phase31-route-builder
Status: review
Depends on: T31.2, T31.3, T31.4
Related: D-228, D-266, D-268
---

# Feature Report — T31.5: Simpan, bagikan, dan ubah rute

**Tanggal:** 2026-12-25
**Branch:** `feature/T31.5-simpan-rute`
**Status:** Menunggu diterima pemilik

## 1. Ringkasan
Rute buatan sendiri bisa diberi nama lalu disimpan, atau langsung dibagikan sebagai GPX. Rute yang sudah disimpan bisa dibuka lagi titik-titiknya lewat tombol "Ubah rute" dan disimpan di tempat yang sama. Daftar rute sekarang ringkas: bentuk garis, nama, jarak, nanjak, dan asal rute.

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `DrawnRoute`, `SavedPlan`, `legsIn` | Garis dengan ketinggian, dan titik ketukan yang disimpan bersamanya. |
| Domain (`:core`) | `SaveDrawnRouteUseCase`, `GetEditableRouteUseCase`, `ShareDrawnRouteUseCase` | Simpan, buka lagi, bagikan. `GpxWriter` bisa menulis rute tanpa waktu. |
| Data | Room v18, `RoutePlanJson`, `RouteDao.replaceWithChildren` | Kolom `routes.plan_json`, boleh kosong. Mengganti rute dalam satu transaksi. |
| Presentation (`:feature-routes`) | `SaveRoutePage`, `RoutePlannerViewModel` | Halaman simpan dan mode ubah. |
| Presentation (`:feature-routes`) | `RoutesScreen`, `RouteDetailScreen` | Baris ringkas. Tombol "Ubah rute" dan tautan "Buka peta interaktif" di detail. |

## 3. Dependency baru
Tidak ada.

## 4. Resource & siklus hidup
| Resource | Diakuisisi | Dilepas | Diverifikasi dengan |
|---|---|---|---|
| MapView di halaman simpan | Halaman dibuka | Halaman ditutup; peta pembuat rute dilepas dulu | Emulator, bolak-balik antarhalaman |
| File `exports/RideComp_route.gpx` | Bagikan ditekan | Ditimpa saat berbagi berikutnya, jadi paling banyak satu | Emulator |

## 5. Checklist kode
Data immutable, teks di `strings.xml` dua bahasa, angka di `PlannerConfig` atau konstanta file.

## 6. Hasil testing
`./gradlew ktlintCheck detekt lint test koverVerify assembleDebug`: lulus. `RideCompMigrationTest` di emulator: 16 lulus, termasuk v17 ke v18. Data emulator yang sudah ada juga terbuka setelah migrasi.

| Kasus | Bukti |
|---|---|
| 29, 30 | Unit test: rute yang tidak diubah tertutup tanpa pertanyaan, perubahan kembali setelah aplikasi dimatikan Android. Emulator: "Buang perubahan?" muncul. |
| 31 | Unit test: menunggu hitungan selesai, ketukan ganda menyimpan sekali. |
| 32 | Peringatan di halaman simpan. Belum dilihat di emulator. |
| 33 | Unit test dan emulator: nama kosong jadi "Rute 2,69 km", `<` dan `&` kembali utuh. |
| 34 | Unit test: gagal menyimpan memberi pesan, rute tetap di layar. |
| 35 | Unit test: garis lama tetap tanpa paket peta. Emulator: hapus titik dan tutup putaran lalu simpan, daftar dan detail ikut berubah. |
| 36 | Unit test. Emulator: rute hasil import tidak punya tombol ubah. |
| 37, 38 | Layar pembuat rute tertutup saat merekam (T31.3), jadi rute juga tidak bisa diubah. |
| 39 | Unit test dan emulator: GPX di-import lagi, jaraknya sama 2,69 km. |
| 40 | Lewat migrasi database. Pemulihan backup lama belum dicoba langsung. |
| 44, 45, 46 | 44 di emulator. 45 dan 46 dari kode, belum dilihat di emulator. |
| 47 | Tidak ada gambar peta per baris, garisnya paling banyak 100 titik. Belum dicoba dengan ratusan rute. |

Layar 320 dp dengan huruf 1,3× dan landscape juga dilihat.

## 7. Keamanan
Titik ketukan dari database (bisa berasal dari backup) divalidasi. Yang rusak membuat rute tidak bisa diubah, tetapi tetap bisa dipakai. File GPX dibagikan lewat FileProvider yang sudah ada, dengan nama buatan aplikasi. Tidak ada koordinat di log.

## 8. Penyimpangan dari spesifikasi
- Rute yang diubah membuat waktu ride lama di rute itu dihitung ulang, karena garisnya sudah lain (D-268).
- Peta interaktif sebelumnya dibuka dari gambar peta di daftar. Gambarnya dihapus, jadi tautannya pindah ke detail rute.
- Tombol bagikan hanya ada di halaman simpan. Untuk rute tersimpan: Ubah rute, Simpan, Bagikan GPX.

## 9. Risiko & bug yang diketahui
Lihat [BUGS.md](BUGS.md). Total nanjak GPX yang di-import lagi bisa beda sedikit (16 m dan 18 m di uji ini), karena import menghitungnya sendiri dari ketinggian yang dibulatkan.

## 10. Cara menguji
Tab Rute → Buat rute → pasang titik → Simpan → isi nama → Simpan rute. Dari detail: Ubah rute.
