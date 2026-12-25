---
Phase: phase23-structured-workout
Status: done
Depends on: T23.0 (mockup, D-191–D-194)
Related: T23.2 (Room + editor), T23.3a/T23.3b (eksekusi live), T23.4 (hasil vs rencana)
---

# Feature Report — T23.1: Model data workout terstruktur (`:core`)

**Tanggal:** 2026-12-22
**Branch:** `feature/T23.1-model-workout`
**Status:** Diterima pemilik 2026-12-22, merge ke `main`

## 1. Ringkasan
Model domain murni Kotlin untuk workout terstruktur: step (jenis, berakhir by waktu/jarak, target
bebas HR/power/kecepatan/cadence/tanpa), blok "Ulangi N×" satu level, validasi, konversi zona → rentang
absolut, dan 3 template bawaan. Belum ada Room, UI, atau eksekusi live (keputusan pemilik opsi A:
Room masuk T23.2).

## 2. Perubahan per lapisan
- **Domain (`:core`)**
  - `model/Workouts.kt`: `Workout`, `WorkoutItem` (`Single`/`Repeat`), `WorkoutStep`, `StepKind`, `StepEnd`
    (`Time`/`Distance`), `StepTarget` (`None`/`HeartRate`/`Power`/`Speed`/`Cadence`), `FlatStep`,
    `WorkoutTotals`, `WorkoutIssue`, `BuiltInWorkout`.
  - `usecase/WorkoutUseCases.kt`: `FlattenWorkoutUseCase`, `workoutTotals()`, `ValidateWorkoutUseCase`,
    `ResolveZoneTargetUseCase` (batas zona sama dengan `Zones.heartRate` / `PowerZoneBounds`).
  - `usecase/BuiltInWorkouts.kt`: 4×4 menit Z4 HR (0:55, 10 step), Sweet spot 3×10 (88–94 % FTP, 1:05,
    8 step), Cadence drill 6×1 (100–110 rpm, 0:40, 14 step). Target yang butuh HRmax/FTP yang tidak ada
    jadi `StepTarget.None`, bukan tebakan.
  - `repository/WorkoutRepository.kt`: interface saja (impl di T23.2).
  - `config/WorkoutConfig.kt`: `WorkoutConfig` (batas) + `BuiltInWorkoutConfig` (durasi/target template).
- **Data / platform / presentation:** tidak ada perubahan.

## 3. Dependency baru
Tidak ada.

## 4. Resource & siklus hidup
Tidak ada resource berat (logika murni).

## 5. Checklist kode
Tanpa `!!`, tanpa magic number (semua di config), `when` exhaustive tanpa `else`, data class immutable,
tanpa `android.*` di `:core`.

## 6. Hasil testing
`WorkoutUseCasesTest` (9 test): flatten + label ronde, total waktu/jarak, validasi semua kasus tolak
(kosong, nama kosong/terlalu panjang, durasi/jarak ≤ 0, min > max, ulangi 0/kosong, > 50 step), zona HR &
power, total template sesuai mockup, template tanpa HRmax → tanpa target.
`./gradlew ktlintCheck detekt lint test koverVerify` → exit 0 (2026-12-22).
Uji perangkat: tidak relevan (tanpa UI/runtime).

## 7. Keamanan
Input belum dari luar (tanpa I/O). Validasi `ValidateWorkoutUseCase` disiapkan untuk JSON dari DB di T23.2.
Checklist §D: tidak ada izin, komponen, jaringan, log, atau penyimpanan baru.

## 8. Penyimpangan dari spesifikasi / RULE-EXCEPTION
Tidak ada. Nama template kosong di model (dilokalisasi di UI), jadi template mentah memang memicu
`BLANK_NAME` sampai UI mengisi nama.

## 9. Risiko & bug yang diketahui
Target power di template memakai FTP profil/estimasi (`EstimateFtpUseCase`) di T23.2/T23.3; saat ride
tanpa power meter indikator target disembunyikan (D-191).

## 10. Cara menguji (untuk pemilik proyek)
`./gradlew :core:test --tests '*WorkoutUseCasesTest*'`
