---
Phase: phase29-advanced-analysis
Status: menunggu persetujuan pemilik
Depends on: T29.0 (mockup 9.1–9.5, 9.9, 9.10), T29.1a (mesin ghost)
Related: T29.2 (bandingkan ride), BUGS.md
---

# Feature Report — T29.1b: UI ghost

**Tanggal:** 2026-12-23
**Branch:** `feature/T29.1b-ghost-ui`
**Status:** Menunggu persetujuan pemilik

## 1. Ringkasan
Pengendara bisa melawan ride lamanya di rute yang sama. Pilihannya ada di layar pra-ride, hasilnya di halaman ghost, strip
di halaman lain, dan penanda di peta. Rute tanpa riwayat tidak menampilkan apa pun soal ghost (D-225).

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `pointAt` di `RouteModels.kt` | Titik pada jarak tertentu di rute, untuk penanda ghost |
| Presentation (`:feature-ride`) | `PreRideViewModel`, `GhostPicker.kt` | Kartu "Lawan ghost" dan daftar "Pilih ghost"; pilihan bertahan saat proses dimatikan |
| Presentation | `GhostGuidance.kt`, `GhostView.kt`, `RideScreen` | Halaman ghost, strip, label peta |
| Presentation | `BreadcrumbMap` | Penanda ghost; gambar tidak lagi keluar dari area peta |
| Design system (`:ui-common`) | `RouteMap`, `OfflineMapStyle`, `ic_ghost`, token | Penanda ghost di peta MapLibre |

String tersedia dalam `en` dan `id`. Keputusan baru: D-229, D-230.

## 3. Dependency baru
Tidak ada. Tidak ada izin baru.

## 4. Resource & siklus hidup
Tidak ada resource baru. Daftar ghost dihitung di dispatcher default dan batal saat rute diganti atau layar ditutup.
Tampilan ikut `LiveRide` (1 Hz), tanpa animasi.

## 5. Hasil testing
- `./gradlew ktlintCheck detekt lint test koverVerify :app:assembleDebug`: BUILD SUCCESSFUL, exit 0 pada kode final.
- Test baru: `PreRideGhostTest` (2), `GhostViewTest` (3), tambahan di `RiddenUntilTest`.
- Emulator API 37, GPS disimulasikan di rute 1,2 km:
  - rute tanpa riwayat: tidak ada pilihan ghost; dengan riwayat: kartu, daftar, dan ganti ghost berfungsi;
  - di depan, sejajar, di belakang, keluar rute lalu kembali, dan hasil akhir di ujung rute;
  - penanda dan label di peta MapLibre dan di peta sederhana (hemat baterai);
  - app dimatikan paksa: rekaman pulih melawan ghost yang sama;
  - bersama workout: workout halaman pertama, ghost kedua, dua strip di peta;
  - layar 360×640 dp dan 320×569 dp.
- LeakCanary: tidak ada kebocoran dilaporkan. StrictMode: 3 `DiskReadViolation` dari `MapEngine.kt:34`, kode lama yang tidak
  diubah task ini.
- **Belum diuji:** lama pembacaan ghost dari ride panjang di HP low-end; build release; font besar; tema gelap di perangkat;
  halaman ghost yang datang tepat saat pengendara sedang mengusap; label yang disembunyikan di peta pendek.
- `/code-review medium` satu ronde: 4 temuan, semuanya diperbaiki. Perbaikannya belum di-review lagi.

## 6. Keamanan
Tidak ada input luar, komponen, jaringan, atau log baru. Poin §D lain: tidak ada perubahan.

## 7. Penyimpangan dari spesifikasi / RULE-EXCEPTION
Tidak ada.

## 8. Risiko & bug yang diketahui
7 temuan, semuanya diperbaiki: [BUGS.md](BUGS.md).
