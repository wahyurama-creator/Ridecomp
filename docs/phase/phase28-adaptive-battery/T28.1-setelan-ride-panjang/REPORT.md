---
Phase: phase28-adaptive-battery
Status: done
Depends on: T28.0 (mesin jeda GPS)
Related: T28.2 (uji baterai nyata), BUGS.md
---

# Feature Report — T28.1: Setelan ride panjang dan indikator

**Tanggal:** 2026-12-24
**Branch:** `feature/T28.1-long-ride-setting`
**Status:** Di-merge atas delegasi pemilik 2026-12-24, belum dicek pemilik

## 1. Ringkasan
Di Setelan → Layar & baterai ada pilihan **Ride panjang**: Mati (default), 6, 10, 16, atau 24 jam. Bila GPS dijarangkan saat
ride, banner muncul 15 detik dan jedanya tetap terlihat di bar status, misalnya "3 dtk · 75%".

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Presentation (`:feature-settings`) | `RideSettingsScreen`, `RideSettingsViewModel` | Pilihan lama ride dan penjelasannya |
| Presentation (`:feature-ride`) | `RideComponents` | `GpsIntervalBanner` dan label di bar status |

Memakai komponen yang sudah ada (`ChoiceChips`, `AlertBanner`, `RideStatusStrip`). Teks tersedia dalam bahasa Indonesia dan
Inggris.

## 3. Dependency baru
Tidak ada.

## 4. Resource & siklus hidup
Tidak ada resource baru.

## 5. Hasil testing
- `./gradlew ktlintCheck detekt lint test koverVerify :app:assembleDebug`: BUILD SUCCESSFUL, exit 0 pada kode final.
- Test: `SettingsViewModelsTest` (pilihan tersimpan).
- Emulator API 37 dengan baterai disimulasikan: @@EMU@@
- **Belum diuji:** bar status 320 dp dengan semua sensor tersambung (emulator tidak punya sensor BLE), HP fisik, build release.
- `/code-review medium`: 4 temuan, semuanya teks dan sudah diperbaiki ([BUGS.md](BUGS.md)). Perbaikannya hanya mengubah
  `strings.xml` dan tidak direview ulang.

## 6. Keamanan
Tidak ada input luar, komponen, izin, atau jaringan baru.

## 7. Penyimpangan dari spesifikasi / RULE-EXCEPTION
Tidak ada.

## 8. Risiko & bug yang diketahui
Lihat T28.0 §8. Setelan yang diubah saat ride berjalan baru berlaku di ride berikutnya.
