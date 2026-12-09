---
Phase: phase14-physics-accuracy
Status: in-progress
Depends on: T14.1 (independent change, same phase)
Related: penutupan Fase 14 (verifikasi ride nyata mencakup T14.1 + T14.2 bersama)
---

# Feature Report — T14.2: Smoothing kecepatan GPS adaptif berbasis akurasi fix

**Tanggal:** 2026-12-09
**Branch:** `feature/T14.2-gps-speed-alpha`
**Status:** Menunggu review pemilik

## 1. Ringkasan
Kecepatan dari GPS kini di-smoothing dengan alpha EMA yang mengikuti akurasi fix: fix yang sangat akurat (≤ 5 m) merespons cepat (alpha 0,5), fix yang pas lolos ambang penolakan (30 m) di-smoothing berat (alpha 0,15), interpolasi linear di antaranya. Fix tanpa nilai akurasi (provider tidak mengirimkannya) tetap memakai alpha tetap lama (0,3). Sensor roda (prioritas tertinggi) tidak terpengaruh sama sekali — perubahan ini hanya jalur GPS.

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `engine/metrics/ExponentialSmoother.kt` — `add(sample, alpha = this.alpha)` | Override alpha per panggilan, validasi `require` dipakai ulang untuk constructor & override |
| Domain (`:core`) | `config/RideConfig.kt` — `GpsConfig.SPEED_EMA_ALPHA_MIN/MAX/GOOD_ACCURACY_M`, `speedAlphaFor(accuracyM)` | Interpolasi linear, clamp 0..1, null → alpha tetap |
| Domain (`:core`) | `engine/recording/RideMetricsAccumulator.kt` — `onFix` | `speedSmoother.add(speed, GpsConfig.speedAlphaFor(fix.accuracyM))` menggantikan `speedSmoother.add(speed)` |

Data/Platform/Presentation: tidak disentuh.

## 3. Dependency baru
Tidak ada.

## 4. Resource & siklus hidup
Tidak relevan — tidak ada resource berat baru.

## 5. Checklist kode
- Tanpa `!!`, tanpa magic number di luar `com.ridecomp.core.config` — ✅
- `val`/koleksi immutable — ✅
- Satuan SI (m/s) — ✅
- Tidak ada perubahan skema DB — ✅ (N/A)
- Tidak ada dependency baru — ✅ (N/A, DEP-02)

## 6. Hasil testing
- Unit test baru: 9
  - `ExponentialSmootherTest` (3): alpha default dipakai tanpa override; override per panggilan dipakai; override di luar rentang tetap melempar
  - `GpsConfigSpeedAlphaTest` (5): akurasi null → alpha tetap; akurasi ≤ ambang baik → alpha maks; akurasi di ambang tolak → alpha min; akurasi lebih buruk dari ambang → tetap diklem ke alpha min; akurasi tengah → di antara min–maks
  - `RideMetricsAccumulatorTest` (1): fix akurat men-smoothing lebih cepat ke kecepatan baru dibanding fix marginal, dengan lonjakan kecepatan yang sama
- `./gradlew ktlintCheck detekt lint test koverVerify`: ✅
- Coverage `:core`: lolos `koverVerify`
- LeakCanary/StrictMode: N/A
- `dumpsys`: N/A
- Uji perangkat: **ditunda ke penutupan Fase 14** bersama T14.1

## 7. Keamanan
- Checklist review manual (§D): tidak ada input luar baru, tidak ada komponen Android baru — tidak relevan
- Android Lint Security: 0 temuan
- Secret scan: tidak ada file sensitif disentuh
- Dependency baru: tidak ada
- Komponen ter-export/izin baru: tidak ada
- Risiko keamanan sisa: tidak ada

## 8. Penyimpangan dari spesifikasi / RULE-EXCEPTION
Tidak ada — sesuai R2 (`PHASE-PLAN.md` §3) dan PLAN.md Task 2. Tidak ada Kalman filter (ditolak di R2, biaya baterai tidak sepadan di sepeda).

## 9. Risiko & bug yang diketahui
- Belum diverifikasi dengan ride nyata (menyusul di penutupan fase bersama T14.1).
- `docs/core/05-DATA-MODEL.md` §3.2 belum diperbarui (menyusul di penutupan fase).

## 10. Cara menguji (untuk pemilik proyek)
1. `./gradlew :core:test --tests "*ExponentialSmootherTest*,*GpsConfigSpeedAlphaTest*,*RideMetricsAccumulatorTest*"` — semua hijau.
2. Baca `GpsConfig.speedAlphaFor` di `core/src/main/kotlin/com/ridecomp/core/config/RideConfig.kt` untuk verifikasi rentang alpha.
3. Verifikasi lapangan menyusul (ride nyata, bandingkan grafik kecepatan di area sinyal GPS lemah vs kuat).
