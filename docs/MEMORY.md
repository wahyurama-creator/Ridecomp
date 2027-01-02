# MEMORY — status proyek (mulai di sini)

**Diperbarui:** 2027-01-02 · Perbarui file ini setiap task selesai ([core/10-FEATURE-CHECKLIST.md](core/10-FEATURE-CHECKLIST.md)).

## Lanjut dari sini
- **Branch kerja:** `development`. `main` khusus rilis stabil, sekarang di 0.14.0 (D-200, lihat `CLAUDE.md` §"Strategi branch"). `main` diproteksi di GitHub, rilis lewat PR `development` → `main` (D-313).
- **Rilis terakhir:** 0.14.0 (beta), 2026-12-30, skema DB v18 · [GitHub Releases](https://github.com/wahyurama-creator/Ridecomp/releases) · [Release notes](releases/RELEASE-NOTES-0.14.0.md).
- **Task sebelumnya:** Fase 34 redesign kartu share, T34.1 sampai T34.9 selesai 2026-12-28 ([Status](phase/phase34-redesign-kartu-share/STATUS.md)).
- **Task terakhir:** Fase 35 redesign segmen dan bottom nav ([Status](phase/phase35-redesign-segmen/STATUS.md)) serta Fase 36 modernisasi halaman ([Status](phase/phase36-modernisasi-halaman/STATUS.md)), selesai 2026-12-28.
- **Task terbaru:** T36.10 bug yang tersisa, diterima 2026-12-28 ([Report](phase/phase36-modernisasi-halaman/T36.10-bug-tersisa/REPORT.md)). Lalu T32.5 jalan putus di batas petak (laporan pengguna, Gresik), diterima 2026-12-28 ([Report](phase/phase32-road-direction/T32.5-batas-petak/REPORT.md)). Sesudahnya T32.6 sambungan jalan pendek yang hilang: diterima 2026-12-28 ([Report](phase/phase32-road-direction/T32.6-sambungan-pendek/REPORT.md)). Lalu T32.7 arah bundaran: diterima 2026-12-29 ([Report](phase/phase32-road-direction/T32.7-arah-bundaran/REPORT.md)). Fase 32 selesai.
- **Fase terakhir:** Fase 41 mesin rute lebih pintar (D-319 sampai D-331) selesai, T41.5 diterima 2026-12-30 ([Status](phase/phase41-mesin-rute/STATUS.md) · [Laporan uji](phase/phase41-mesin-rute/T41.5-uji-menyeluruh/REPORT.md)). T41.6 dibatalkan (D-323). Bug sungai di peta offline (T27.9) diterima 2026-12-29. Temuan yang masih terbuka: angka jalur balik saat ride ([T41.5](phase/phase41-mesin-rute/T41.5-uji-menyeluruh/BUGS.md) nomor 7). Daftar koreksi arah dibuat ulang setiap paket peta dibuat ulang ([Cara](../scripts/maps/README.md)).
- **Sesudah Fase 41:** T10.22 riwayat ride hilang (laporan pengguna, D-332) dan T31.7 simpan file GPX dari halaman rute (D-333), keduanya diterima 2026-12-30 ([Report](phase/phase10-beta-release/T10.22-riwayat-hilang/REPORT.md) · [Report](phase/phase31-route-builder/T31.7-simpan-gpx-rute/REPORT.md)). Penyebab pasti di HP pelapor belum diketahui. Satu temuan peta masih terbuka ([Bugs](phase/phase31-route-builder/T31.7-simpan-gpx-rute/BUGS.md) 3).
- **Sesudahnya:** Fase 37 lanjutkan ride (D-342 sampai D-353, skema DB v19) selesai, T37.5 diterima 2026-12-31, belum dirilis ([Status](phase/phase37-lanjutkan-ride/STATUS.md) · [Laporan uji](phase/phase37-lanjutkan-ride/T37.5-uji-menyeluruh/REPORT.md)). Sebelum rilis: coba sekali kiriman ulang ke Strava dengan akun pemilik, MobSF, dan cek versi dependency.
- **Terakhir:** Fase 38 akurasi sensor (D-354 sampai D-373, skema DB v20) selesai 2027-01-01, belum dirilis ([Status](phase/phase38-akurasi-sensor/STATUS.md) · [Laporan uji](phase/phase38-akurasi-sensor/T38.7-uji-menyeluruh/REPORT.md)). POWER EST yang tampil meleset 7,2 % di ride uji, dari 24,5 %. 22 dari 40 ride masuk 10 %, targetnya 24. T38.3e sampai T38.7 diputuskan agent selama pemilik tidur, termasuk mockup T38.5 dan T38.6 yang belum dilihat pemilik. Sensor Bluetooth asli belum pernah dipakai menguji. Catatan rilis wajib menyebut: rekor ride lama dihitung ulang (D-365), dan ride baru menunjukkan tanjakan sekitar 12 % lebih tinggi dari ride lama di jalan yang sama (D-369).
- **Task berikutnya:** Fase 39 badge dan event (D-374 sampai D-437, skema DB v22) selesai, belum dirilis ([Status](phase/phase39-event-aplikasi/STATUS.md) · [Laporan uji](phase/phase39-event-aplikasi/T39.9-uji-menyeluruh/REPORT.md)). T39.9 diterima 2027-01-02. T10.25 empat bug sebelum rilis selesai ([Report](phase/phase10-beta-release/T10.25-bug-sebelum-rilis/REPORT.md)). Rilis 0.15.0 ditahan pemilik (2027-01-02), jangan dirilis tanpa perintah baru; persiapannya di branch `feature/T10.26-persiapan-rilis`. Rekaman ride asli untuk testing ada di `data-lokal/ride/` ([07-TEST-PLAN](core/07-TEST-PLAN.md) §2b). T10.28 tanjakan pelan (D-444 sampai D-446) selesai dan diterima 2027-01-02 ([Report](phase/phase10-beta-release/T10.28-tanjakan-pelan/REPORT.md)). T10.31 satu APK, halaman cara pasang, dan pembuka landing page baru (D-447 sampai D-449) diterima 2027-01-02 ([Report](phase/phase10-beta-release/T10.31-satu-apk/REPORT.md)); situsnya belum diunggah. T10.29 redup otomatis (D-450) dan T10.30 kunci layar (D-451) diterima 2027-01-02 ([Report](phase/phase10-beta-release/T10.29-redup-otomatis/REPORT.md) · [Report](phase/phase10-beta-release/T10.30-kunci-layar/REPORT.md)). T10.30 juga memperbaiki SOS yang terpicu sentuhan sekilas, ada di rilis sejak 0.9.0. T10.32 ubah ride (judul, sepeda, catatan, D-452, D-454, skema DB v23) selesai, menunggu persetujuan pemilik ([Report](phase/phase10-beta-release/T10.32-ubah-ride/REPORT.md)), ikut 0.15.0. HR lewat Health Connect sesudah rilis (D-453). Peta Kabut ditunda sampai sesudahnya (D-442). Event Ramadan mulai 8 Februari 2027 dan butuh rilis sebelum itu, hanya atas perintah pemilik; langkahnya di laporan uji §7. T10.24 backup ke file (D-438 sampai D-440) diterima 2027-01-02 ([Report](phase/phase10-beta-release/T10.24-backup-ditinggal/REPORT.md)). T39.8b isi event Ramadan (8 Feb sampai 9 Mar) dan Lebaran (9 sampai 16 Mar) diterima 2027-01-01 ([Report](phase/phase39-event-aplikasi/T39.8b-ramadan-lebaran/REPORT.md)). Belum diunggah: unggah sekitar 25 Jan atas izin pemilik, cocokkan tanggal sesudah sidang isbat. T39.11 streak di widget diterima 2027-01-01 ([Report](phase/phase39-event-aplikasi/T39.11-streak-widget/REPORT.md)). T39.7 misi mingguan diterima 2027-01-01 ([Report](phase/phase39-event-aplikasi/T39.7-misi-mingguan/REPORT.md)): satu misi dari tiga pilihan, di halaman Badge dan lembar streak. T39.10c template dan skrip kota diterima 2027-01-01 ([Report](phase/phase39-event-aplikasi/T39.10c-template-kota/REPORT.md)): `scripts/kota.py`, panduan di `site/kota-sumber/README.md`. T39.10b tampilan badge daerah diterima 2027-01-01 ([Report](phase/phase39-event-aplikasi/T39.10b-tampilan-daerah/REPORT.md)). T39.10a mesin dan isi Semarang diterima 2027-01-01 ([Report](phase/phase39-event-aplikasi/T39.10a-mesin-daerah/REPORT.md)). Daftar kota siap di `site/cities` tapi belum diunggah: diunggah dekat rilis, atas izin pemilik. T39.6b kartu share event diterima 2027-01-01 ([Report](phase/phase39-event-aplikasi/T39.6b-kartu-event/REPORT.md)). T39.8a template dan skrip event (`scripts/event.py`, [panduan](../site/event-sumber/README.md)) diterima 2027-01-01 ([Report](phase/phase39-event-aplikasi/T39.8a-template-event/REPORT.md)). T39.6a kartu streak dan event di Beranda, tantangan, badge event, dan sakelar di Setelan diterima 2027-01-01 ([Report](phase/phase39-event-aplikasi/T39.6a-event-beranda/REPORT.md)). T39.5 mesin event diterima 2027-01-01 ([Report](phase/phase39-event-aplikasi/T39.5-mesin-event/REPORT.md)). T39.12 notifikasi pengingat streak diterima 2027-01-01 ([Report](phase/phase39-event-aplikasi/T39.12-notifikasi-streak/REPORT.md)). T39.4 setelah ride (streak, buka medali, "Sedikit lagi", kartu share badge) diterima 2027-01-01 ([Report](phase/phase39-event-aplikasi/T39.4-setelah-ride/REPORT.md)). Fase 39 badge dan event (D-374 sampai D-422, skema DB v22, [Rencana](phase/phase39-event-aplikasi/PHASE-PLAN.md)). T39.3 halaman Badge dan Paspor diterima 2027-01-01 ([Report](phase/phase39-event-aplikasi/T39.3-halaman-badge/REPORT.md)). Rencana dan mockup T39.1 disetujui pemilik 2027-01-01 ([Report](phase/phase39-event-aplikasi/T39.1-mockup-badge-event/REPORT.md)). Rilisnya perlu keluar sebelum 8 Februari (Ramadan), atas perintah pemilik. Lalu Fase 40 (D-314). Fase 40 tidak boleh dikoding sebelum pemilik mencabut batas PRD §4.4. Fase 33 selesai ([Status](phase/phase33-tampilan-pembaruan-widget-notifikasi/STATUS.md)). **Jangan merilis versi tanpa perintah pemilik** (2026-12-27). Verifikasi merek di Google dengan alamat `github.io` ditolak. Situs pindah ke `ridecomp.ai.id` 2026-12-30 (D-334); verifikasi dikirim ulang hari itu dan sedang ditinjau ([Report](phase/phase30-gdrive-backup/T30.5-domain-sendiri/REPORT.md)). File `CNAME`, serta file dan tag Search Console di `gh-pages`, jangan dihapus. Landing page baru tayang di sana sejak 2026-12-30 (T30.6, D-335, [Report](phase/phase30-gdrive-backup/T30.6-landing-page/REPORT.md)). Sumbernya di `site/`. Workflow `landing-page.yml` baru aktif setelah masuk `main` di rilis berikutnya; periksa jalannya yang pertama. Perbaikan di HP (T30.8), lalu pembukaan baru, roadmap, gambar pratinjau, dan README (T30.9, D-340, D-341) selesai dan diterima 2026-12-30 ([Report](phase/phase30-gdrive-backup/T30.8-perbaikan-landing-page/REPORT.md) · [Report](phase/phase30-gdrive-backup/T30.9-pembukaan-roadmap/REPORT.md)). PR kontributor luar: #17 peta seluruh dunia ditahan pemilik (nanti per wilayah), #18 impor Komoot ditutup 2026-12-30. Setiap ada fase atau rilis baru, isi `site/roadmap.json` lalu bangun ulang situs.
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
| 38 | Akurasi sensor | Selesai (12/12), belum dirilis | [PHASE-PLAN](phase/phase38-akurasi-sensor/PHASE-PLAN.md) · [STATUS](phase/phase38-akurasi-sensor/STATUS.md) |
| 39 | Badge dan event | Selesai (16/16), belum dirilis | [PHASE-PLAN](phase/phase39-event-aplikasi/PHASE-PLAN.md) · [STATUS](phase/phase39-event-aplikasi/STATUS.md) |
| 40 | Live GPS lewat web | Belum mulai (0/9), rencana disetujui | [PHASE-PLAN](phase/phase40-live-gps/PHASE-PLAN.md) · [STATUS](phase/phase40-live-gps/STATUS.md) |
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
- **Kunci isi situs** `~/.ridecomp/ridecomp-site.pem`: menandatangani daftar event dan kota (`scripts/sign-site.sh`, D-400). Simpan cadangannya bersama kunci rilis.
- Login `gh` untuk membuat GitHub Release; secret token server Strava (Cloudflare Worker).

## Membuat rilis
Hanya atas perintah pemilik. Semua yang menyebut versi harus ikut berubah di rilis yang sama (D-402). `scripts/release.py` mengisi dan memeriksanya; jangan lanjut selama masih ada yang dilaporkan.

1. Naikkan `versionCode`/`versionName` di `app/build.gradle.kts`, lalu tulis `releases/RELEASE-NOTES-x.y.z.md`.
2. Tulis yang butuh kalimat: versi dan fase baru di `site/roadmap.json`, kebijakan privasi `releases/PRIVACY.md` kalau ada domain atau data baru, README dan gambarnya kalau fitur atau tampilan berubah.
3. `./gradlew … assembleRelease`, cek sertifikatnya sama (`apksigner`, SHA-256 `F4:E9:68:90…:09:41`), buat `SHA256SUMS.txt`.
4. `scripts/release.py isi`: versi, tanggal, ukuran APK, dan jumlah unduhan di README, situs, dan file ini. Hasilnya harus "semua sama".
5. PR `development` → `main`, tag `vX.Y.Z`, lalu `gh release create` dengan tiga APK (`RideComp-x.y.z.apk` universal, `-arm64-v8a`, `-armeabi-v7a`), `SHA256SUMS.txt`, dan `releases/PRIVACY.md`. Tanpa `--prerelease`, supaya jadi Latest.
6. Situs: `python3 site/build.py <checkout gh-pages>` (halaman depan dan `pasang/`), `node site/check.mjs <checkout gh-pages>` harus lulus, `privacy.html` disamakan dengan `PRIVACY.md`, unggah, lalu `scripts/update-site-releases.sh`.
7. `scripts/release.py tayang`: GitHub Releases, `main`, dan situs harus sama dengan repo.

Pengguna 0.9.1+ otomatis melihat kartu "Versi … tersedia".

## Catatan terbuka
- Data uji di HP: ride simulasi "Gowes Siang" (tanpa HR) ditambahkan atas izin pemilik saat uji T11.5.
- Anggaran performa Fase 11 (§8 di [phase/phase11-ux-analysis-maps/PHASE-PLAN.md](phase/phase11-ux-analysis-maps/PHASE-PLAN.md)): T11.1–T11.2 baru diukur dengan build debug (indikasi); pengukuran build rilis + pembanding sebelum Fase 11 di akhir fase.
- Strava: kapasitas atlet 10 (self-service); pengajuan kenaikan menunggu 10 slot penuh (formulir sudah diisi, belum dikirim).
- Uji lapangan nyata (bukan simulasi) untuk smart trainer dan ride panjang belum dilakukan ([testing/field-tests.md](testing/field-tests.md)).
