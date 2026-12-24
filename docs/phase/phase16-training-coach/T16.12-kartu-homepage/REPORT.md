---
Phase: phase16-training-coach
Status: done
Depends on: T16.7
Related: T16.3, T27.4, D-262, D-263
---

# Feature Report — T16.12: Kartu latihan dan peta di homepage

**Tanggal:** 2026-12-24
**Branch:** `feature/T16.12-kartu-latihan-homepage`
**Status:** Diterima pemilik 2026-12-24 ([mockup](https://claude.ai/artifact/3JRLnEeNptqeQWmeAPTWWQ))

## 1. Ringkasan
- **Latihan hari ini** jadi lingkaran yang terisi sesuai menit ride hari ini, lalu centang saat target tercapai. Warna dan ikon mengikuti
  jenis latihan. Seluruh kartu membuka tab Latihan.
- **Kartu peta** jadi strip tipis "Unduh peta offline" yang membuka Setelan → Peta. Provinsi dipilih dan diunduh di sana. Strip hilang
  selama unduhan berjalan, setelah peta terpasang, atau setelah ditutup.
- Rencana hari ini tidak lagi dihitung ulang setelah ada ride hari ini (D-262).

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `GenerateDailyPlanUseCase` | Melewati hari ini bila sudah ada ride |
| Domain (`:core`) | `ObserveMapRegionOfferUseCase` | Tidak menawarkan saat unduhan berjalan |
| UI (`:ui-common`) | `ProgressRing`, `ic_rest`, `ic_interval` | Komponen baru |
| UI (`:feature-ride`) | `TrainingTodayCard`, `TrainingTarget`, `HomeScreen`, `HomeViewModel` | Kartu, strip, dan pembaruan data setelah ride |
| Test | `TrainingTargetTest`, `GenerateDailyPlanUseCaseTest`, `HomeViewModelTest`, `MapPackUseCasesTest` | |

## 3. Dependency baru
Tidak ada.

## 4. Resource & siklus hidup
Tidak ada resource baru.

## 5. Hasil testing
| Pemeriksaan | Hasil |
|---|---|
| `ktlintCheck detekt lint test koverVerify assembleDebug` | Lulus (2026-12-24) |
| Ride simulasi 1:44 di emulator | Lingkaran terisi, "Sudah 1 dari 10 menit", rencana hari ini tetap |
| Target tercapai, tempo, interval, istirahat (data emulator diubah sementara) | Sesuai mockup, tema gelap dan terang |
| Layar 320 dp, huruf 1,3x | Teks utuh setelah [BUGS](BUGS.md) #3 diperbaiki |
| Strip peta | Membuka halaman Peta; kembali ke homepage dengan tombol kembali |
| Review | Review agent, 2 temuan sedang, keduanya dicatat tanpa perubahan kode ([BUGS](BUGS.md) #4, #5) |

Belum diuji: HP fisik, build release, strip saat ada pembaruan peta (hanya lewat kode).

## 6. Keamanan
Tidak ada input, izin, komponen, jaringan, atau data baru.
