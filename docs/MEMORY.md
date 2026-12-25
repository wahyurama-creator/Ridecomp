# MEMORY — status proyek (mulai di sini)

**Diperbarui:** 2026-12-25 · Perbarui file ini setiap task selesai ([core/10-FEATURE-CHECKLIST.md](core/10-FEATURE-CHECKLIST.md)).

## Lanjut dari sini
- **Branch kerja:** `development`. `main` khusus rilis stabil dan berhenti di T21.2 (D-200, lihat `CLAUDE.md` §"Strategi branch").
- **Rilis terakhir:** 0.11.0 (beta), 2026-12-11, skema DB v11 · [GitHub Releases](https://github.com/wahyurama-creator/Ridecomp/releases) · [Release notes](releases/RELEASE-NOTES-0.11.0.md). `development` memakai skema **v18**.
- **Belum dirilis:** Fase 21, 22, 23, 26–29, 31, T10.16–T10.18, T16.12.
- **Task terakhir:** T10.17 jenis sepeda aktif untuk Latihan, diterima pemilik 2026-12-25 ([Report](phase/phase10-beta-release/T10.17-jenis-sepeda-aktif/REPORT.md)). Tidak ada bug berstatus open di `BUGS.md` mana pun.
- **Sedang direview:** T10.18 lisensi lengkap dan README bergambar ([Report](phase/phase10-beta-release/T10.18-lisensi-readme/REPORT.md)).
- **Task berikutnya:** persiapan rilis 0.12.0.
- **Wajib sebelum rilis:** satu Phase Gate gabungan untuk semua yang belum dirilis: CVE, lisensi, update tooling build (temuan High/Critical sejak Fase 23), MobSF, tinjauan threat model, uji upgrade dari 0.11.0 (DB v11 ke v18), uji HP fisik. Tanggal dan versi di [PRIVACY](releases/PRIVACY.md) ikut diperbarui saat rilis.
- **Perlu HP fisik:** T28.2 uji baterai ride panjang, ride sungguhan di rute buatan sendiri, sensor BLE sungguhan.
- **Belum dicek pemilik:** T26.1, T26.2, T27.1, T28.0, T28.1, T29.3 (di-merge atas delegasi).
- **Ditunda:** T1.16 Baseline Profile, T12.4 Wear OS, T12.5c. Fase 6, 25, dan 30 belum mulai. Fase 24 dibatalkan (D-219).
- **Kesepakatan kerja:** ① Rencana → ①b mockup UI bila menyentuh tampilan → ② kode + test → ③ review → ④ uji emulator/HP → ⑤ Feature Report → diterima pemilik → merge. Keputusan praktis didelegasikan ke agent dan dicatat di [DECISIONS](reports/DECISIONS.md). Push, akun baru, layanan berbayar, dependency baru, dan unggah paket data ke GitHub harus ditanyakan dulu.
- **Analytics:** Firebase/SDK analytics pihak ketiga tetap dilarang (DEP-03/SUP-09).
- Catatan status lama: [reports/HISTORY.md](reports/HISTORY.md) (tidak perlu dibaca untuk mulai bekerja).

## Cara baca docs ini
1. Baca file ini dulu.
2. Cek **fase aktif** (di bawah).
3. Buka HANYA [`core/`](core) (aturan wajib dan spesifikasi lintas fase) + folder `docs/phase/phaseXX-aktif/` (fase yang sedang berjalan: `PHASE-PLAN.md`, `STATUS.md`, folder task).
4. JANGAN buka folder fase lain kecuali ada link eksplisit dari dalam fase aktif atau dari file ini (misal `Depends on` ke task fase sebelumnya).
Peta lengkap: [INDEX.md](INDEX.md).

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
| 10 | Rilis beta & masukan pengguna (termasuk Fase 8) | 9/10, T10.18 direview | [STATUS](phase/phase10-beta-release/STATUS.md) |
| 11 | Analisa ride, usaha terbaik, tema & peta offline | Selesai (15/15) | [STATUS](phase/phase11-ux-analysis-maps/STATUS.md) |
| 12 | Detak jantung dari smartwatch | Ditutup (5/7; T12.4 & T12.5c ditunda) | [STATUS](phase/phase12-smartwatch-hr/STATUS.md) |
| 13 | Tampilan responsif layar kecil | Selesai (8/8; rilis gabungan 0.10.0, D-147) | [STATUS](phase/phase13-small-screen/STATUS.md) |
| 14 | Akurasi perhitungan fisik (power, kecepatan) | Selesai (2/2; verifikasi ride nyata dilewati, D-152, D-153) | [STATUS](phase/phase14-physics-accuracy/STATUS.md) |
| 15 | Strava webhook & deauthorization | Selesai (2/2) | [STATUS](phase/phase15-strava-webhook/STATUS.md) |
| 16 | Latihan — rekomendasi & pengingat (coach) | Selesai (9/9; ditutup tanpa screenshot, D-171) | [PHASE-PLAN](phase/phase16-training-coach/PHASE-PLAN.md) |
| 17 | Live Update Notification (rekaman ride) | Ditutup (3/4; T17.3 di-skip total, D-176) | [PHASE-PLAN](phase/phase17-live-update-notification/PHASE-PLAN.md) |
| 18 | Redesign UI (Riwayat, Latihan, Rute, Setelan) | Selesai total (4/4 + revisi lanjutan) | [PHASE-PLAN](phase/phase18-ui-redesign/PHASE-PLAN.md) |
| 19 | Halaman peta detail interaktif | Selesai (4/4, di `main`, regression check lulus) | [PHASE-PLAN](phase/phase19-map-detail/PHASE-PLAN.md) · [STATUS](phase/phase19-map-detail/STATUS.md) |
| 20 | Redesign layar ride & ikon Play tab Ride | Selesai (2/2, di `main`, regression check lulus) | [PHASE-PLAN](phase/phase20-ride-screen-redesign/PHASE-PLAN.md) · [STATUS](phase/phase20-ride-screen-redesign/STATUS.md) |
| 21 | Bantuan saat ride | Selesai total (5/5, T21.3–T21.4 baru di `development`, mockup T21.0 disetujui pemilik) | [PHASE-PLAN](phase/phase21-ride-assist/PHASE-PLAN.md) · [STATUS](phase/phase21-ride-assist/STATUS.md) |
| 22 | Setelah ride | Selesai total (6/6), di `development` | [PHASE-PLAN](phase/phase22-post-ride/PHASE-PLAN.md) · [STATUS](phase/phase22-post-ride/STATUS.md) |
| 23 | Workout terstruktur | Selesai (7/7), di `development`; Phase Gate sebagian | [PHASE-PLAN](phase/phase23-structured-workout/PHASE-PLAN.md) · [STATUS](phase/phase23-structured-workout/STATUS.md) |
| 24 | Integrasi intervals.icu | Dibatalkan pemilik (D-219) | [PHASE-PLAN](phase/phase24-intervals-icu/PHASE-PLAN.md) · [STATUS](phase/phase24-intervals-icu/STATUS.md) |
| 25 | BLE sosial | Dijadwalkan, belum mulai (kerangka awal) | [PHASE-PLAN](phase/phase25-ble-social/PHASE-PLAN.md) · [STATUS](phase/phase25-ble-social/STATUS.md) |
| 26 | Cuaca | Selesai (4/4), di `development`; Phase Gate belum | [PHASE-PLAN](phase/phase26-weather/PHASE-PLAN.md) · [STATUS](phase/phase26-weather/STATUS.md) |
| 27 | Peta lanjutan | Selesai (7/7), di `development` | [PHASE-PLAN](phase/phase27-advanced-maps/PHASE-PLAN.md) · [STATUS](phase/phase27-advanced-maps/STATUS.md) |
| 28 | Baterai adaptif ride panjang | Berjalan (2/3) | [PHASE-PLAN](phase/phase28-adaptive-battery/PHASE-PLAN.md) · [STATUS](phase/phase28-adaptive-battery/STATUS.md) |
| 29 | Analisis lanjutan | Selesai (5/5, Phase Gate belum) | [PHASE-PLAN](phase/phase29-advanced-analysis/PHASE-PLAN.md) · [STATUS](phase/phase29-advanced-analysis/STATUS.md) |
| 30 | Backup otomatis Google Drive | Dijadwalkan, belum mulai (kerangka awal) | [PHASE-PLAN](phase/phase30-gdrive-backup/PHASE-PLAN.md) · [STATUS](phase/phase30-gdrive-backup/STATUS.md) |
| 31 | Buat rute sendiri | Selesai (6/6), di `development` | [PHASE-PLAN](phase/phase31-route-builder/PHASE-PLAN.md) · [STATUS](phase/phase31-route-builder/STATUS.md) |

## Setup di device baru
1. `git clone https://github.com/wahyurama-creator/Ridecomp.git` (atau `git pull`), lalu `git switch development`.
2. JDK **21** + Android SDK (API 37). `./gradlew assembleDebug` harus berhasil.
3. `git config core.hooksPath scripts/git-hooks` (cek secret sebelum commit).
4. Baca berurutan: [`../CLAUDE.md`](../CLAUDE.md) → file ini → [`core/`](core) (aturan wajib) → folder fase aktif.
5. Dengan Claude Code: *"Baca CLAUDE.md dan docs/MEMORY.md, lalu kerjakan task berikutnya. Tampilkan rencananya dulu."*

## Alur setiap task (ringkas)
Branch `feature/<TaskID>-<slug>` → rencana disetujui pemilik → kode + test → `./gradlew ktlintCheck detekt lint test koverVerify assembleDebug :app:assembleRelease` → uji perangkat (HP low-end, build rilis untuk performa) → `T<id>/REPORT.md` di folder fasenya → keputusan baru di `reports/DECISIONS.md` → perbarui `phaseXX/STATUS.md` dan file ini → `scripts/check-docs-links.sh` + `scripts/check-status-sync.py` → review agent → merge `--no-ff` ke `development`.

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
