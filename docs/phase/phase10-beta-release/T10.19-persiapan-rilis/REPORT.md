---
Phase: phase10-beta-release
Status: done
Depends on: T10.18
Related: D-270, SUP-04, SUP-06, SUP-10
---

# Feature Report — T10.19: Persiapan rilis 0.12.0

**Tanggal:** 2026-12-25
**Branch:** `feature/T10.19-persiapan-rilis`
**Status:** Diterima pemilik 2026-12-25

## 1. Ringkasan
Phase Gate gabungan untuk Fase 21–23, 26–29, dan 31. Versi naik ke 0.12.0 (versionCode 120).

## 2. Perubahan
| Bagian | Isi |
|---|---|
| Alat build | AGP 9.5.3, Gradle 9.9.4, Dependency-Check 13.1.0, License report 3.1.6. |
| Library bawaan alat build | Dinaikkan ke versi yang bersih (`build-tool-fixes` di version catalog, D-270). |
| `AndroidManifest.xml` | `taskAffinity=""` pada `MainActivity`, supaya aplikasi lain di Android 10 ke bawah tidak bisa menyisipkan layar ke task RideComp. |
| Dokumen | Catatan rilis, PRIVACY 0.12.0. |

## 3. Dependency
Library di APK tidak berubah. 198 checksum baru dicocokkan dengan SHA-1 di Google Maven, Maven Central, dan Plugin Portal: semua cocok. Tidak ada checksum lama yang berubah. Checksum `gradle-wrapper.jar` cocok dengan yang resmi.

## 4. Pemeriksaan keamanan
| Pemeriksaan | Hasil |
|---|---|
| CVE (OSV, 635 dependency) | High/Critical 16 menjadi 0. Sisa 8 Low/Moderate, hanya di alat build. [Hasil](../../../reports/security/release-0.12.0-osv-scan.txt) |
| OWASP Dependency-Check | Tidak dijalankan ulang, `NVD_API_KEY` tidak ada di laptop ini. OSV dipakai sebagai alternatif (SUP-06). |
| Lisensi | Apache-2.0 dan BSD, tidak ada GPL (T10.18). |
| Secret (gitleaks, 514 commit) | Tidak ada temuan. |
| Merged manifest rilis | Tidak ada izin atau komponen ter-export yang tidak terdokumentasi. |
| MobSF | Diganti `mobsfscan` 0.4.5 atas kode sumber (pilihan pemilik). APK tidak dipindai langsung. |
| Threat model | Ditinjau; ditambah ketinggian, cuaca, buat rute, dan pembajakan task. |

Temuan `mobsfscan`: dua ERROR pembajakan task, berlaku untuk `targetSdk` di bawah 29 (aplikasi ini 37), tetap diperkeras dengan `taskAffinity=""`. WARNING password hanya ada di tes atau bukan rahasia, query SQL mentah tidak memakai input pengguna, dan `allowBackup` dibatasi aturan backup. INFO (pinning, deteksi root, SafetyNet) tidak dipakai.

## 5. Hasil testing
Dua kali dari cache Gradle kosong: `ktlintCheck detekt lint test koverVerify assembleDebug assembleRelease generateLicenseReport` lulus. Yang kedua tanpa menulis checksum.

Emulator, APK rilis arm64 (15,3 MB):
- 0.11.0 dari GitHub Releases diisi 1 ride, 3 rekor, 1 rute GPX, tujuan latihan, dan profil. Dipasang 0.12.0 di atasnya: semua data utuh, DB v11 ke v18 tanpa crash.
- Ride baru di 0.12.0 tersimpan, termasuk setelah aplikasi ditinggal ke layar utama.
- Tautan balik `ridecomp://` membuka aplikasi yang sama, tetap satu jendela.
- Backup terenkripsi dari 0.11.0 di-restore ke pemasangan baru 0.12.0: data kembali.

Belum diuji: HP fisik dengan build ini, login Strava sungguhan, APK armeabi-v7a, T28.2.

## 6. Keamanan
Sertifikat rilis sama (`F4:E9:68:90…:09:41`).
