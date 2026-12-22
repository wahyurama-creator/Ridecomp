---
Phase: phase23-structured-workout
Status: done
Depends on: T23.2b (daftar & editor workout), T23.3a (mesin workout live)
Related: T23.4 (hasil vs rencana), BUGS.md
---

# Feature Report — T23.3b: Panduan workout di layar ride

**Tanggal:** 2026-12-23
**Branch:** `feature/T23.3b-workout-live-ui`
**Status:** Diterima pemilik 2026-12-23

## 1. Ringkasan
Workout kini bisa dijalankan dari aplikasi: tombol **"Mulai ride dengan workout ini"** ada di editor dan kartu saran coach,
dan workout bisa dipilih di layar "Siap berangkat?" (boleh bersama rute). Saat ride, halaman pertama menampilkan step yang
berjalan, sisanya, target (di bawah/pas/di atas), dan step berikutnya. Tombol LAP menjadi **LEWATI STEP** sampai workout selesai.

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `ResolveRideStartUseCase` | Profil dari sepeda terpilih; rute yang sudah dihapus diabaikan |
| Domain | `PrepareWorkoutUseCase` | Template disalin ke "Workout saya"; salinan yang identik dipakai ulang |
| Ride (`:feature-ride`) | `WorkoutGuidance.kt`, `WorkoutLabels.kt` (baru), `RideScreen`, `RideControlBar`, `PreRideViewModel`, `PreRideScreen` | Halaman workout, strip, banner, pemilih workout |
| Latihan (`:feature-training`) | `WorkoutsViewModel`, `WorkoutEditorViewModel`, UI-nya | Tombol mulai; editor menyimpan perubahan dulu |
| Design system (`:ui-common`) | `DataGrid.minRowHeight`, `DataFieldDefaults.minHeight`, `AlertSeverity.ACCENT`, `TagTone.OK/INFO`, dimens workout | – |
| Platform (`:platform`) | `RecordingService` | Memakai `ResolveRideStartUseCase` saat mulai |
| App | `RideCompNavHost` | Workout ikut saat rider pindah memilih rute |

## 3. Dependency baru
Tidak ada. Tidak ada izin baru.

## 4. Resource & siklus hidup
Tidak ada resource baru. Halaman membaca `LiveRide` yang sudah ada (≤ 1 Hz). Pilihan workout disimpan di saved state,
bukan objek global.

## 5. Checklist kode
UI tanpa logika domain, tanpa `!!`, tanpa `@Suppress` baru, konstanta di token/konstanta bernama, teks `id` + `en`, preview ada.

## 6. Hasil testing
- `./gradlew ktlintCheck detekt lint test koverVerify :app:assembleDebug` → BUILD SUCCESSFUL pada kode final.
- Test baru: `WorkoutLabelsTest`; tambahan di `WorkoutLibraryUseCasesTest`, `WorkoutViewModelsTest`, `RideViewModelsTest`,
  `AppModulesTest`.
- **Emulator** (AVD, GPS simulasi, build debug):
  - Mulai dari pra-ride, tab Latihan, editor, dan template (dua kali → tetap satu salinan).
  - Workout + rute: tetap terpilih setelah batal dan memilih lagi; hilang setelah pindah tab; pilihan (dan "tanpa workout")
    bertahan setelah proses dimatikan.
  - Halaman workout, target pas/di bawah, banner "Sebentar lagi", strip, step jarak, lewati step, workout selesai → LAP kembali.
  - 320×569 dp: halaman utama tampil utuh tanpa banner (4 baris) dan dengan banner (baris terakhir mengalah).
  - Layar 427×952, 360×760, 360×720, dan 320×569 dp; tema terang dan gelap; bahasa Indonesia.
- `/code-review medium` empat ronde (8 + 4 + 4 + 6 temuan): semua diperbaiki kecuali 1 wontfix dan 1 batasan.
- **Belum diuji:** tombol di kartu saran coach (emulator tidak punya data beban latihan; hanya unit test ViewModel), sensor
  HR/power sungguhan, HP fisik, build release, tampilan bahasa Inggris, TalkBack.

## 7. Keamanan
Tidak ada input luar, komponen ter-export, jaringan, atau log lokasi baru. Id workout lewat navigasi internal; id tak dikenal =
ride tanpa workout. Poin §D lain: tidak ada perubahan.

## 8. Penyimpangan dari spesifikasi / RULE-EXCEPTION
Tidak ada RULE-EXCEPTION. Beda dari mockup 8.4 tercatat di D-214.

## 9. Risiko & bug yang diketahui
20 temuan diperbaiki (termasuk 2 masalah lama), 1 wontfix, 1 batasan terbuka: [BUGS.md](BUGS.md).

## 10. Cara menguji (untuk pemilik proyek)
1. Latihan → Workout → buka satu workout → **Mulai ride dengan workout ini** → MULAI.
2. Lihat hitung mundur step dan target; geser ke halaman lain, strip step tetap di atas.
3. Tekan **LEWATI STEP** sampai habis: muncul "✓ Workout selesai", rekaman lanjut, tombol LAP kembali.
4. Di "Siap berangkat?", pilih workout lalu pilih rute: keduanya harus terpasang.
