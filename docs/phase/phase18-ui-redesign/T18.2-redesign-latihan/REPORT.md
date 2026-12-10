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
akun tes saat ini. Lanjut ke revisi kedua, §12, sebelum diterima — lihat status final di §12.6.

## 12. Revisi kedua (2026-12-11) — dialog/bottom sheet reusable + kartu netral

Pemilik lihat hasil §11 di device dan kasih 2 feedback: (1) kartu "Hari ini" masih terlalu "loud"
(full tone hijau/oranye penuh) dibanding mockup yang disetujui (netral + ikon berwarna), (2)
dialog & bottom sheet di seluruh Latihan/Rencana masih pakai `AlertDialog`/`ModalBottomSheet`
bawaan Material (abu-abu generik, tidak senada) — diminta bikin komponen reusable sendiri.

### 12.1 Perubahan
| File | Perubahan |
|---|---|
| `TrainingUi.kt` | `TodayHeroCard` balik ke `RideCompCard` tanpa `tone` (plain, netral) — fungsi `toneForDayType` (sudah tidak dipakai) dihapus. Hanya angka durasi & `IconTile` yang tetap berwarna sesuai jenis hari. `ReminderTimePickerDialog` & `GoalSheet` kini pakai `RideCompDialog`/`RideCompBottomSheet` baru, bukan `AlertDialog`/`ModalBottomSheet` langsung. |
| `PlansUi.kt` | `DayDialog` (pilih zona + durasi di builder) pakai `RideCompDialog`, isi `ChoiceChips` tidak diubah (sudah komponen RideComp sendiri, bukan Material default — hanya *shell* dialognya yang diganti). |
| `ui-common/Dialogs.kt` **(baru)** | `RideCompDialog` (shell `AlertDialog` direskin: `shape`=`cornerRadiusCard`, `containerColor`=`colors.surface`, title+subtitle slot, tombol konfirmasi warna `accent`/`danger`) dan `RideCompBottomSheet` (shell `ModalBottomSheet` direskin: sudut atas `cornerRadiusHero`, `containerColor`=`colors.surface`, drag handle warna `divider`, judul opsional via `SectionHeader`). |
| `ui-common/FormComponents.kt` | `ConfirmDialog` (dipakai hapus rencana di `PlanDetailScreen`) kini memanggil `RideCompDialog` di dalamnya — API publik tidak berubah, pemanggil lain tidak perlu diubah. |

### 12.2 Keputusan scope (dicatat, bukan RULE-EXCEPTION)
- `RideCompDialog`/`RideCompBottomSheet` **membungkus** `AlertDialog`/`ModalBottomSheet` Material3
  (pakai parameter `shape`/`containerColor`/`dragHandle` yang sudah disediakan), bukan menulis
  ulang dari nol dengan `Dialog`/gesture handling sendiri — paling kecil risikonya (aksesibilitas,
  swipe-to-dismiss, back-handling Material tetap dipakai), tapi tampilannya sudah sesuai mockup
  yang disetujui pemilik (bukan abu-abu generik lagi).
- `TimePicker` (jam pengingat) dan `DatePicker` (tanggal event) **widget bawaannya sendiri tidak
  diubah** — hanya shell dialog di sekelilingnya yang diganti (`DatePickerDialog` Material malah
  belum disentuh sama sekali karena API `colors`-nya beda dari `AlertDialog`, akan butuh sesi
  terpisah kalau pemilik mau itu juga direskin; dampaknya kecil karena cuma dipakai untuk goal
  "Persiapan event").
- Grid zona dengan dot warna (seperti di mockup) **tidak dibuat** — `DayDialog` tetap pakai
  `ChoiceChips` existing (2 kolom) di dalam shell baru, karena keluhan utama pemilik soal "bawaan
  jelek" ada di kerangka dialognya, bukan `ChoiceChips` (yang memang sudah komponen RideComp
  sendiri). Kalau pemilik tetap mau grid+dot, itu task kecil terpisah.
- `PickerDialog` (ui-common, dipakai fitur lain di luar Latihan) **tidak disentuh** — di luar
  scope halaman Latihan yang diminta sesi ini.

### 12.3 Dependency baru
Tidak ada.

### 12.4 Checklist kode
- [x] `./gradlew ktlintCheck detekt lint test koverVerify` (seluruh proyek): ✅
- [x] `./gradlew :app:assembleDebug`: ✅
- [x] Tidak menyentuh ViewModel/use case/model domain
- [ ] Preview eksplisit untuk `RideCompDialog`/`RideCompBottomSheet` di `ui-common` — **belum
      ditambahkan**; komponennya sederhana (reskin parameter Material yang sudah ada), diverifikasi
      langsung di perangkat (§12.5) alih-alih preview statis

### 12.5 Hasil testing
- Diuji ulang di perangkat fisik yang sama (realme RMX3830, via adb):
  - Kartu "Hari ini": sekarang netral (`surface` polos), cuma angka durasi hijau + `IconTile` hati
    yang berwarna — sesuai mockup.
  - Bottom sheet "Ganti tujuan": rounded top + drag handle + judul "GANTI TUJUAN" dari `ChoiceChips`
    sendiri (tidak dobel dengan judul sheet, karena `title` sheet dibiarkan `null` di sini).
  - Dialog pilih zona (builder "Rencana baru" → Hari 2): kartu gelap senada radius sama dengan kartu
    lain, tombol "Batal"/"OK" oranye — bukan lagi abu-abu generik.
  - Dialog jam pengingat: shell sama (judul "Pengingat harian", tombol oranye), widget jam analog
    bawaan Android tetap seperti biasa (sesuai §12.2).
  - `adb logcat` setelah seluruh sesi: tidak ada `FATAL`/`AndroidRuntime`.
- Lanjutan uji (sesi sama, setelah §12.5): dibuat rencana custom "Tes Hapus" lewat builder khusus
  untuk memicu `ConfirmDialog`, lalu dicek **light theme**:
  - **`ConfirmDialog` (hapus rencana):** "Hapus rencana ini?" tampil dengan shell `RideCompDialog`
    yang sama, tombol "Hapus rencana" merah (`isConfirmDestructive = true`), "Batal" oranye;
    dikonfirmasi beneran menghapus, tidak ada crash.
  - **Light theme** (Setelan → Tampilan → Terang): kartu & badge kontras baik (badge hijau jadi
    hijau tua di atas abu-abu terang), dialog zona jadi putih dengan tombol merah-oranye —
    terbaca jelas, tidak ada elemen yang hilang/pudar.
  - Dibalik lagi ke tema Gelap setelah pengujian.
  - **Masih belum dicek:** layar 320 dp (perlu device/emulator terpisah) dan kondisi training load
    terisi (perlu beberapa hari data ride, tidak ada di akun tes).

### 12.6 Status
Diuji lengkap di perangkat fisik (dark + light theme, semua dialog/sheet termasuk `ConfirmDialog`),
tidak ada crash di seluruh sesi. **Masih menunggu konfirmasi pemilik sendiri** sebelum merge ke
`main` (sisa yang belum dicek: layar 320 dp, kondisi training load terisi — risiko rendah, murni
presentation layer yang sudah diverifikasi pola yang sama di bagian lain).
