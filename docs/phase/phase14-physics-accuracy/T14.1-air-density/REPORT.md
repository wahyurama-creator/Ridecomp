---
Phase: phase14-physics-accuracy
Status: in-progress
Depends on: -
Related: T14.2 (phase closeout device verification covers both tasks together, per PHASE-PLAN.md §6)
---

# Feature Report — T14.1: ρ udara dinamis untuk estimated power

**Tanggal:** 2026-12-09
**Branch:** `feature/T14.1-air-density`
**Status:** Menunggu review pemilik

## 1. Ringkasan
Estimated power sekarang memakai densitas udara yang dihitung dari ketinggian ride (model ISA troposfer), bukan konstanta tetap 1,16 kg/m³. Tanpa barometer (`altitudeM == null`), perilaku tetap sama persis seperti sebelumnya (fallback ke konstanta). Tidak ada perubahan pada field yang ditampilkan atau disimpan — hanya cara `estimatedPowerW` dihitung secara internal.

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `config/MetricsConfig.kt` — `EstimatedPowerConfig.airDensityKgM3(altitudeM)` | Fungsi ISA baru, konstanta `SEA_LEVEL_TEMPERATURE_K`/`TEMPERATURE_LAPSE_RATE_K_PER_M`/`DENSITY_EXPONENT`, hasil diklem ≥ 0 |
| Domain (`:core`) | `engine/metrics/SensorMetrics.kt` — `PowerModelInput.airDensityKgM3` (default konstanta lama) | `EstimatedPowerModel.watts` memakai `input.airDensityKgM3`, bukan konstanta langsung |
| Domain (`:core`) | `engine/recording/SensorRideMetrics.kt` — `onMovingSecond`/`estimate` menerima `altitudeM: Double?` | Null → fallback konstanta; ada nilai → `EstimatedPowerConfig.airDensityKgM3` |
| Domain (`:core`) | `engine/recording/RideRecorder.kt:277-279` | `tick()` meneruskan `elevationSnapshot.altitudeM` ke `sensors.onMovingSecond` |

Data/Platform/Presentation: tidak disentuh (tidak ada perubahan skema, API, atau UI).

## 3. Dependency baru
Tidak ada.

## 4. Resource & siklus hidup
Tidak relevan — tidak ada resource berat baru (tidak ada GPS/BLE/wakelock/listener baru).

## 5. Checklist kode
- Tanpa `!!`, tanpa magic number di luar `com.ridecomp.core.config` — ✅
- `val`/koleksi immutable — ✅
- Satuan SI (meter, kg/m³) — ✅
- Tidak ada perubahan skema DB — ✅ (N/A)
- Tidak ada dependency baru — ✅ (N/A, DEP-02)

## 6. Hasil testing
- Unit test baru: 7
  - `EstimatedPowerConfigTest` (3): densitas di 0 m = konstanta; menurun seiring ketinggian; tidak pernah NaN/negatif di ketinggian ekstrem
  - `EstimatedPowerModelAirDensityTest` (1): densitas lebih rendah → power lebih rendah di kecepatan sama
  - `SensorRideMetricsTest` (2): `altitudeM = null` identik dengan `altitudeM = 0.0`; ketinggian tinggi → power lebih rendah
- `./gradlew ktlintCheck detekt lint test koverVerify`: ✅ (semua BUILD SUCCESSFUL, termasuk `:app`/`:data` test)
- Coverage `:core`: lolos `koverVerify` (ambang proyek tidak berubah)
- LeakCanary/StrictMode: N/A — tidak ada perubahan Android/lifecycle
- `dumpsys`: N/A
- Uji perangkat: **ditunda ke penutupan Fase 14** bersama T14.2 (PLAN.md §Phase Closeout — ride nyata, bandingkan power sebelum/sesudah)

## 7. Keamanan
- Checklist review manual (§D): tidak ada input luar baru, tidak ada komponen Android baru — tidak relevan untuk 13 poin
- Android Lint Security: 0 temuan (bagian dari `./gradlew lint` di atas)
- Secret scan: tidak ada file sensitif disentuh
- Dependency baru: tidak ada
- Komponen ter-export/izin baru: tidak ada
- Risiko keamanan sisa: tidak ada

## 8. Penyimpangan dari spesifikasi / RULE-EXCEPTION
Tidak ada — sesuai R1 (docs/phase/phase14-physics-accuracy/PHASE-PLAN.md §3) dan rencana implementasi di PLAN.md.

## 9. Risiko & bug yang diketahui
- Belum diverifikasi dengan ride nyata (menyusul di penutupan fase bersama T14.2).
- `docs/core/05-DATA-MODEL.md` §3.7 belum diperbarui (menyusul di penutupan fase).

## 10. Cara menguji (untuk pemilik proyek)
1. `./gradlew :core:test --tests "*EstimatedPowerConfigTest*,*EstimatedPowerModelAirDensityTest*,*SensorRideMetricsTest*"` — semua hijau.
2. Baca `EstimatedPowerConfig.airDensityKgM3` di `core/src/main/kotlin/com/ridecomp/core/config/MetricsConfig.kt` untuk verifikasi rumus ISA.
3. Verifikasi lapangan menyusul setelah T14.2 selesai (ride nyata, bandingkan POWER EST di dataran tinggi vs rendah).
