---
Phase: phase22-post-ride
Status: done
Depends on: T22.0 (mockup)
Related: -
---

# Feature Report — T22.4: Tantangan & badge lokal

**Tanggal:** 2026-12-22
**Branch:** `feature/T22.4-tantangan-badge`
**Status:** Diterima pemilik 2026-12-22, merge ke `main`

## 1. Ringkasan
Kartu baru "Tantangan bulan ini" di tab Riwayat (di antara ringkasan bulan ini dan kartu "Year in Ride"):
3 target bulanan tetap (jarak 100 km, tanjakan 1000 m, 8 ride), masing-masing dengan progress bar dan badge
"Tercapai" begitu targetnya terpenuhi. Progres dihitung dari total bulan berjalan yang sudah ada
(`ObserveMonthTotalsUseCase`, dipakai juga oleh kartu "Bulan ini" di atasnya) — **tanpa migrasi DB, tanpa
repository atau use case baru**, karena targetnya tetap (bukan diatur user) dan statusnya dihitung ulang
setiap kali dari data ride yang ada, bukan disimpan.

## 2. Keputusan rencana (disetujui pemilik, "pilih yang terbaik dan efisien")
1. **Nilai target: tetap/fixed** (bukan diatur user) — satu tempat konstanta
   (`core.config.MonthlyChallengeConfig`), tanpa UI setting baru.
2. **Status "tercapai": dihitung ulang dari data ride yang ada** — tanpa migrasi DB, tanpa tabel baru,
   konsisten dengan T22.3.
3. **Tampilan: kartu di tab Riwayat** (dekat kartu "Year in Ride"), bukan tab/layar terpisah.
4. (Keputusan tambahan, efisiensi) Cakupan dipersempit ke **bulan berjalan saja** (bukan juga menampilkan
   histori badge bulan-bulan lalu) — spesifikasi "progress dan badge saat tercapai" terpenuhi tanpa perlu
   query agregat per-bulan historis tambahan. Histori badge bisa ditambah di task terpisah bila diminta.

## 3. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `config/MetricsConfig.kt` (+`MonthlyChallengeConfig`) | Target tetap: jarak 100.000 m, tanjakan 1.000 m, 8 ride |
| Domain (`:core`) | `model/RideModels.kt` (+`ChallengeType`, `ChallengeProgress`) | Model progres (current/target, `isAchieved`, `ratio` terklem 0–1) |
| Domain (`:core`) | `usecase/MonthlyChallenge.kt` (+`monthlyChallengeProgress(totals)`) | Fungsi murni, tanpa dependency/DI — menerima `PeriodTotals` yang sudah ada |
| Presentation (`:feature-history`) | `ui/HistoryScreen.kt` (+`MonthlyChallengesCard`, `ChallengeRow`) | Kartu baru, pakai `RideCompCard`, `Badge`, `LinearProgressIndicator` Material3 |
| Resource | `values/strings.xml`, `values-in/strings.xml` | 7 string baru (judul, label, format nilai, "Tercapai") |

Tidak ada perubahan di `:data`, tidak ada migrasi, tidak ada DI baru (fungsi murni dipanggil langsung dari
Composable via `remember(month) { monthlyChallengeProgress(month) }`, memakai `state.month` yang sudah ada
di `HistoryViewModel` — nol perubahan ViewModel).

## 4. Dependency baru
Tidak ada.

## 5. Resource & siklus hidup
Tidak ada resource baru. Tidak ada komputasi berat (perhitungan 3 nilai sederhana, sinkron, di komposisi).

## 6. Checklist kode
- Arsitektur: logika murni (`monthlyChallengeProgress`) di `:core`, tanpa Android, tanpa efek samping,
  dapat diuji langsung; tidak ada logika bisnis di Composable selain pemanggilan fungsi murni yang di-`remember`.
