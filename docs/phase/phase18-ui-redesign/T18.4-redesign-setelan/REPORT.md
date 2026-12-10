---
Phase: phase18-ui-redesign
Status: in-progress
Depends on: -
Related: -
---

# Feature Report — T18.4: Redesign Setelan

**Tanggal:** 2026-12-10 — 2026-12-11
**Branch:** `feature/T18.4-redesign-setelan`
**Status:** Menunggu review pemilik

## 1. Ringkasan
`SettingsScreen.kt` ternyata sudah lumayan modern (kartu `ListCard` dikelompokkan via
`SectionCard`, `ValueTone` untuk status), berbeda dari dugaan awal rencana Fase 18. Dikerjakan
lewat 3 iterasi berdasarkan feedback pemilik langsung:

1. **Iterasi 1:** tambah `SectionHeader` "Ride"/"Aplikasi" saja → pemilik: masih monoton.
2. **Iterasi 2:** tambah `IconTile` berwarna-warni per baris (tiap section warna beda) → pemilik:
   "norak" (terlalu ramai).
3. **Iterasi 3:** profil pengendara dipromosikan jadi **hero card** di paling atas (keluar dari
   grup "Ride"), dan 17 section sisanya **dikelompokkan ulang berdasarkan fungsi** jadi 5 grup
   (bukan 2 grup generik "Ride"/"Aplikasi"): *Sepeda & aktivitas*, *Saat ride*, *Tampilan & peta*,
   *Data & integrasi*, *Lainnya* — tiap grup **satu warna ikon konsisten**, bukan rainbow per baris.
4. **Iterasi 4 (final):** pemilik minta hero card lebih "eye catch" lagi dan `WarningCard` "HP saya
   mematikan app" diperbaiki. Hero: ikon diperbesar (kotak custom 48dp, bukan `IconTile` 40dp
   default) + subtitle diganti baris `Badge` (berat badan, FTP bila ada, jumlah sepeda) alih-alih
   satu baris teks kecil. `WarningCard` (`ui-common`, dipakai 3 tempat lain) dapat parameter
   opsional `iconRes` — dipasang `ic_battery` di baris ini supaya konsisten dengan baris lain yang
   sudah berikon, tanpa mengubah 3 pemanggil lain yang tidak memberi `iconRes` (default `null`).

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain/Data/Platform | — | Tidak disentuh |
| Presentation (`:feature-settings`) | `ui/SettingsScreen.kt` | `ProfileHeroCard` (ikon besar + `Badge` stat baris); `SettingsGroup` (5 grup fungsional, satu tint per grup); `SECTION_ICONS` map (ikon per section) |
| Presentation (`:ui-common`) | `component/Cards.kt` | `WarningCard` dapat parameter opsional `iconRes: Int? = null` (default tidak mengubah 3 pemanggil lain) |
| Presentation | `res/values(-in)/strings.xml` | String baru: `settings_profile_hero_empty`, `settings_group_bike/ride/display/data/other` |

## 3. Dependency baru
Tidak ada.

## 4. Resource & siklus hidup
Tidak relevan (murni Compose UI).

## 5. Checklist kode
- [x] Reuse `RideCompCard`, `IconTile`, `SectionHeader` existing — tidak ada komponen baru
- [x] Tidak ada aset ikon baru — 18 section tetap dipetakan ke ikon vector yang sudah ada
      (`SECTION_ICONS`), hanya warnanya kini ditentukan per grup, bukan per section
- [x] Tidak menyentuh ViewModel/use case/model — `ProfileHeroCard` pakai fungsi `profileSummary()`
      yang sudah ada
- [x] Pemetaan ikon tetap via `Map` (hindari `CyclomaticComplexMethod` detekt, ambang 15)
- [x] `ktlintFormat` dijalankan sekali untuk merapikan spasi parameter kelas `SettingsGroup`

## 6. Hasil testing
- Unit test baru: 0 (murni UI)
- `./gradlew ktlintCheck detekt lint test koverVerify`: ✅ (2x `ktlintFormat` dijalankan untuk
  `MaxLineLength`/spacing, iterasi 2 dan 4)
- `./gradlew :app:assembleDebug`: ✅
- Uji perangkat (realme, Android 15, build debug), 3 screenshot sepanjang iterasi:
  - Final: hero card "Profil pengendara" (ikon hati besar di kotak accent, badge "70 kg" + "1
    sepeda" — FTP tidak tampil karena belum diisi, sesuai `?.let`), `WarningCard` "HP saya
    mematikan app" kini dengan `IconTile` baterai, lalu grup **"SEPEDA & AKTIVITAS"** (biru) dan
    **"SAAT RIDE"** (oranye) ✅
  - Grup **"TAMPILAN & PETA"** (hijau), **"DATA & INTEGRASI"** (kuning), **"LAINNYA"** (abu) ✅ dari
    iterasi 3, tidak terdampak perubahan iterasi 4 — tidak di-screenshot ulang

## 7. Keamanan
Tidak relevan — tidak ada input eksternal/komponen baru/izin baru.

## 8. Penyimpangan dari spesifikasi / RULE-EXCEPTION
- Mockup awal Fase 18 untuk Setelan tidak secara eksplisit menyebut "hero card" atau "grouping
  fungsional" — ini muncul dari iterasi feedback pemilik langsung di sesi ini (lihat §1), bukan
  dari rencana ① awal. Perubahan tetap dalam batas UI-only (tidak menyentuh ViewModel/state).

## 9. Risiko & bug yang diketahui
Tidak ada yang diketahui — semua grup dan hero card terverifikasi visual di device.

## 10. Cara menguji (untuk pemilik proyek)
1. `git checkout feature/T18.4-redesign-setelan`, install debug APK.
2. Buka tab **Setelan** → cek hero card "Profil pengendara" di paling atas (border oranye).
3. Scroll: cek 5 grup dengan judul & warna ikon berbeda (Sepeda & aktivitas = biru, Saat ride =
   oranye, Tampilan & peta = hijau, Data & integrasi = kuning, Lainnya = abu-abu).
