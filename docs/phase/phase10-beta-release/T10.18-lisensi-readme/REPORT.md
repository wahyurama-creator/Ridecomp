---
Phase: phase10-beta-release
Status: done
Depends on: T10.17
Related: D-65, D-244, D-247
---

# Feature Report — T10.18: Lisensi lengkap dan README bergambar

**Tanggal:** 2026-12-25
**Branch:** `feature/T10.18-lisensi-readme`
**Status:** Diterima pemilik 2026-12-25

## 1. Ringkasan
Layar Lisensi open source ditambah data tanjakan Copernicus, data cuaca Open-Meteo (CC BY 4.0), serta library Stately dan JSpecify. README memakai banner, screenshot aplikasi, dan daftar sumber data beserta lisensinya.

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Presentation (`:feature-settings`) | `OssComponent`, `license_copernicus_dem.txt`, `license_open_meteo.txt`, `strings.xml` (EN, ID) | Dua entri baru. Teks Copernicus disalin persis dari `elevation_source`. |
| Dokumen | `README.md`, `docs/brand/RideComp-banner.webp`, `docs/brand/screens/` | Lencana rilis hanya membaca tag `v*`. Lencana unduhan dihapus karena ikut menghitung paket peta. |

## 3. Dependency baru
Tidak ada. `generateLicenseReport` (yang masuk APK): semuanya Apache-2.0, kecuali dua pustaka MapLibre berlisensi BSD. Tidak ada GPL. MapLibre masih 13.7.1, sama dengan versi asal teks lisensi bawaannya.

## 4. Resource & siklus hidup
Tidak ada resource baru.

## 5. Checklist kode
Mengikuti pola layar yang ada.

## 6. Hasil testing
`./gradlew ktlintCheck detekt lint test koverVerify assembleDebug :app:assembleRelease`: lulus.

Emulator: daftar lisensi dan kedua teks baru dibuka dalam bahasa Inggris. README dicek lewat perender Markdown GitHub. Screenshot memakai data contoh dan GPS simulasi di jalan umum Kaliurang.

## 7. Keamanan
Tidak ada izin, komponen, atau akses jaringan baru.
