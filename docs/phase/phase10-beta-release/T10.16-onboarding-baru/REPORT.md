---
Phase: phase10-beta-release
Status: in-progress
Depends on: T10.12
Related: T16.12, T27.6
---

# Feature Report — T10.16: Onboarding baru (tur dan penyiapan bergambar)

**Tanggal:** 2026-12-25
**Branch:** `feature/T10.16-onboarding-baru`
**Status:** Menunggu review pemilik

## 1. Ringkasan
Pembuka diganti tur 3 layar beranimasi: navigasi, latihan, hasil gowes. Bahasa dipilih dari tombol di layar pembuka. Setelah itu ada 5 langkah bergambar: izin, tentang kamu, sepeda, tujuan latihan, siap. Gambar ikut berubah saat pilihan diganti: angka berat bergulir, sepeda berubah bentuk sesuai jenisnya, batang jadwal naik turun sesuai tujuan. Hanya muncul di pemasangan baru.

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `SampleWeek`, `SetOnboardingGoalUseCase`, `ActivityKind.defaultWheelMm` | Contoh minggu dihitung mesin latihan yang asli. Tujuan disimpan untuk jenis sepeda yang baru dipilih. Ban bawaan per jenis sepeda. |
| Data / Platform | - | Tidak berubah, skema tetap v17. |
| Presentation | `Onboarding*.kt` (`:feature-settings`), `OnboardingBikeStep`, `BikeArt` (`:feature-ride`), `SetupStep`, `ArtBox`, `FutureDatePicker` (`:ui-common`) | Semua gambar digambar dengan Compose Canvas. |
| Navigasi (`:app`) | `RideCompNavHost`, `RideCompApp` | Langkah terakhir membuka Peta dan Sensor. Bilah bawah disembunyikan sampai onboarding selesai. |

## 3. Dependency baru
Tidak ada.

## 4. Resource & siklus hidup
| Resource | Diakuisisi | Dilepas | Diverifikasi dengan |
|---|---|---|---|
| Tes GPS | Saat langkah terakhir tampil | `WhileSubscribed` 5 detik setelah ditinggal | Kode yang sama dengan sebelumnya |

Animasi berjalan sekali lalu berhenti. Tidak ada animasi berulang.

## 5. Checklist kode
Tidak ada `!!`, teks di `strings.xml` (Inggris dan Indonesia), logika di use case dan ViewModel, target sentuh minimal 56 dp, gambar punya deskripsi untuk TalkBack.

## 6. Hasil testing
- Unit test baru: `OnboardingViewModelTest` (8), `SampleWeekTest` (1).
- `./gradlew ktlintCheck detekt lint test koverVerify assembleDebug`: lulus.
- Emulator Android (data dicadangkan lalu dikembalikan): alur lengkap Indonesia dan Inggris, lewati, kembali, izin ditolak permanen, enam jenis sepeda, empat tujuan, ganti bahasa, layar 320 dp dengan huruf 1,3x, animasi sistem mati.
- Belum diuji: HP asli, build release, TalkBack, Android 8 sampai 12, tema terang (pemasangan baru selalu mulai dari tema gelap).

## 7. Keamanan
Tidak ada izin, komponen ter-export, akses jaringan, atau dependency baru. Halaman setelan aplikasi dibuka lewat intent sistem dengan nama paket sendiri. Gitleaks dijalankan sebelum push.

## 8. Penyimpangan dari spesifikasi
FTP dan detak jantung maksimum tidak lagi ditanya saat onboarding, tetap ada di Setelan (D-265).

## 9. Risiko & bug yang diketahui
Lihat [BUGS.md](BUGS.md).

## 10. Cara menguji
1. Pasang di HP yang belum pernah memakai RideComp, atau hapus data aplikasinya (riwayat ride ikut terhapus, cadangkan dulu).
2. Geser ketiga layar tur, lalu ikuti lima langkahnya.
3. Ganti jenis sepeda dan tujuan, perhatikan gambarnya.
