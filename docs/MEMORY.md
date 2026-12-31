# MEMORY — status proyek (mulai di sini)

**Diperbarui:** 2026-12-31 · Perbarui file ini setiap task selesai ([core/10-FEATURE-CHECKLIST.md](core/10-FEATURE-CHECKLIST.md)).

## Lanjut dari sini
- **Branch kerja:** `development`. `main` khusus rilis stabil, sekarang di 0.14.0 (D-200, lihat `CLAUDE.md` §"Strategi branch"). `main` diproteksi di GitHub, rilis lewat PR `development` → `main` (D-313).
- **Rilis terakhir:** 0.14.0 (beta), 2026-12-30, skema DB v18 · [GitHub Releases](https://github.com/wahyurama-creator/Ridecomp/releases) · [Release notes](releases/RELEASE-NOTES-0.14.0.md).
- **Task sebelumnya:** Fase 34 redesign kartu share, T34.1 sampai T34.9 selesai 2026-12-28 ([Status](phase/phase34-redesign-kartu-share/STATUS.md)).
- **Task terakhir:** Fase 35 redesign segmen dan bottom nav ([Status](phase/phase35-redesign-segmen/STATUS.md)) serta Fase 36 modernisasi halaman ([Status](phase/phase36-modernisasi-halaman/STATUS.md)), selesai 2026-12-28.
- **Task terbaru:** T36.10 bug yang tersisa, diterima 2026-12-28 ([Report](phase/phase36-modernisasi-halaman/T36.10-bug-tersisa/REPORT.md)). Lalu T32.5 jalan putus di batas petak (laporan pengguna, Gresik), diterima 2026-12-28 ([Report](phase/phase32-road-direction/T32.5-batas-petak/REPORT.md)). Sesudahnya T32.6 sambungan jalan pendek yang hilang: diterima 2026-12-28 ([Report](phase/phase32-road-direction/T32.6-sambungan-pendek/REPORT.md)). Lalu T32.7 arah bundaran: diterima 2026-12-29 ([Report](phase/phase32-road-direction/T32.7-arah-bundaran/REPORT.md)). Fase 32 selesai.
- **Fase terakhir:** Fase 41 mesin rute lebih pintar (D-319 sampai D-331) selesai, T41.5 diterima 2026-12-30 ([Status](phase/phase41-mesin-rute/STATUS.md) · [Laporan uji](phase/phase41-mesin-rute/T41.5-uji-menyeluruh/REPORT.md)). T41.6 dibatalkan (D-323). Bug sungai di peta offline (T27.9) diterima 2026-12-29. Temuan yang masih terbuka: rute lama tanpa data tanjakan ([T41.2](phase/phase41-mesin-rute/T41.2-tanjakan/BUGS.md) nomor 6), angka jalur balik saat ride ([T41.5](phase/phase41-mesin-rute/T41.5-uji-menyeluruh/BUGS.md) nomor 7), peta layar penuh di layar mendatar ([T41.8](phase/phase41-mesin-rute/T41.8-panel-geser/BUGS.md) nomor 10). Daftar koreksi arah dibuat ulang setiap paket peta dibuat ulang ([Cara](../scripts/maps/README.md)).
- **Sesudah Fase 41:** T10.22 riwayat ride hilang (laporan pengguna, D-332) dan T31.7 simpan file GPX dari halaman rute (D-333), keduanya diterima 2026-12-30 ([Report](phase/phase10-beta-release/T10.22-riwayat-hilang/REPORT.md) · [Report](phase/phase31-route-builder/T31.7-simpan-gpx-rute/REPORT.md)). Penyebab pasti di HP pelapor belum diketahui. Dua temuan peta masih terbuka ([Bugs](phase/phase31-route-builder/T31.7-simpan-gpx-rute/BUGS.md) 3 dan 4).
- **Sesudahnya:** Fase 37 lanjutkan ride (D-342 sampai D-353, skema DB v19) selesai, T37.5 diterima 2026-12-31, belum dirilis ([Status](phase/phase37-lanjutkan-ride/STATUS.md) · [Laporan uji](phase/phase37-lanjutkan-ride/T37.5-uji-menyeluruh/REPORT.md)). Sebelum rilis: coba sekali kiriman ulang ke Strava dengan akun pemilik, MobSF, dan cek versi dependency.
- **Task berikutnya:** Fase 38 akurasi sensor, T38.7 ukur ulang dan uji menyeluruh ([rencana](phase/phase38-akurasi-sensor/PHASE-PLAN.md)). T38.6 kalibrasi nol diterima 2027-01-01, belum teruji dengan power meter asli (D-372, [laporan](phase/phase38-akurasi-sensor/T38.6-kalibrasi-nol/REPORT.md)). T38.5 jenis ban, CdA, dan keliling roda diterima 2027-01-01 (D-371, [laporan](phase/phase38-akurasi-sensor/T38.5-ban-cda-roda/REPORT.md)). T38.4 angin diukur 2027-01-01 dan tidak dibuat: rata-rata ride tidak jadi lebih tepat (D-370, [laporan](phase/phase38-akurasi-sensor/T38.4-angin/REPORT.md)). T38.3c ketinggian dan tanjakan selesai 2027-01-01: di atas permukaan laut, tanjakan 1,0 % di bawah Garmin, dari 7,8 % (D-369, [laporan](phase/phase38-akurasi-sensor/T38.3c-ketinggian/REPORT.md)). T38.3b POWER EST selesai 2027-01-01: rata-rata yang tampil meleset 9,0 % di ride perbaikan, dari 16,2 % (D-368, [laporan](phase/phase38-akurasi-sensor/T38.3b-power-est/REPORT.md)). T38.3e kalori, auto-pause, dan beban latihan selesai 2027-01-01 (D-366, D-367, [laporan](phase/phase38-akurasi-sensor/T38.3e-kalori-auto-pause/REPORT.md)). T38.3d rekor dan angka ringkasan diterima 2027-01-01 (D-365, [laporan](phase/phase38-akurasi-sensor/T38.3d-rekor-ringkasan/REPORT.md)). T38.3f memilih sensor di keramaian diterima 2026-12-31 (D-361, D-362, D-364, [laporan](phase/phase38-akurasi-sensor/T38.3f-sensor-keramaian/REPORT.md)). T38.3 data sensor diterima 2026-12-31 ([laporan](phase/phase38-akurasi-sensor/T38.3-data-sensor/REPORT.md)). T38.2 diterima 2026-12-31: 24 temuan sensor dan rumus, semua diperbaiki kecuali #12 (D-356 sampai D-359, [laporan](phase/phase38-akurasi-sensor/T38.2-audit-sensor/REPORT.md)). Pemilik tidak punya sensor sepeda, jadi semua diuji dengan data buatan dan data publik (D-354). T38.1 diterima 2026-12-31: rata-rata POWER EST yang tampil meleset 24,5 % di ride uji, targetnya 8 % (D-355, [laporan](phase/phase38-akurasi-sensor/T38.1-alat-ukur/REPORT.md)). Lalu Fase 39 dan 40 (D-314). Fase 40 tidak boleh dikoding sebelum pemilik mencabut batas PRD §4.4. Fase 33 selesai ([Status](phase/phase33-tampilan-pembaruan-widget-notifikasi/STATUS.md)). **Jangan merilis versi tanpa perintah pemilik** (2026-12-27). Verifikasi merek di Google dengan alamat `github.io` ditolak. Situs pindah ke `ridecomp.ai.id` 2026-12-30 (D-334); verifikasi dikirim ulang hari itu dan sedang ditinjau ([Report](phase/phase30-gdrive-backup/T30.5-domain-sendiri/REPORT.md)). File `CNAME`, serta file dan tag Search Console di `gh-pages`, jangan dihapus. Landing page baru tayang di sana sejak 2026-12-30 (T30.6, D-335, [Report](phase/phase30-gdrive-backup/T30.6-landing-page/REPORT.md)). Sumbernya di `site/`. Workflow `landing-page.yml` baru aktif setelah masuk `main` di rilis berikutnya; periksa jalannya yang pertama. Perbaikan di HP (T30.8), lalu pembukaan baru, roadmap, gambar pratinjau, dan README (T30.9, D-340, D-341) selesai dan diterima 2026-12-30 ([Report](phase/phase30-gdrive-backup/T30.8-perbaikan-landing-page/REPORT.md) · [Report](phase/phase30-gdrive-backup/T30.9-pembukaan-roadmap/REPORT.md)). PR kontributor luar: #17 peta seluruh dunia ditahan pemilik (nanti per wilayah), #18 impor Komoot ditutup 2026-12-30. Setiap ada fase atau rilis baru, isi `site/roadmap.json` lalu bangun ulang situs.
- **Pekerjaan alat build:** update Kotlin 2.5, Compose BOM 2026.12, Lifecycle 2.11.1, OkHttp 5, ktlint 15 (D-270, dicek 2026-12-30).
- **Perlu HP fisik:** T28.2 uji baterai ride panjang, ride sungguhan di rute buatan sendiri, sensor BLE sungguhan.
- **Belum dicek pemilik:** T26.1, T26.2, T27.1, T28.0, T28.1, T29.3 (di-merge atas delegasi).
- **Ditunda:** T1.16 Baseline Profile, T12.4 Wear OS, T12.5c. Fase 6 dan 25 belum mulai. Fase 24 dibatalkan (D-219).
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
| 10 | Rilis beta & masukan pengguna (termasuk Fase 8) | Selesai (11/11) | [STATUS](phase/phase10-beta-release/STATUS.md) |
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
| 27 | Peta lanjutan | Selesai (10/10) | [PHASE-PLAN](phase/phase27-advanced-maps/PHASE-PLAN.md) · [STATUS](phase/phase27-advanced-maps/STATUS.md) |
| 28 | Baterai adaptif ride panjang | Berjalan (2/3) | [PHASE-PLAN](phase/phase28-adaptive-battery/PHASE-PLAN.md) · [STATUS](phase/phase28-adaptive-battery/STATUS.md) |
| 29 | Analisis lanjutan | Selesai (5/5, Phase Gate belum) | [PHASE-PLAN](phase/phase29-advanced-analysis/PHASE-PLAN.md) · [STATUS](phase/phase29-advanced-analysis/STATUS.md) |
| 30 | Backup otomatis Google Drive | Selesai (5/5) | [PHASE-PLAN](phase/phase30-gdrive-backup/PHASE-PLAN.md) · [STATUS](phase/phase30-gdrive-backup/STATUS.md) |
| 31 | Buat rute sendiri | Selesai (7/7) | [PHASE-PLAN](phase/phase31-route-builder/PHASE-PLAN.md) · [STATUS](phase/phase31-route-builder/STATUS.md) |
| 32 | Perbaikan arah jalan satu arah | Selesai (7/7) | [PHASE-PLAN](phase/phase32-road-direction/PHASE-PLAN.md) · [STATUS](phase/phase32-road-direction/STATUS.md) |
| 33 | Tampilan pembaruan, widget, dan notifikasi | Selesai (7/7) | [PHASE-PLAN](phase/phase33-tampilan-pembaruan-widget-notifikasi/PHASE-PLAN.md) · [STATUS](phase/phase33-tampilan-pembaruan-widget-notifikasi/STATUS.md) |
| 34 | Redesign kartu share | Selesai (9/9) | [PHASE-PLAN](phase/phase34-redesign-kartu-share/PHASE-PLAN.md) · [STATUS](phase/phase34-redesign-kartu-share/STATUS.md) |
| 35 | Redesign segmen dan bottom nav | Selesai (3/3) | [PHASE-PLAN](phase/phase35-redesign-segmen/PHASE-PLAN.md) · [STATUS](phase/phase35-redesign-segmen/STATUS.md) |
| 36 | Modernisasi halaman | Selesai (10/10) | [PHASE-PLAN](phase/phase36-modernisasi-halaman/PHASE-PLAN.md) · [STATUS](phase/phase36-modernisasi-halaman/STATUS.md) |
| 37 | Lanjutkan ride | Selesai (5/5), belum dirilis | [PHASE-PLAN](phase/phase37-lanjutkan-ride/PHASE-PLAN.md) · [STATUS](phase/phase37-lanjutkan-ride/STATUS.md) |
| 38 | Akurasi sensor | Berjalan (11/12) | [PHASE-PLAN](phase/phase38-akurasi-sensor/PHASE-PLAN.md) · [STATUS](phase/phase38-akurasi-sensor/STATUS.md) |
| 39 | Event aplikasi | Belum mulai (0/7), rencana menunggu persetujuan | [PHASE-PLAN](phase/phase39-event-aplikasi/PHASE-PLAN.md) · [STATUS](phase/phase39-event-aplikasi/STATUS.md) |
| 40 | Live GPS lewat web | Belum mulai (0/9), rencana menunggu persetujuan | [PHASE-PLAN](phase/phase40-live-gps/PHASE-PLAN.md) · [STATUS](phase/phase40-live-gps/STATUS.md) |
| 41 | Mesin rute lebih pintar | Selesai (8/8) | [PHASE-PLAN](phase/phase41-mesin-rute/PHASE-PLAN.md) · [STATUS](phase/phase41-mesin-rute/STATUS.md) |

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