- Tanpa magic number: semua ambang di `MonthlyChallengeConfig`.
- String UI tersedia di `values/` (en) dan `values-in/` (id); format `%1$s / %2$s %3$s` untuk jarak/tanjakan,
  `%1$d / %2$d` untuk jumlah ride (ktlint/detekt tidak menandai format positional ini).
- Tidak ada `!!`, `when` pada `ChallengeType` (enum, bukan sealed — dipakai `when` exhaustive tanpa `else`
  karena enum class juga dicek exhaustive oleh compiler Kotlin untuk `when` sebagai ekspresi).
- UI: `MonthlyChallengesCard`/`ChallengeRow` stateless, menerima `PeriodTotals`/`ChallengeProgress` dan
  `UnitFormatter`; recomposition terbatas (`remember(month)` mencegah hitung ulang tiap recomposition tanpa
  perubahan data).
- N/A: tidak ada perubahan resource siklus-hidup, tidak ada komponen manifest baru, tidak ada migrasi DB.

## 7. Hasil testing
- Unit test baru: `MonthlyChallengeTest` (4 test) — di bawah target belum tercapai, tepat/di atas target
  tercapai, rasio progres terklem ke 1 di atas target, satu entri per jenis tantangan. Semua lulus.
- `./gradlew ktlintCheck detekt lint test koverVerify assembleDebug`: ✅ semua lulus, tidak ada temuan
  ktlint/detekt baru, lint Security 0 temuan untuk `feature-history`.
- **Uji perangkat fisik** (realme RMX3830, Android 15, build debug): kartu "Tantangan bulan ini" tampil di
  tab Riwayat (antara "Ringkasan bulan ini" dan "Year in Ride") dengan data ride nyata — Jarak 7,51/100,00 km,
  Tanjakan 20/1000 m, Jumlah ride 5/8 — progress bar sebanding dengan benar. Tidak ada target yang tercapai
  pada data uji ini sehingga badge "Tercapai" belum terlihat divisual (state ini sudah dicakup unit test
  `at or above target is achieved`). `adb logcat -d` bersih dari `FATAL`/`AndroidRuntime` (tidak ada crash);
  StrictMode yang muncul terjadi saat *startup* aplikasi (konstruksi `TextView` dari `Application` context),
  tidak menyentuh kode `feature-history`/T22.4 — pre-existing, di luar cakupan task ini.

## 8. Keamanan
- Tidak ada input luar baru, tidak ada komponen manifest baru, tidak ada data sensitif baru.
- Android Lint Security: 0 temuan.
- Dependency baru: tidak ada.

## 9. Penyimpangan dari spesifikasi
Cakupan dipersempit ke bulan berjalan saja (tanpa histori badge bulan-bulan lalu) — lihat §2.4. Ini bukan
penyimpangan dari baris spesifikasi PHASE-PLAN ("target bulanan ... dengan progress dan badge saat
tercapai"), melainkan pilihan ruang lingkup yang sudah disetujui pemilik saat rencana ("pilih yang terbaik
dan efisien").

## 10. Risiko & bug yang diketahui
- Badge "Tercapai" belum terlihat divisual di uji perangkat ini (tidak ada target yang tercapai pada data
  ride yang tersedia) — tercakup oleh unit test, bukan gap.
- Target tetap (bukan diatur user) berarti pengendara sangat kuat/lemah bisa menganggapnya terlalu
  mudah/sulit — bisa dibuat dapat diatur di task terpisah bila pemilik memintanya.
- Tidak ada histori badge bulan-bulan lalu (lihat §2.4) — scope disengaja, bukan bug.

## 11. Cara menguji (untuk pemilik proyek)
1. Buka tab **Riwayat** → kartu **"Tantangan bulan ini"** muncul di bawah "Ringkasan bulan ini".
2. Progress bar jarak/tanjakan/jumlah ride mengikuti total ride bulan berjalan.
3. Setelah salah satu target terpenuhi (mis. jarak ≥ 100 km bulan ini), label nilai berganti jadi badge hijau
   "Tercapai".
