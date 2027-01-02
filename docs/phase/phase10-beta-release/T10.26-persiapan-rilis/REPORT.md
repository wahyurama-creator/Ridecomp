---
Phase: phase10-beta-release
Status: done
Depends on: T10.24, T10.25, T10.28, T10.29, T10.30, T10.31, T10.32, T39.9
Related: D-374, D-402, D-449, SUP-06
---

# Feature Report — T10.26: Persiapan rilis 0.15.0

**Tanggal:** 2027-01-02
**Branch:** `feature/T10.26-persiapan-rilis`
**Status:** Rilis diminta pemilik 2027-01-02

## 1. Ringkasan
Rilis berisi Fase 37 (lanjutkan ride), Fase 38 (akurasi sensor), Fase 39 (badge dan event), T10.24, T10.25, dan T10.28 sampai T10.32. Versi naik ke 0.15.0 (versionCode 150). Skema database naik dari v18 ke v23. Isinya di [catatan rilis](../../../releases/RELEASE-NOTES-0.15.0.md).

Yang ikut berubah: README (gambar halaman Badge, jumlah unduhan "lebih dari 2.900"), gambar pratinjau GitHub dan situs, `site/roadmap.json`, halaman depan dan halaman cara pasang, serta kebijakan privasi (catatan ride, event, badge daerah, izin mulai saat HP dinyalakan; berlaku sejak 2 Januari 2027).

Mulai rilis ini ada tiga APK. `RideComp-0.15.0.apk` cocok untuk HP 64-bit dan 32-bit, dan itu yang diunduh dari situs.

## 2. Dependency baru
Tidak ada.

## 3. Pemeriksaan keamanan
| Pemeriksaan | Hasil |
|---|---|
| CVE (OSV, 635 dependency) | High/Critical 0. Sisa 8 Low/Moderate, hanya di alat build. [Hasil](../../../reports/security/release-0.15.0-osv-scan.txt) |
| OWASP Dependency-Check | Tidak dijalankan. Unduhan data CISA ditolak (403) di rilis sebelumnya. OSV dipakai sebagai alternatif (SUP-06) |
| Secret (gitleaks, 886 commit) | Tidak ada temuan |
| Versi dependency (SUP-10) | Tidak dinaikkan (D-270), terakhir dicek 2026-12-30 |
| Izin Android | Satu izin baru dibanding 0.14.0: `RECEIVE_BOOT_COMPLETED`, untuk memasang lagi pengingat. Ada di PRIVACY |
| Komponen `exported` | `MainActivity`, widget, tombol Quick Settings, `ProfileInstallReceiver`. Tidak ada yang baru |
| Sertifikat rilis | Sama (`F4:E9:68:90…:09:41`), ketiga APK |
| `mobsfscan` 0.4.5 atas kode sumber | Tidak ada masalah nyata, rinciannya di bawah. APK tidak dipindai langsung |

Temuan `mobsfscan` sejenis dengan rilis 0.14.0 ([T10.23](../T10.23-persiapan-rilis/REPORT.md)), semua di kode yang dirilis sudah dibuka satu per satu:
- ERROR `View.GONE` di widget dan notifikasi (9 tempat): menyembunyikan bagian kosong, tidak ada data rahasia.
- ERROR pembajakan task (2): berlaku untuk `targetSdk` di bawah 29. Aplikasi ini 37 dengan `taskAffinity=""`.
- WARNING kata "key" dan "password": kunci daftar Compose, nama kolom, dan isian yang masih kosong.
- WARNING query SQL mentah: di penyelamat database dan backup. Nama tabelnya dari skema aplikasi, tanpa input pengguna.
- WARNING `allowBackup`: dibatasi aturan backup.

## 4. Hasil testing
- `ktlintCheck detekt lint test koverVerify :app:assembleRelease generateLicenseReport`: lulus. Kode aplikasi tidak berubah sesudahnya.
- `node site/check.mjs` atas situs yang sudah dibangun: lulus. Halaman depan dengan catatan 0.15.0 dilihat di lebar 390 dan 1280 px.

Emulator Android 17, APK universal rilis 0.15.0 dipasang di atas 0.14.0 dari GitHub:

| Yang diuji | Hasil |
|---|---|
| 500 ride dan 865.500 titik GPS dari 0.14.0 | Utuh. Isi tabel dibandingkan baris per baris, yang berubah hanya penanda hitungan `analysis_version` |
| Skema database | v18 ke v23, pemeriksaan integritas `ok` |
| 0.15.0 dipasang saat 0.14.0 sedang merekam | Ditawarkan lagi di Beranda dengan 0,85 km, dilanjutkan, lalu tersimpan sebagai ride ke-501 |
| Badge dari ride lama | 60 badge dan 31 stempel dihitung saat pertama dibuka |
| Kunci layar | Geseran tidak memindah halaman, terbuka setelah ditahan |
| Ubah ride | Judul baru tersimpan |
| Crash dan ANR | 0 |

Belum diuji: HP fisik, HP 32-bit, APK per ABI (`arm64-v8a` dan `armeabi-v7a`), dan kiriman ulang ke Strava dengan akun pemilik.

## 5. Risiko & bug yang diketahui
- Database v23 tidak bisa dibuka 0.14.0. Pengguna yang mau kembali ke versi lama harus memakai backup yang dibuat sebelum memperbarui.
- Event Ramadan belum diunggah. Jadwalnya sekitar 25 Januari, atas izin pemilik.
- Temuan yang masih terbuka tercatat di `BUGS.md` tiap task Fase 37 sampai 39 dan T10.24 sampai T10.32.
