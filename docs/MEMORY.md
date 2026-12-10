# MEMORY — status proyek (mulai di sini)

**Diperbarui:** 2026-12-10 (T16.9 blocked — screenshot) · Perbarui file ini setiap task selesai ([core/10-FEATURE-CHECKLIST.md](core/10-FEATURE-CHECKLIST.md)).

## Cara baca docs ini
1. Baca file ini dulu.
2. Cek **fase aktif** (di bawah).
3. Buka HANYA [`core/`](core) (aturan wajib dan spesifikasi lintas fase) + folder `docs/phase/phaseXX-aktif/` (fase yang sedang berjalan: `PHASE-PLAN.md`, `STATUS.md`, folder task).
4. JANGAN buka folder fase lain kecuali ada link eksplisit dari dalam fase aktif atau dari file ini (misal `Depends on` ke task fase sebelumnya).
Peta lengkap: [INDEX.md](INDEX.md).

## Posisi saat ini
- **Rilis terakhir:** **0.10.2** (beta), 2026-11-22 · [GitHub Releases](https://github.com/wahyurama-creator/Ridecomp/releases). Skema DB **v11** (belum dirilis; v10 masih yang terakhir dirilis publik).
- **Fase selesai:** 0–5, 7, 9, 10 (rilis beta & masukan pengguna, termasuk Fase 8), 11, 12 (5/7, sisanya ditunda), 13, dan 14 (device verification dilewati, D-153). Ringkasan: [core/06-ROADMAP.md](core/06-ROADMAP.md).
- **Fase aktif:** **Fase 16 — Latihan: rekomendasi & pengingat (coach di genggaman)** (rencana disetujui pemilik 2026-12-09, breakdown task via `writing-plans` berjalan). Rencana: [phase/phase16-training-coach/PHASE-PLAN.md](phase/phase16-training-coach/PHASE-PLAN.md).
- **Task terakhir:** **T16.7 — Kartu "Latihan hari ini" di Home** selesai dan **sudah di-merge ke `main`** (PR #12, 6aac0b0). Home (BottomNav) sekarang menampilkan kartu "Latihan hari ini" (jenis hari, durasi, alasan singkat, link "Lihat detail" → tab Latihan) atau ajakan "Atur tujuan latihanmu" bila belum ada objektif aktif — reuse `GetTrainingDashboardUseCase`/`ObserveTrainingGoalUseCase` dari T16.6, tanpa logic baru. **Kartu `PlanSessionCard` (`ActivePlan`/T7.4b) di Home diganti total** oleh kartu baru ini, bukan ditampilkan berdampingan (D-164, keputusan pemilik) — fitur plan terstruktur T7.4 sendiri tetap ada di PreRide & layar Latihan. Test Home dipisah ke file baru `HomeViewModelTest.kt` (detekt `LargeClass` di `RideViewModelsTest.kt`). Verifikasi `ktlintCheck detekt lint test koverVerify assembleDebug` + `check-docs-links.sh`/`check-status-sync.py` semua lulus; uji perangkat fisik OK (kartu tampil, navigasi ke tab Latihan konsisten, tanpa crash/leak). [Report](phase/phase16-training-coach/T16.7-home-training-card/REPORT.md).
- **Task terakhir:** **T16.8 — Pengingat harian** selesai dan **sudah di-merge ke `main`** (PR #13, 5d0b8ef). Toggle opt-in + jam di layar Latihan, notifikasi lokal via `AlarmManager.setAndAllowWhileIdle` (D-165, pengecualian BAT-05 terdokumentasi di `09-RELIABILITY-RULES.md` §1/§3) — bukan WorkManager (tanpa dependency baru), bukan exact alarm (supaya tidak perlu izin `SCHEDULE_EXACT_ALARM` baru). Toggle+jam disimpan di tabel `settings` existing (`training.reminder_enabled/_hour/_minute`, tanpa migrasi DB). [Report](phase/phase16-training-coach/T16.8-pengingat-harian/REPORT.md).
- **Task terakhir:** **T16.9 — Penutup fase** sebagian: `docs/core/12-FEATURE-SPECS.md` §10.4 (spec coach: objektif/rencana harian/pengingat) dan `docs/core/05-DATA-MODEL.md` (kunci `settings` pengingat) sudah diperbarui; `09-RELIABILITY-RULES.md` §1/BAT-05 sudah lebih dulu diperbarui di T16.8. Tidak ada dependency baru sepanjang Fase 16 → `dependencyCheckAggregate` dilewati (sesuai syarat "bila ada dependency baru"). **BLOCKED:** screenshot semua layar baru (gelap+terang, 320 dp) belum dibuat — butuh perangkat fisik/emulator, di luar kemampuan sesi ini. [Report](phase/phase16-training-coach/T16.9-penutup-fase/REPORT.md).
- **Task berikutnya:** Pemilik ambil screenshot layar baru Fase 16 (Home kartu latihan, layar Latihan baru, BottomNav FAB) di perangkat fisik → tempel ke `docs/brand/` atau folder T16.9 → centang T16.9 & tutup Fase 16 (ganti status ROADMAP/STATUS jadi ✅ Selesai 9/9). **Setelah itu:** mulai **Fase 17 — Live Update Notification** (rencana sudah disetujui pemilik 2026-12-10, belum ada kode ditulis): [phase/phase17-live-update-notification/PHASE-PLAN.md](phase/phase17-live-update-notification/PHASE-PLAN.md).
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
| 16 | Latihan — rekomendasi & pengingat (coach) | Berjalan (8/9; T16.9 blocked — screenshot) | [PHASE-PLAN](phase/phase16-training-coach/PHASE-PLAN.md) |
| 17 | Live Update Notification (rekaman ride) | Belum mulai (0/4), menunggu Fase 16 | [PHASE-PLAN](phase/phase17-live-update-notification/PHASE-PLAN.md) |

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
