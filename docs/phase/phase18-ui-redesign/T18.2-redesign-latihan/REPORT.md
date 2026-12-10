---
Phase: phase18-ui-redesign
Status: in-progress
Depends on: T18.1 (Badge component)
Related: -
---

# Feature Report — T18.2: Redesign Latihan

**Tanggal:** 2026-12-10
**Branch:** `feature/T18.2-redesign-latihan`
**Status:** Menunggu review pemilik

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
