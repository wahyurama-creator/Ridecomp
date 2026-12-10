---
Phase: phase18-ui-redesign
Status: done
Depends on: T18.1 (Badge component)
Related: -
---

# Feature Report — T18.2: Redesign Latihan

**Tanggal:** 2026-12-10
**Branch:** `feature/T18.2-redesign-latihan`
**Status:** Diterima (2026-12-10)

## 1. Ringkasan
Restyle halaman Latihan, Rekor, dan Segmen. Layar utama Latihan (`TrainingUi.kt`) ternyata sudah
cukup modern dari redesign T16.11 sebelumnya (hero card per tipe hari, compact row besok/review) —
perubahan di sini terbatas pada penambahan `SectionHeader` "Analisis beban latihan" sebelum blok
Fitness/Trend/Minggu/Zona, dan bar distribusi zona kini pill (ujung membulat) alih-alih blok
rapat. Perubahan paling terlihat ada di **Rekor** (`RecordsUi.kt`) dan **Segmen** (`SegmentsUi.kt`):
nilai PR/waktu terbaik kini `Badge` oranye (komponen dari T18.1), menggantikan teks polos di kanan
baris.

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain/Data/Platform | — | Tidak disentuh |
| Presentation (`:feature-training`) | `TrainingUi.kt` | `SectionHeader` baru, `ZonesCard` bar jadi pill |
| Presentation (`:feature-training`) | `RecordsUi.kt` | `RecordRow` value → `Badge` (trailing) |
| Presentation (`:feature-training`) | `SegmentsUi.kt` | `SegmentRow` value → `Badge` (trailing) |
| Presentation | `res/values(-in)/strings.xml` | String baru `training_analysis_section` |

## 3. Dependency baru
Tidak ada.

## 4. Resource & siklus hidup
Tidak relevan (murni Compose UI).

## 5. Checklist kode
- [x] Tanpa magic number baru di luar token/`RideCompDimens` existing
- [x] Reuse komponen `Badge` dari T18.1, tidak membuat komponen duplikat
- [x] Tidak menyentuh ViewModel/use case/model
- [ ] Preview eksplisit untuk state baru (badge di `RecordRow`/`SegmentRow`) — preview existing
      (`RecordsPreview`, dll.) sudah merender lewat kode yang sama jadi otomatis ikut berubah,
      tidak ada preview baru ditambahkan secara eksplisit

## 6. Hasil testing
- Unit test baru: 0 (murni UI)
- `./gradlew ktlintCheck detekt lint test koverVerify`: ✅
- `./gradlew :app:assembleDebug`: ✅
- Uji perangkat (realme, Android 15, build debug):
  - Riwayat → Rekor: badge oranye tampil rapi untuk tiap PR (1 km tercepat, tercepat 30 dtk/1
    mnt/3 mnt/5 mnt, ride terjauh) ✅ (lihat screenshot sesi)
  - Riwayat → Segmen: **belum terverifikasi visual** — device test tidak punya segmen tersimpan
    (hanya lolos compile/lint/test, perubahan identik pola dengan `RecordRow` yang sudah terverifikasi)
  - Latihan (layar utama): **blok Analisis (SectionHeader baru + ZonesCard pill) belum
    terverifikasi visual** — akun test tidak punya `overview`/`hasLoad` (butuh riwayat training
    load yang terbentuk dari beberapa hari data, tidak ada di ride dummy sesi ini)

## 7. Keamanan
Tidak relevan — tidak ada input eksternal/komponen baru/izin baru.

## 8. Penyimpangan dari spesifikasi / RULE-EXCEPTION
- `PlansUi.kt` (563 baris, editor/daftar rencana latihan) **tidak direstyle** di task ini —
  rencana ① mengantisipasi "timeline kartu per hari" tapi dengan sisa waktu sesi diprioritaskan
  komponen yang paling sering dilihat (Rekor/Segmen/analisis). Dicatat sebagai follow-up, bukan
  dibatalkan — bisa jadi task kecil terpisah bila pemilik mau.

## 9. Risiko & bug yang diketahui
- Dua bagian (ZonesCard/SectionHeader analisis di Latihan, SegmentRow badge) belum diverifikasi
  visual di device nyata karena data test tidak mencukupi (lihat §6). Keduanya perubahan kecil
  dan mengikuti pola yang sudah terverifikasi di bagian lain (RecordRow, ZoneBars existing
  pattern) — risiko regresi rendah, tapi sebaiknya dicek pemilik di akun dengan data training load
  nyata sebelum rilis.

## 10. Cara menguji (untuk pemilik proyek)
1. `git checkout feature/T18.2-redesign-latihan`, install debug APK.
2. Riwayat → tab **Rekor**: cek badge oranye di tiap kartu PR.
3. Riwayat → tab **Segmen** (butuh ≥1 segmen tersimpan): cek badge waktu terbaik di list.
4. Tab **Latihan** (butuh beberapa hari training load/CTL-ATL terbentuk): cek label "Analisis
   beban latihan" di atas kartu Fitness/Fatigue/Form, dan bar zona HR berujung bulat (pill).

## 11. Revisi lanjutan (2026-12-11) — branch `feature/T18.2-redesign-latihan-lanjutan`

