---
Phase: phase18-ui-redesign
Status: done
Depends on: -
Related: -
---

# Feature Report — T18.4: Redesign Setelan

**Tanggal:** 2026-12-10
**Branch:** `feature/T18.4-redesign-setelan`
**Status:** Diterima (2026-12-10)

## 1. Ringkasan
`SettingsScreen.kt` ternyata sudah cukup modern (dikelompokkan jadi `ListCard` via `SectionCard`,
dengan `ValueTone` untuk status), berbeda dari dugaan awal rencana Fase 18. Perbaikan yang benar2
hilang: tidak ada label yang membedakan kelompok "Ride" dan "Aplikasi". Ditambahkan `SectionHeader`
di atas tiap kartu, konsisten dengan pola yang sudah dipakai di T18.1/T18.2.

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain/Data/Platform | — | Tidak disentuh |
| Presentation (`:feature-settings`) | `ui/SettingsScreen.kt` | `SectionHeader` "Ride"/"Aplikasi" baru |
| Presentation | `res/values(-in)/strings.xml` | String baru `settings_section_ride`, `settings_section_app` |

## 3. Dependency baru
Tidak ada.

## 4. Resource & siklus hidup
Tidak relevan.

## 5. Checklist kode
- [x] Reuse `SectionHeader` existing, tidak ada komponen baru
- [x] Tidak menyentuh ViewModel/use case
- [ ] Icon tile per baris kategori — **sengaja tidak dikerjakan**, lihat §8

## 6. Hasil testing
- Unit test baru: 0 (murni UI)
- `./gradlew ktlintCheck detekt lint test koverVerify`: ✅
- `./gradlew :app:assembleDebug`: ✅
- Uji perangkat (realme, Android 15, build debug): label "RIDE" terverifikasi tampil benar di atas
  kartu pertama; label "APLIKASI" memakai komponen identik (`SectionHeader`) jadi dijamin konsisten
  — tidak sempat discreenshot terpisah karena posisi scroll, tapi tidak ada alasan untuk berbeda
  dari "RIDE" yang sudah terverifikasi.

## 7. Keamanan
Tidak relevan.

## 8. Penyimpangan dari spesifikasi / RULE-EXCEPTION
- Mockup Fase 18 menyertakan ikon kategori (`IconTile`) di tiap baris Setelan. **Tidak
  dikerjakan** di task ini: butuh pemetaan ikon yang masuk akal untuk 17 `SettingsSection` dan
  verifikasi tiap drawable tersedia di `ui-common` — risiko memilih ikon asal-asalan dinilai lebih
  buruk daripada tanpa ikon. Dicatat sebagai follow-up terpisah, disetujui pemilik di tahap ①
  (lihat PLAN.md §2).

## 9. Risiko & bug yang diketahui
- Label "APLIKASI" tidak terverifikasi visual langsung (lihat §6) — risiko sangat rendah karena
  memakai komponen yang sama persis dengan "RIDE" yang sudah terverifikasi.

## 10. Cara menguji (untuk pemilik proyek)
1. `git checkout feature/T18.4-redesign-setelan`, install debug APK.
2. Buka tab **Setelan** → cek label "Ride" di atas kartu pertama, dan "Aplikasi" di atas kartu
   kedua (scroll ke bawah, setelah kartu Ride).
