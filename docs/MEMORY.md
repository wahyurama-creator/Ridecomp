# MEMORY — status proyek (mulai di sini)

**Diperbarui:** 2026-12-11 (Fase 18 selesai 4/4) · Perbarui file ini setiap task selesai ([core/10-FEATURE-CHECKLIST.md](core/10-FEATURE-CHECKLIST.md)).

## Cara baca docs ini
1. Baca file ini dulu.
2. Cek **fase aktif** (di bawah).
3. Buka HANYA [`core/`](core) (aturan wajib dan spesifikasi lintas fase) + folder `docs/phase/phaseXX-aktif/` (fase yang sedang berjalan: `PHASE-PLAN.md`, `STATUS.md`, folder task).
4. JANGAN buka folder fase lain kecuali ada link eksplisit dari dalam fase aktif atau dari file ini (misal `Depends on` ke task fase sebelumnya).
Peta lengkap: [INDEX.md](INDEX.md).

## Posisi saat ini
- **Rilis terakhir:** **0.10.2** (beta), 2026-11-22 · [GitHub Releases](https://github.com/wahyurama-creator/Ridecomp/releases). Skema DB **v11** (belum dirilis; v10 masih yang terakhir dirilis publik).
- **Fase selesai:** 0–5, 7, 9, 10 (rilis beta & masukan pengguna, termasuk Fase 8), 11, 12 (5/7, sisanya ditunda), 13, 14 (device verification dilewati, D-153), **16** (coach latihan — ditutup tanpa screenshot layar baru, D-171), dan **18** (redesign UI, 4/4, lihat di bawah). Ringkasan: [core/06-ROADMAP.md](core/06-ROADMAP.md).
- **Fase 18 — Redesign UI (Riwayat, Latihan, Rute, Setelan) SELESAI (4/4), 2026-12-11.** Dikerjakan
  2026-12-10—11 mendahului Fase 17 atas permintaan pemilik. Palet warna tidak berubah
  (`RideCompColors` tetap), murni restyle komponen & layout. Komponen baru reusable: `Badge`
  (ui-common, dipakai T18.1–T18.3). Ringkasan tiap task:
  - T18.1 Riwayat: kartu ride + placeholder track-sketch + Badge status ekspor; Lap jadi kartu per-lap.
  - T18.2 Latihan: Badge pada PR/segmen, section header analisis, bar zona pill; `PlansUi.kt` (editor
    rencana) **belum direstyle** — kandidat task kecil terpisah.
  - T18.3 Rute: list `ListRow` polos → kartu dengan placeholder peta + Badge jarak/elevasi.
  - T18.4 Setelan: 6 iterasi berdasar feedback langsung pemilik (label grup → icon rainbow "norak" →
    grup fungsional + hero → hero "kurang eye-catch" → hero solid-accent "masih slop" → **hero &
    warning card dihapus total**, semua jadi `ListCardRow` konsisten dalam 5 grup fungsional).
  - Follow-up tercatat (belum dijadwalkan): `PlansUi.kt` restyle, track-sketch/peta nyata (bukan
    placeholder) di kartu Riwayat & Rute.
  - [PHASE-PLAN](phase/phase18-ui-redesign/PHASE-PLAN.md) · [STATUS](phase/phase18-ui-redesign/STATUS.md)
    · Mockup acuan: `docs/design/RideComp-Fase18-Mockups.figcraft`.
- **Fase aktif (menyusul):** **Fase 17 — Live Update Notification**. **Catatan penting:** T17.1 dan
  T17.2 sudah dikerjakan & dicek di device (lihat commit `feat(T17.2): redesign RecordingNotification
  with ProgressStyle` dst.), tapi kodenya ada di branch terpisah **`feature/T17.2-redesign-recording-notification`
  yang belum di-merge ke `main`** — `main` saat ini (setelah Fase 18) belum membawa perubahan itu.
  Sebelum lanjut T17.3, cek & merge branch itu dulu (atau rebase di atas `main` terbaru kalau ada
  konflik dengan perubahan Fase 18). Rencana:
  [phase/phase17-live-update-notification/PHASE-PLAN.md](phase/phase17-live-update-notification/PHASE-PLAN.md).
- **Task terakhir:** **T16.9 — Penutup fase (Fase 16)** — `docs/core/12-FEATURE-SPECS.md` §10.4 (spec coach: objektif/rencana harian/pengingat) dan `docs/core/05-DATA-MODEL.md` (kunci `settings` pengingat, `training.reminder_enabled/_hour/_minute`) diperbarui; `09-RELIABILITY-RULES.md` §1/BAT-05 sudah lebih dulu diperbarui di T16.8. Tidak ada dependency baru sepanjang Fase 16 → `dependencyCheckAggregate` dilewati. Screenshot semua layar baru (gelap+terang, 320 dp) **dilewati** — butuh perangkat fisik/emulator di luar sesi ini, pemilik eksplisit minta ditutup tanpa itu (D-171). Fase 16 ditutup ✅ 9/9. [Report](phase/phase16-training-coach/T16.9-penutup-fase/REPORT.md).
- **Fase 18 — SELESAI TOTAL (termasuk revisi lanjutan), di-merge ke `main` 2026-12-11.** Branch
  `feature/T18.2-redesign-latihan-lanjutan` diterima pemilik dan sudah di-merge `--no-ff` ke
  `main`. Fase 18 ditutup penuh.
- **Task terakhir:** **T18.4 — Redesign Setelan** (diterima 2026-12-11, di-merge ke `main`) —
  lihat ringkasan Fase 18 lengkap di atas (semua T18.1–T18.4 sudah di-merge).
- **Revisi lanjutan T18.2 (2026-12-11, branch `feature/T18.2-redesign-latihan-lanjutan`, DITERIMA
  & SUDAH DI-MERGE ke `main`):** pemilik minta Latihan+Rencana dirombak lagi (masih "membosankan"), lalu scope
  meluas ke seluruh app & ke follow-up lama Fase 18. Ringkas tiap putaran ada di
  [REPORT T18.2 §11–15](phase/phase18-ui-redesign/T18.2-redesign-latihan/REPORT.md):
  - §11–12: kartu "Hari ini" durasi-angka-besar lalu netral, `PlansUi.kt` (follow-up T18.2 lama)
    jadi timeline per-hari, komponen baru `RideCompDialog`/`RideCompBottomSheet` (`ui-common`,
    reskin `AlertDialog`/`ModalBottomSheet` bawaan) dipakai di semua dialog Latihan.
  - §13: diperluas ke **seluruh app** — 4 titik dialog/sheet bawaan sisa (editor halaman data
    `:feature-ride`, kustomisasi share card, date picker event, `PickerDialog` ui-common yang
    tak terpakai) ikut diganti/direskin.
  - §14: isi bottom sheet "Ganti tujuan" diperbaiki (`GoalOptionRow`: ikon+judul+subjudul,
    sebelumnya cuma `ChoiceChips` polos).
  - §15: **follow-up lama Fase 18** "track-sketch asli di kartu Riwayat" (bukan placeholder)
    dikerjakan — perlu use case/repository baru (`LoadRoutePreviewUseCase`,
    `ActivityRoutePreviewRepository`) karena jalur detail existing (`LoadRideChartUseCase`) baca
    seluruh track ride, terlalu berat untuk per-kartu di list; dibuat agregasi di DB (SQL
    `GROUP BY` bucket waktu) biar murah.
  - §16: pemilik lalu minta **peta tile beneran** (bukan `TrackSketch`) di kartu Rute, lalu juga
    di Riwayat — sudah diberi tahu risiko performa (satu `MapSnapshotter` render per kartu di
    list), pemilik tetap pilih ini. Dicatat sebagai **D-172**
    ([decisions/phase18-ui-redesign.md](reports/decisions/phase18-ui-redesign.md)), RULE-EXCEPTION
    terhadap keputusan lama T18.3 yang sengaja menghindari ini. Kartu Rute & Riwayat sekarang
    sama-sama pakai `rememberRouteSnapshot` (bitmap statis off-screen, bukan `MapView` live) +
    garis rute digambar di atasnya, fallback `TrackSketch` kalau offline tanpa tile, fallback
    placeholder netral kalau titik < 2.
  - §17: kartu "Ringkasan bulan ini" (Riwayat) diredesign — `Row`+label/value ad hoc diganti
    `StatGrid` (reuse komponen yang sama dipakai di Latihan), sekalian menutup celah pembungkusan
    teks di layar sempit dari audit T13.1 #2.
  - Semua `ktlintCheck detekt lint test koverVerify assembleDebug` ✅, diuji berkali-kali di HP
    fisik (realme RMX3830) via adb, tanpa crash di logcat sepanjang sesi.
  - **Belum dicek:** light theme untuk perubahan §13–15, layar 320 dp, kondisi training load
    terisi, ride indoor/tanpa GPS (fallback track-sketch), unit test untuk
    `ActivityRoutePreviewRepositoryImpl` (gap, lihat REPORT §15.3), performa dengan riwayat
    ride yang jauh lebih panjang/banyak.
- **Task berikutnya:** cek & merge branch `feature/T17.2-redesign-recording-notification` ke
  `main` (lihat catatan Fase 17 di atas), lalu lanjut **T17.3 — Verifikasi & uji perangkat**.
  Setelah Fase 17 ditutup, lanjut **Fase 19 — Halaman peta detail interaktif** (rencana:
  [phase/phase19-map-detail/PHASE-PLAN.md](phase/phase19-map-detail/PHASE-PLAN.md), mulai dari
  T19.1 riset style 3D, perlu persetujuan final breakdown dulu). Follow-up track-sketch/peta nyata
  kartu Riwayat (T18.1) & Rute (T18.3) **sudah dikerjakan** di revisi T18.2 lanjutan §15–§16 di
  atas (keduanya kini pakai peta tile beneran, bukan placeholder/`TrackSketch`).
- Catatan analytics (sesi 2026-12-09): Firebase/SDK analytics pihak ketiga **tetap dilarang** (DEP-03/SUP-09) — pakai logging lokal + tombol kirim laporan bug manual, dan GitHub Release download count sebagai proxy jumlah unduhan (belum diimplementasi, bukan task terjadwal).
- Kandidat fase lain (belum dijadwalkan): koreksi tanjakan dengan peta ketinggian (DEM) offline per provinsi (D-148, perlu rencana); MobSF atas APK 0.10.x; audit 320 dp layar yang belum dicakup; ride nyata untuk mengecek efek Fase 14. Ditunda: T12.5c, T12.4 Wear OS.
- **Fase 19 — Halaman peta detail interaktif (rencana diajukan 2026-12-11, belum mulai).** Pemilik minta: klik peta kartu Rute/Riwayat (snapshot statis hasil T18.2 §16) → buka halaman full-screen `MapView` MapLibre hidup, bisa zoom/recenter/toggle 2D-3D, marker custom, garis rute gradient kecepatan. Tanpa dependency baru (MapLibre sudah di catalog). Dikerjakan setelah Fase 17 & revisi T18.2 lanjutan selesai/di-merge. Rencana: [phase/phase19-map-detail/PHASE-PLAN.md](phase/phase19-map-detail/PHASE-PLAN.md) — breakdown task T19.1–T19.4 masih draft, perlu persetujuan final sebelum T19.1 dimulai.

## Status semua fase
| Fase | Nama | Status | Detail |
|---|---|---|---|
| 0 | Fondasi | Selesai (13/13) | [STATUS](phase/phase00-foundation/STATUS.md) |
| 1 | Perekam GPS (MVP-a) | Selesai (19/20, T1.16 ditunda) | [STATUS](phase/phase01-gps-recorder/STATUS.md) |
| 2 | Sensor BLE, keselamatan & backup | Selesai (17/17) | [STATUS](phase/phase02-sensors-safety-backup/STATUS.md) |
| 3 | Navigasi rute | Selesai (13/13) | [STATUS](phase/phase03-route-navigation/STATUS.md) |
| 4 | Latihan & analisis | Selesai (9/9) | [STATUS](phase/phase04-training-analysis/STATUS.md) |
| 4G | Panduan pengguna | Selesai (3/3) | [STATUS](phase/phase04g-user-guide/STATUS.md) |
| 5 | Strava API | Selesai (5/5) | [STATUS](phase/phase05-strava/STATUS.md) |
| 6 | iOS | Belum mulai (0/6) | [STATUS](phase/phase06-ios/STATUS.md) |
| 7 | Fitur lanjutan | Selesai | [STATUS](phase/phase07-advanced-features/STATUS.md) |
| 9 | Trainer & widget | Selesai | [STATUS](phase/phase09-trainer-widget/STATUS.md) |
| 10 | Rilis beta & masukan pengguna (termasuk Fase 8) | Selesai | [STATUS](phase/phase10-beta-release/STATUS.md) |
| 11 | Analisa ride, usaha terbaik, tema & peta offline | Selesai (15/15) | [STATUS](phase/phase11-ux-analysis-maps/STATUS.md) |
| 12 | Detak jantung dari smartwatch | Ditutup (5/7; T12.4 & T12.5c ditunda) | [STATUS](phase/phase12-smartwatch-hr/STATUS.md) |
| 13 | Tampilan responsif layar kecil | Selesai (8/8; rilis gabungan 0.10.0, D-147) | [STATUS](phase/phase13-small-screen/STATUS.md) |
| 14 | Akurasi perhitungan fisik (power, kecepatan) | Selesai (2/2; verifikasi ride nyata dilewati, D-152, D-153) | [STATUS](phase/phase14-physics-accuracy/STATUS.md) |
| 15 | Strava webhook & deauthorization | Selesai (2/2) | [STATUS](phase/phase15-strava-webhook/STATUS.md) |
| 16 | Latihan — rekomendasi & pengingat (coach) | Selesai (9/9; ditutup tanpa screenshot, D-171) | [PHASE-PLAN](phase/phase16-training-coach/PHASE-PLAN.md) |
| 17 | Live Update Notification (rekaman ride) | Ditunda sementara — T17.1/T17.2 di branch belum merge (lihat atas) | [PHASE-PLAN](phase/phase17-live-update-notification/PHASE-PLAN.md) |
| 18 | Redesign UI (Riwayat, Latihan, Rute, Setelan) | Selesai (4/4) | [PHASE-PLAN](phase/phase18-ui-redesign/PHASE-PLAN.md) |

## Setup di device baru
1. `git clone https://github.com/wahyurama-creator/Ridecomp.git` (atau `git pull`).
2. JDK **21** + Android SDK (API 37). `./gradlew assembleDebug` harus berhasil.
3. `git config core.hooksPath scripts/git-hooks` (cek secret sebelum commit).
4. Baca berurutan: [`../CLAUDE.md`](../CLAUDE.md) → file ini → [`core/`](core) (aturan wajib) → folder fase aktif.
5. Dengan Claude Code: *"Baca CLAUDE.md dan docs/MEMORY.md, lalu kerjakan task berikutnya. Tampilkan rencananya dulu."*

## Alur setiap task (ringkas)
Branch `feature/<TaskID>-<slug>` → rencana disetujui pemilik → kode + test → `./gradlew ktlintCheck detekt lint test koverVerify assembleDebug` → uji perangkat (HP low-end, build rilis untuk performa) → `T<id>/REPORT.md` di folder fasenya → keputusan baru di `reports/DECISIONS.md` → perbarui `phaseXX/STATUS.md` dan file ini → `scripts/check-docs-links.sh` + `scripts/check-status-sync.py` → merge `--no-ff` ke `main`.

## Hanya di laptop pemilik (tidak ada di repo)
- **Kunci rilis** `~/.ridecomp/ridecomp-release.jks` + `keystore.properties`: hanya pemegangnya yang bisa membuat APK rilis yang menimpa versi pengguna. Simpan cadangan di dua tempat; jangan pernah di-commit. Kolaborator cukup build debug.
- Login `gh` untuk membuat GitHub Release; secret token server Strava (Cloudflare Worker).

## Membuat rilis
Naikkan `versionCode`/`versionName` di `app/build.gradle.kts` → catatan rilis `releases/RELEASE-NOTES-x.y.z.md` → `./gradlew … assembleRelease` → cek sertifikat sama (`apksigner`, SHA-256 `F4:E9:68:90…:09:41`) → `SHA256SUMS.txt` → tag `vX.Y.Z` → `gh release create … --prerelease` dengan APK per ABI, checksum, `releases/PRIVACY.md`. Pengguna 0.9.1+ otomatis melihat kartu "Versi … tersedia".

## Catatan terbuka
- Data uji di HP: ride simulasi "Gowes Siang" (tanpa HR) ditambahkan atas izin pemilik saat uji T11.5.
- Anggaran performa Fase 11 (§8 di [phase/phase11-ux-analysis-maps/PHASE-PLAN.md](phase/phase11-ux-analysis-maps/PHASE-PLAN.md)): T11.1–T11.2 baru diukur dengan build debug (indikasi); pengukuran build rilis + pembanding sebelum Fase 11 di akhir fase.
- Strava: kapasitas atlet 10 (self-service); pengajuan kenaikan menunggu 10 slot penuh (formulir sudah diisi, belum dikirim).
- Uji lapangan nyata (bukan simulasi) untuk smart trainer dan ride panjang belum dilakukan ([testing/field-tests.md](testing/field-tests.md)).
