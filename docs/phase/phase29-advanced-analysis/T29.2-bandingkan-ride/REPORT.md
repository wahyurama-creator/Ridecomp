---
Phase: phase29-advanced-analysis
Status: menunggu persetujuan pemilik
Depends on: T29.0 (mockup 9.6–9.8), T29.1a (timeline rute)
Related: T29.1b (daftar pilih ride), T29.3 (selisih live di segmen), BUGS.md
---

# Feature Report — T29.2: Bandingkan dua ride

**Tanggal:** 2026-12-23
**Branch:** `feature/T29.2-compare-rides`
**Status:** Menunggu persetujuan pemilik

## 1. Ringkasan
Dari detail ride, pengendara memilih ride lain di rute yang sama lalu melihat selisihnya: total, sepanjang rute, per km
(atau mil), dan di segmen pribadi yang dilewati keduanya. Tabel bisa menampilkan waktu, kecepatan, atau HR.

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `RideComparison` | Membandingkan bagian rute yang dilewati kedua ride |
| Domain | `RouteTimeline` | Ditambah HR rata-rata di antara dua titik rute |
| Domain | `RideStops` | Waktu berhenti di antara dua saat, untuk segmen |
| Domain | `GetComparableRidesUseCase`, `CompareRidesUseCase` | Ride pembanding dan hasil perbandingan |
| Presentation (`:feature-history`) | `RideComparisonEntry`, `RideComparisonScreen`, `RideComparisonViewModel`, `DeltaChart` | Kartu di detail ride, layar perbandingan, grafik selisih |
| Design system (`:ui-common`) | `RidePickSheet`, `RideDates` | Daftar pilih ride, dipakai bersama ghost |
| App | `AppRoutes.COMPARE_RIDES`, Koin | Navigasi dan wiring |

String tersedia dalam `en` dan `id`. Keputusan baru: D-231, D-232.

## 3. Dependency baru
Tidak ada. Tidak ada izin, tabel, atau migrasi baru.

## 4. Resource & siklus hidup
Tidak ada resource baru. Rekaman dibaca per halaman di dispatcher default dan batal saat layar ditutup. Grafik memakai 200
titik, dan tabel per km memakai daftar lazy.

## 5. Hasil testing
- `./gradlew ktlintCheck detekt lint test koverVerify :app:assembleDebug`: BUILD SUCCESSFUL, exit 0 pada kode final.
- Test baru: `CompareRidesUseCasesTest` (6), `RideComparisonTest` (5), satu di `HistoryViewModelsTest`, satu di
  `AppModulesTest`.
- Emulator API 37 dengan dua ride di rute "Uji Ghost": kartu di detail, daftar pilih, layar perbandingan, mode Waktu dan
  Kecepatan, serta layar 320 dp dengan font 1,3×. Tidak ada crash.
- **Belum dilihat di perangkat:** layar "Belum ada ride pembanding", tabel segmen pribadi, mode HR, satuan mil, tema gelap,
  dan kartu setelah ride pembanding dihapus. Datanya diuji lewat unit test.
- **Belum diukur:** waktu membaca dua ride panjang di HP low-end; build release.
- `/code-review medium` satu ronde: 2 temuan, keduanya diperbaiki. Perbaikannya belum di-review lagi.

## 6. Keamanan
Tidak ada input luar, komponen, jaringan, atau log baru. Poin §D lain: tidak ada perubahan.

## 7. Penyimpangan dari spesifikasi / RULE-EXCEPTION
Dibanding mockup 9.7: kolom ride ini berjudul "Ride ini", bukan tanggal, supaya dua ride di hari yang sama tetap bisa
dibedakan. Tombol HR hanya muncul bila salah satu ride punya data HR.

## 8. Risiko & bug yang diketahui
2 temuan, keduanya diperbaiki: [BUGS.md](BUGS.md). Waktu di daftar pilih ride bisa berbeda beberapa detik dari layar
perbandingan: daftar memakai seluruh rute, sedangkan perbandingan hanya bagian yang dilewati keduanya.
