---
Phase: phase22-post-ride
Status: review
Depends on: T22.3
Related: D-264
---

# Feature Report — T22.5: Redesign Year in Ride

**Tanggal:** 2026-12-24
**Branch:** `feature/T22.5-redesign-year-in-ride`
**Status:** Menunggu diterima pemilik ([mockup A](https://claude.ai/artifact/4Q9EkY3sUbjC8wHpew78w3))

## 1. Ringkasan
- Total jarak besar di atas, lalu grafik batang 12 bulan dengan bulan terbaik berwarna aksen, tanjakan, rekor pribadi, dan ride terpanjang.
- Pemilih tahun pindah ke baris judul. Panah tahun berikutnya mati di tahun berjalan.
- Gambar yang dibagikan memakai tampilan yang sama, ukurannya sama di semua HP.
- Bug lama yang ikut diperbaiki: lihat [BUGS](BUGS.md).

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `YearSummary.months`, `GetYearSummaryUseCase`, `UnitFormatter` | Jarak per bulan, format angka total |
| UI (`:feature-history`) | `YearInRideScreen`, `YearRecap`, `YearInRideViewModel` | Halaman, grafik, gambar berbagi |
| Test | `GetYearSummaryUseCaseTest`, `UnitFormatterTest`, `YearInRideViewModelTest` | |

## 3. Dependency baru
Tidak ada.

## 4. Resource & siklus hidup
Tidak ada resource baru.

## 5. Hasil testing
| Pemeriksaan | Hasil |
|---|---|
| `ktlintCheck detekt lint test koverVerify assembleDebug` | Lulus (2026-12-24) |
| Emulator, 58 ride buatan | Halaman sesuai mockup, tema gelap dan terang |
| Gambar berbagi | PNG 1080 x 1080 dengan latar, lembar berbagi terbuka |
| Tahun tanpa ride, 1 ride 0 km | Pesan sesuai tahunnya; grafik disembunyikan bila jarak 0 |
| Layar 320 dp, huruf 1,3x | Teks utuh, halaman bisa digulir sampai tombol Bagikan |

Belum diuji: HP fisik, build release, pesan gagal berbagi. Tidak ada review agent.

## 6. Keamanan
Tidak ada input, izin, komponen, jaringan, atau data baru.
