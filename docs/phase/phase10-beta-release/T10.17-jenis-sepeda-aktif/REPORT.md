---
Phase: phase10-beta-release
Status: done
Depends on: T10.16
Related: D-269, T16.7
---

# Feature Report — T10.17: Jenis sepeda aktif untuk Latihan

**Tanggal:** 2026-12-25
**Branch:** `feature/T10.17-jenis-sepeda-aktif`
**Status:** Diterima pemilik 2026-12-25

## 1. Ringkasan
Latihan, Beranda, dan pengingat harian mengikuti jenis sepeda yang sedang dipilih. Sebelumnya jenisnya tetap dari onboarding (T10.16 BUGS #8). Jenis yang belum punya tujuan latihan memakai tujuan yang terakhir diatur (D-269, pilihan pemilik).

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `ObserveProfileChoiceUseCase` | Jenis diambil dari sepeda terpilih. `SelectActivityProfileUseCase` dihapus karena tidak dipakai lagi. |
| Domain (`:core`) | `GetTrainingReminderContentUseCase`, `SetOnboardingGoalUseCase` | Memakai pilihan yang sama. |
| Data | `TrainingGoalDao.observe` | Tujuan jenis itu sendiri, kalau tidak ada yang terakhir diatur. |
| Presentation (`:feature-ride`) | `HomeViewModel` | Membuat rencana hari ini kalau belum ada. |

## 3. Dependency baru
Tidak ada.

## 4. Resource & siklus hidup
Tidak ada resource baru.

## 5. Checklist kode
Mengikuti pola yang ada. Skema database tidak berubah.

## 6. Hasil testing
`./gradlew ktlintCheck detekt lint test koverVerify assembleDebug :app:assembleRelease`: lulus. Tes baru atau diperbarui untuk pilihan jenis, tujuan pengganti, Beranda, dan onboarding.

Emulator: tambah sepeda MTB, target harian tetap ada dengan tujuan Road. MTB diberi tujuan sendiri, lalu kembali ke Road: tujuan Road tidak berubah. Pengingat harian belum dicoba langsung.

## 7. Keamanan
Tidak ada izin, komponen, atau akses jaringan baru.

## 8. Penyimpangan dari spesifikasi
Tidak ada.

## 9. Risiko & bug yang diketahui
Menit latihan hari ini tetap dihitung per jenis sepeda. Ride pagi dengan MTB tidak mengisi target Road.

## 10. Cara menguji
Setelan → Sepeda saya → pilih sepeda jenis lain → lihat Beranda dan Latihan.
