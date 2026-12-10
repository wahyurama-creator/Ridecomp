# MEMORY — status proyek (mulai di sini)

**Diperbarui:** 2026-12-10 (T17.2 selesai) · Perbarui file ini setiap task selesai ([core/10-FEATURE-CHECKLIST.md](core/10-FEATURE-CHECKLIST.md)).

## Cara baca docs ini
1. Baca file ini dulu.
2. Cek **fase aktif** (di bawah).
3. Buka HANYA [`core/`](core) (aturan wajib dan spesifikasi lintas fase) + folder `docs/phase/phaseXX-aktif/` (fase yang sedang berjalan: `PHASE-PLAN.md`, `STATUS.md`, folder task).
4. JANGAN buka folder fase lain kecuali ada link eksplisit dari dalam fase aktif atau dari file ini (misal `Depends on` ke task fase sebelumnya).
Peta lengkap: [INDEX.md](INDEX.md).

## Posisi saat ini
- **Rilis terakhir:** **0.10.2** (beta), 2026-11-22 · [GitHub Releases](https://github.com/wahyurama-creator/Ridecomp/releases). Skema DB **v11** (belum dirilis; v10 masih yang terakhir dirilis publik).
- **Fase selesai:** 0–5, 7, 9, 10 (rilis beta & masukan pengguna, termasuk Fase 8), 11, 12 (5/7, sisanya ditunda), 13, 14 (device verification dilewati, D-153), dan **16** (coach latihan — ditutup tanpa screenshot layar baru, D-171). Ringkasan: [core/06-ROADMAP.md](core/06-ROADMAP.md).
- **Fase aktif:** **Fase 17 — Live Update Notification (rekaman ride)** (2/4 task selesai). Rencana: [phase/phase17-live-update-notification/PHASE-PLAN.md](phase/phase17-live-update-notification/PHASE-PLAN.md).
- **Task terakhir:** **T17.2 — Redesign `RecordingNotification.kt`** (branch `feature/T17.2-redesign-recording-notification`, belum di-merge) — `build()` kini memakai `NotificationCompat.ProgressStyle` (1 `Segment` berwarna oranye brand, ikon sepeda yang mengikuti posisi progress, ikon awal/akhir segmen; progress generik wrap tiap 1 jam waktu bergerak via `NotificationProgress.segmentProgress` baru di `:core`/`NotificationProgressConfig`), plus `setRequestPromotedOngoing(true)` untuk promosi Android 16+. Semua fungsi lama (judul per status, data, Pause/Resume, incident, channel) **tidak berubah**. **Temuan penting (D-173):** warna & ikon dikonfirmasi *tidak terlihat* di Android 15 (realme RMX3830) **maupun** Android 11 (vivo 1904, Funtouch OS) — `dumpsys` menunjukkan data extras benar, tapi rendering kaya `ProgressStyle` baru didukung System UI Android 16+; bukan bug, keterbatasan platform dikonfirmasi di 2 versi/OEM berbeda. Pemilik memilih tetap menyimpan kode ini (tanpa biaya, otomatis aktif di Android 16+). **Temuan kedua (D-174, lihat `BUGS.md`):** mode layar mati (`ScreenMode.OFF`) tidak menampilkan notifikasi di lock screen pada device dengan setting sistem Android "Hide silent notifications on lock screen" aktif — akar masalah setting privasi device-wide, bukan bug; tidak diperbaiki karena satu-satunya fix (notifikasi tidak-silent) melanggar BAT-06. 7 unit test baru (`NotificationProgressTest`), semua lint/detekt/test lulus. [Report](phase/phase17-live-update-notification/T17.2-redesign-recording-notification/REPORT.md).
- **Task berikutnya:** **T17.3 — Verifikasi & uji perangkat** (di-skip sementara atas keputusan pemilik 2026-12-10, belum dikerjakan): device/Android lama (API 26, build release), battery mode (SAVER/CRITICAL/EMERGENCY), incident countdown/alerted/safe, mode layar mati, dan **terutama** tampilan nyata warna/ikon + promosi Android 16+ (D-173 masih terbuka). Butuh device/emulator API 36 — **jangan install emulator Android di laptop pemilik tanpa tanya dulu**: pemilik eksplisit minta jangan, karena bikin laptop lag. Rencana lengkap: [phase/phase17-live-update-notification/PHASE-PLAN.md](phase/phase17-live-update-notification/PHASE-PLAN.md).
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
| 17 | Live Update Notification (rekaman ride) | Berjalan (2/4) | [PHASE-PLAN](phase/phase17-live-update-notification/PHASE-PLAN.md) |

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