Pemilik merasa layar Latihan masih membosankan setelah T18.2 awal; direstyle lagi lewat sesi
brainstorming dengan mockup browser (3 panel kasar, lalu 3 opsi kartu "Hari ini"), opsi **B**
(durasi sebagai angka besar) dipilih pemilik. Scope: semua layar di `:feature-training`
(`TrainingUi.kt`, `PlansUi.kt`), termasuk **`PlansUi.kt` yang ditunda di §8** — follow-up itu
sekarang dikerjakan di revisi ini.

### 11.1 Perubahan
| File | Perubahan |
|---|---|
| `TrainingUi.kt` | `TodayHeroCard` dirombak: durasi jadi angka besar (`statValue`) warna sesuai jenis hari, `IconTile` jenis hari (ikon existing: `ic_pause`/`ic_heart`/`ic_power`/`ic_warning`, tidak ada aset baru), label gabung "HARI INI · <jenis>". `MetricCard` (Fitness/Fatigue/Form): label jadi `Badge` (tone baru `TRACK` untuk Fitness) menggantikan teks polos. `ZonesCard`: pakai token `zoneBarHeight` yang memang untuk ini (sebelumnya salah pakai `storageBarHeight`). |
| `PlansUi.kt` | `PlanRow` (list rencana yang diikuti): progress dot "minggu x/N" menggantikan teks ukuran statis. `WeekCard`/`BuilderWeek`: dari `Row` teks rapat jadi `ListCard` timeline per hari (`PlanDayRow` baru, dipakai bersama) — dot warna per intensitas (hijau=easy, oranye=tempo, merah=threshold/VO2max, hijau juga untuk "hari ini"), `Badge` durasi, subtitle nama intensitas. |
| `ui-common/Badge.kt` | `BadgeTone` tambah `TRACK` (biru, reuse `colors.track`) — dipakai `MetricCard` Fitness, additive, tidak mengubah tone lain. |
| `feature-training/model/PlanText.kt` | `Intensity.badgeTone()` dan `Intensity.dotColor()` baru (easy/tempo/hard → ok/accent/danger). |
| `strings.xml` (en + id) | `training_today_minutes_unit`, `plan_progress` baru. |

### 11.2 Dependency baru
Tidak ada.

### 11.3 Checklist kode
- [x] Tanpa magic number baru di luar token `RideCompDimens` existing (`pageDotSize` dipakai ulang untuk dot progres & dot hari, `zoneBarHeight` diperbaiki)
- [x] Tidak menambah aset ikon baru — ikon hari pakai yang sudah ada di `ui-common` drawable
- [x] Tidak menyentuh ViewModel/use case/model domain
- [x] `@ThemePreviews` ditambahkan untuk `TrainingContent` (sebelumnya **tidak ada preview sama sekali** untuk layar ini — gap dari sebelum Fase 18, bukan ditambahkan Fase 18; ditutup di revisi ini) dan preview `PlansPreview`/`PlanBuilderPreview` existing otomatis ikut berubah karena memanggil kode yang sama

### 11.4 Hasil testing
- `./gradlew ktlintCheck detekt lint test koverVerify` (seluruh proyek): ✅
- `./gradlew :app:assembleDebug`: ✅
- `scripts/check-docs-links.sh` + `scripts/check-status-sync.py`: ✅
- Unit test baru: 0 (murni UI presentation layer)
- **Uji perangkat fisik (realme RMX3830, Android 15, build debug, via adb — bukan emulator):**
  ✅ dilakukan di sesi ini.
  - Tab **Latihan**: kartu "Hari ini" tampil durasi besar + ikon hati, tanpa crash. Data training
    load (Fitness/Fatigue/Form/zona) tidak muncul karena akun tes belum punya cukup riwayat —
    sama seperti kondisi di T18.2 awal, bukan regresi baru.
  - **Rencana latihan** (list, detail "Base Zona 2" & "Persiapan lomba", builder "Rencana baru"):
    timeline per hari tampil rapi — dot hijau (zona 2/pemulihan), badge merah (zona 4 ambang)
    kontras baik di kartu gelap; hari istirahat beda warna; dialog edit hari di builder masih
    berfungsi normal.
  - **Riwayat → Rekor**: tidak ada regresi — badge oranye masih seperti T18.2 awal, `BadgeTone.TRACK`
    baru tidak mengganggu tone lain.
  - `adb logcat` setelah seluruh sesi: tidak ada `FATAL`/`AndroidRuntime` dari
    `com.ridecomp.app.debug`.
  - **Belum dicek** di sesi ini: light theme, layar 320 dp, dan kondisi dengan training load/CTL-ATL
    terisi (Fitness/Fatigue/Form & bar zona belum tervisualisasi dengan data nyata) — akun tes tidak
    punya riwayat yang cukup.

### 11.5 Keamanan
Tidak relevan — tidak ada input eksternal/komponen baru/izin baru.

### 11.6 Penyimpangan dari spesifikasi / RULE-EXCEPTION
Tidak ada penyimpangan baru. Follow-up `PlansUi.kt` dari §8 (revisi awal T18.2) **selesai di
revisi ini**, bukan lagi ditunda.

### 11.7 Status
Diuji di perangkat fisik (§11.4), tidak ada crash/regresi pada bagian yang bisa dicek dengan data
akun tes saat ini. **Belum diterima secara resmi** — pemilik belum melihat sendiri (light theme,
320 dp, dan kondisi training load terisi juga belum dicek); tandai diterima di
`docs/MEMORY.md`/`STATUS.md` setelah pemilik konfirmasi.
