# MEMORY — status proyek (mulai di sini)

**Diperbarui:** 2026-12-10 (Fase 18 dimulai) · Perbarui file ini setiap task selesai ([core/10-FEATURE-CHECKLIST.md](core/10-FEATURE-CHECKLIST.md)).

## Cara baca docs ini
1. Baca file ini dulu.
2. Cek **fase aktif** (di bawah).
3. Buka HANYA [`core/`](core) (aturan wajib dan spesifikasi lintas fase) + folder `docs/phase/phaseXX-aktif/` (fase yang sedang berjalan: `PHASE-PLAN.md`, `STATUS.md`, folder task).
4. JANGAN buka folder fase lain kecuali ada link eksplisit dari dalam fase aktif atau dari file ini (misal `Depends on` ke task fase sebelumnya).
Peta lengkap: [INDEX.md](INDEX.md).

## Posisi saat ini
- **Rilis terakhir:** **0.10.2** (beta), 2026-11-22 · [GitHub Releases](https://github.com/wahyurama-creator/Ridecomp/releases). Skema DB **v11** (belum dirilis; v10 masih yang terakhir dirilis publik).
- **Fase selesai:** 0–5, 7, 9, 10 (rilis beta & masukan pengguna, termasuk Fase 8), 11, 12 (5/7, sisanya ditunda), 13, 14 (device verification dilewati, D-153), dan **16** (coach latihan — ditutup tanpa screenshot layar baru, D-171). Ringkasan: [core/06-ROADMAP.md](core/06-ROADMAP.md).
- **Fase aktif:** **Fase 18 — Redesign UI (Riwayat, Latihan, Rute, Setelan)** (0/4 task), dimulai
  2026-12-10 atas permintaan pemilik, mendahului Fase 17. Rencana:
  [phase/phase18-ui-redesign/PHASE-PLAN.md](phase/phase18-ui-redesign/PHASE-PLAN.md). Mockup acuan:
  `docs/design/RideComp-Fase18-Mockups.figcraft` (direview, palet warna tetap sama — hanya
  komponen & layout yang dimodernkan).
- **Fase ditunda sementara:** Fase 17 — Live Update Notification (rekaman ride) (rencana disetujui
  pemilik 2026-12-10, belum ada kode ditulis). Rencana:
  [phase/phase17-live-update-notification/PHASE-PLAN.md](phase/phase17-live-update-notification/PHASE-PLAN.md).
- **Task terakhir:** **T16.9 — Penutup fase (Fase 16)** — `docs/core/12-FEATURE-SPECS.md` §10.4 (spec coach: objektif/rencana harian/pengingat) dan `docs/core/05-DATA-MODEL.md` (kunci `settings` pengingat, `training.reminder_enabled/_hour/_minute`) diperbarui; `09-RELIABILITY-RULES.md` §1/BAT-05 sudah lebih dulu diperbarui di T16.8. Tidak ada dependency baru sepanjang Fase 16 → `dependencyCheckAggregate` dilewati. Screenshot semua layar baru (gelap+terang, 320 dp) **dilewati** — butuh perangkat fisik/emulator di luar sesi ini, pemilik eksplisit minta ditutup tanpa itu (D-171). Fase 16 ditutup ✅ 9/9. [Report](phase/phase16-training-coach/T16.9-penutup-fase/REPORT.md).
- **Fase selesai sebagian:** T18.1 — Redesign Riwayat **diterima & sudah di-merge ke `main`**
  (Badge pill status ekspor, kartu per-lap, `ui-common/Badge.kt` baru).
  [Report](phase/phase18-ui-redesign/T18.1-redesign-riwayat/REPORT.md).
- **Fase selesai sebagian:** T18.2 (Badge PR/segmen, section header analisis, bar zona pill;
  `PlansUi.kt` ditunda) dan T18.3 (list Rute → `RouteCard` dengan placeholder peta + Badge)
  **diterima & sudah di-merge ke `main`**.
  [Report T18.2](phase/phase18-ui-redesign/T18.2-redesign-latihan/REPORT.md) ·
  [Report T18.3](phase/phase18-ui-redesign/T18.3-redesign-rute/REPORT.md).
- **Task terakhir (menunggu review):** **T18.4 — Redesign Setelan** (branch
  `feature/T18.4-redesign-setelan`, belum di-merge, task terakhir Fase 18) — `SettingsScreen`
  ternyata sudah cukup modern (ListCard dikelompokkan); ditambah `SectionHeader` "Ride"/"Aplikasi"
  di atas tiap kartu. Icon tile per baris kategori **ditunda** (butuh pemetaan 17
  `SettingsSection` → ikon, follow-up terpisah). `ktlintCheck detekt lint test koverVerify
  assembleDebug` ✅, label "Ride" terverifikasi visual; "Aplikasi" pakai komponen identik (resiko
  rendah, tidak sempat discreenshot terpisah).
  [Report](phase/phase18-ui-redesign/T18.4-redesign-setelan/REPORT.md).
- **Task berikutnya:** Review & terima T18.4 → **Fase 18 selesai (4/4)**. Lanjut Fase 17
  (T17.1 — Riset & POC `NotificationCompat.ProgressStyle`). Follow-up tercatat (belum dijadwalkan):
  icon tile per kategori di Setelan (T18.4), restyle `PlansUi.kt` (T18.2), track-sketch/peta nyata
  per kartu di Riwayat & Rute (T18.1/T18.3).
- Catatan analytics (sesi 2026-12-09): Firebase/SDK analytics pihak ketiga **tetap dilarang** (DEP-03/SUP-09) — pakai logging lokal + tombol kirim laporan bug manual, dan GitHub Release download count sebagai proxy jumlah unduhan (belum diimplementasi, bukan task terjadwal).
- Kandidat fase lain (belum dijadwalkan): koreksi tanjakan dengan peta ketinggian (DEM) offline per provinsi (D-148, perlu rencana); MobSF atas APK 0.10.x; audit 320 dp layar yang belum dicakup; ride nyata untuk mengecek efek Fase 14. Ditunda: T12.5c, T12.4 Wear OS.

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
| 17 | Live Update Notification (rekaman ride) | Ditunda sementara (0/4) | [PHASE-PLAN](phase/phase17-live-update-notification/PHASE-PLAN.md) |
| 18 | Redesign UI (Riwayat, Latihan, Rute, Setelan) | Berjalan (0/4) | [PHASE-PLAN](phase/phase18-ui-redesign/PHASE-PLAN.md) |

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
