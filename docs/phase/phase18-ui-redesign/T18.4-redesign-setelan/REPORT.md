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
3. **Iterasi 3 (final):** profil pengendara dipromosikan jadi **hero card** di paling atas (keluar
   dari grup "Ride"), dan 17 section sisanya **dikelompokkan ulang berdasarkan fungsi** jadi 5 grup
   (bukan 2 grup generik "Ride"/"Aplikasi"): *Sepeda & aktivitas*, *Saat ride*, *Tampilan & peta*,
   *Data & integrasi*, *Lainnya* — tiap grup **satu warna ikon konsisten**, bukan rainbow per baris.

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain/Data/Platform | — | Tidak disentuh |
| Presentation (`:feature-settings`) | `ui/SettingsScreen.kt` | `ProfileHeroCard` baru; `SettingsGroup` (5 grup fungsional, satu tint per grup) menggantikan `RIDE_SECTIONS`/`APP_SECTIONS`; `SECTION_ICONS` map tetap (ikon per section, warna kini dari grup) |
| Presentation | `res/values(-in)/strings.xml` | String baru: `settings_profile_hero_empty`, `settings_group_bike/ride/display/data/other`; `settings_section_ride/app` (iterasi 1) dihapus |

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
- `./gradlew ktlintCheck detekt lint test koverVerify`: ✅ (setelah perbaikan `MaxLineLength` dan
  `ktlintFormat`)
- `./gradlew :app:assembleDebug`: ✅
- Uji perangkat (realme, Android 15, build debug), 2 screenshot:
  - Atas: hero card "Profil pengendara" (border accent, ikon hati, "70 kg · FTP —"), lalu
    `WarningCard` baterai, lalu grup **"SEPEDA & AKTIVITAS"** (ikon biru/track) dan **"SAAT
    RIDE"** (ikon oranye/accent) ✅
  - Bawah (scroll): grup **"TAMPILAN & PETA"** (ikon hijau/ok), **"DATA & INTEGRASI"** (ikon
    kuning/warn), **"LAINNYA"** (ikon abu/textSecondary) ✅ — tidak ada layout pecah meski judul
    baris 2 baris ("Profil aktivitas", "Jeda & lanjut otomatis", "Backup & export data")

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
