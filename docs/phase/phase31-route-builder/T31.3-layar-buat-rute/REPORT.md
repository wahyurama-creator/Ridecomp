---
Phase: phase31-route-builder
Status: review
Depends on: T31.2
Related: D-266
---

# Feature Report — T31.3: Layar Buat rute

**Tanggal:** 2026-12-25
**Branch:** `feature/T31.3-layar-buat-rute`
**Status:** Menunggu diterima pemilik

## 1. Ringkasan
Tab Rute punya tombol "Buat rute". Di layarnya, ketukan di peta menambah titik dan garisnya mengikuti jalan dari peta provinsi yang sudah diunduh. Titik bisa dipilih, digeser, disisipkan, dihapus, dan diurungkan. Rute belum bisa disimpan (T31.5) dan belum ada grafik tanjakan (T31.4).

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `usecase/RoutePlannerUseCases` | Tempat peta dibuka dan pencarian posisi (maksimal 30 detik). |
| Design system (`:ui-common`) | `RoutePlannerMap`, `PointDrag`, `PlannerPins` | Peta dengan titik bernomor, garis, dan geser titik. |
| Presentation (`:feature-routes`) | `RoutePlannerViewModel`, `RoutePlannerScreen`, `RoutePlannerPanels` | Layar, lembar titik, sisip, daftar titik, dan peta belum diunduh. |
| Presentation (`:feature-routes`) | `RoutesScreen`, `RoutesViewModel` | Tombol "Buat rute", mati saat merekam. |
| `:app` | `RideCompNavHost`, `UseCaseModule` | Rute navigasi dan DI. |

## 3. Dependency baru
Tidak ada.

## 4. Resource & siklus hidup
| Resource | Diakuisisi | Dilepas | Diverifikasi dengan |
|---|---|---|---|
| MapView | Layar terbuka | Layar ditutup | Pola sama dengan `RouteMap`. Tidak diukur khusus dengan LeakCanary |
| GPS | Tombol posisi saya | Posisi didapat, 30 detik, atau layar ditinggal | Unit test kasus 42, `dumpsys location` |
| Jaringan jalan di memori | Pencarian garis | Bersama ViewModel | Kode |

Tabel di `docs/core/09-RELIABILITY-RULES.md` §1 diperbarui.

## 5. Checklist kode
Layar stateless, teks di `strings.xml` dua bahasa, angka di `PlannerConfig` atau konstanta file.

## 6. Hasil testing
`./gradlew ktlintCheck detekt lint test koverVerify assembleDebug`: lulus. Tes baru: `RoutePlannerViewModelTest` (14), `PlannerDrawingTest` (2), `GetPlannerStartUseCaseTest` (1), dan kasus 38 di `RoutesViewModelsTest`.

Dicoba di emulator dengan peta DI Yogyakarta:

| Kasus | Hasil |
|---|---|
| 13, 14 | Saat digeser tampil garis lurus sementara. Geseran yang dibatalkan sistem mengembalikan titik. |
| 15, 17, 20, 21 | Sisip, balik ke awal, urungkan, dan hapus semua sesuai. |
| 22 | Sepulang dari unduhan, garis lurus berubah mengikuti jalan dan peta tetap di tempatnya. |
| 23 | Mode pesawat dengan cache peta: tombol garis lurus tetap ada karena petanya terlihat. Dengan cache kosong belum dicoba. |
| 29 | Ditanya dulu sebelum rute dibuang. |
| 30 | Aplikasi dimatikan Android dan layar diputar: titik, garis, dan posisi peta kembali. |
| 38 | Tombol mati selama merekam, dengan keterangan. Ride yang dimulai dari widget saat layar terbuka menyembunyikan peta. |
| 42, 43 | GPS lepas setelah posisi didapat. Tanpa izin, izin diminta dan titik tetap bisa dipasang. |
| 320 dp, huruf 1,3× | Semua tombol terjangkau. |

Belum diuji: HP RAM kecil sungguhan, TalkBack, geseran yang batal karena jari kedua.

## 7. Keamanan
Tidak ada izin baru, komponen exported, atau alamat jaringan baru. Titik disimpan sementara di `SavedStateHandle` (memori sistem milik aplikasi), dan koordinat tidak ditulis ke log.

## 8. Penyimpangan dari spesifikasi
- Hanya titik yang sedang dipilih yang bisa digeser, supaya menggeser peta tidak ikut memindahkan titik.
- Tombol "Batal" di lembar titik diganti "Selesai" dan urungkan, karena geseran langsung berlaku saat jari dilepas. Di layar 320 dp, urungkan hanya ada di panel utama dan daftar titik.
- Mengetuk tanah saat ada titik terpilih hanya melepas pilihan.
- Tombol unduh peta juga muncul di panel utama selama ada garis lurus karena peta belum diunduh.
- Pengguna TalkBack tidak bisa memasang titik di peta, hanya mengubahnya lewat daftar.

## 9. Risiko & bug yang diketahui
Lihat [BUGS.md](BUGS.md).

## 10. Cara menguji
Tab Rute → Buat rute → Unduh peta provinsi → kembali → ketuk beberapa jalan. Ketuk titik untuk menggeser atau menghapus, ketuk garis untuk menyisipkan.
