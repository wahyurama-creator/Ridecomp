---
Phase: phase37-lanjutkan-ride
Status: menunggu diterima pemilik
Depends on: T37.2, T37.3, T37.4
Related: T5.3 (upload Strava), T30.0 (backup)
---

# Feature Report — T37.5: Uji menyeluruh dan panduan

**Tanggal:** 2026-12-31
**Branch:** `feature/T37.5-uji-menyeluruh`
**Status:** Menunggu diterima pemilik

## 1. Ringkasan
Seluruh alur Lanjutkan ride diuji di emulator, termasuk update dari rilis publik 0.14.0, ride 6 jam, dan app yang dimatikan sistem saat merekam. Tidak ada crash dan tidak ada ride yang hilang. Kode app tidak berubah di task ini, hanya teks panduan.

Panduan **Ride pertamamu** dan **Upload ke Strava & ekspor** sekarang menjelaskan cara melanjutkan ride, dalam bahasa Indonesia dan Inggris.

![Panduan di layar kecil huruf besar, dan kartu Beranda setelah restore backup](hasil.png)

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Presentation (`:feature-settings`) | `strings.xml` (Indonesia dan Inggris) | Dua paragraf baru. Tiga nama tombol yang salah dibetulkan: SELESAI, Simpan ride, dan View on Strava |
| Test (`:feature-settings`) | `GuideTextsTest` | Mencocokkan panduan dengan nama tombol asli |
| Dokumen | `11-SECURITY-RULES.md` | Threat model: ride yang dilanjutkan tidak dikirim ulang sendiri |

## 3. Dependency baru
Tidak ada.

## 4. Resource & siklus hidup
Tidak ada resource baru.

## 5. Checklist kode
Hanya teks di `strings.xml` dan satu test.

## 6. Hasil testing
- 1 unit test baru, gagal dulu dengan teks lama.
- `./gradlew ktlintCheck detekt lint test koverVerify :app:assembleRelease`: BUILD SUCCESSFUL, 1.654 test, 0 gagal.
- Emulator Android 17. Build release untuk kasus 1–5, build debug untuk sisanya. Setelah uji ini hanya "Simpan" di panduan yang diganti jadi "Simpan ride".

| Kasus | Hasil |
|---|---|
| 1. Update dari rilis publik 0.14.0 | Ride tetap 0,40 km, 1:10, 20,1 km/jam, dan bisa dilanjutkan |
| 2. Dilanjutkan dari detail, dari ringkasan, lalu dari detail lagi | 0,40 → 0,83 → 1,07 → 1,30 km, tanpa lompatan, tetap satu ride |
| 3. Lanjut saat workout | Dari ringkasan tetap di langkah 2/14, dari detail tetap di langkah 3/14. Sisa waktunya tidak diulang |
| 4. Backup ke file saat ride dibuka lagi, lalu restore | Kartu Beranda kembali dengan 1,04 km dan 3:27. Setelah disimpan, kedua ride ada di Riwayat |
| 5. Panduan di 320 dp, huruf 130 % | Tidak ada teks terpotong |
| 6. Ride 6 jam (21.600 titik, 151,20 km) dilanjutkan | Merekam setelah 0,6 detik, batasnya 10 detik. Disimpan 151,42 km dan 6:00:42 |
| 7. Sistem mematikan app saat merekam, app di latar | Rekaman pulih sendiri sekitar 1 detik kemudian, jarak terus bertambah |
| 8. Sama, layar mati 2 menit | Pulih sendiri |
| 9. Sama, ride yang dilanjutkan dari detail | Pulih sendiri, angka lama tidak hilang |
| 10. Dimatikan dua kali dalam 10 detik | Pulih sendiri, yang kedua setelah sekitar 4,5 detik |

- Log: tidak ada crash atau ANR dari RideComp. Di build debug tidak ada pelanggaran StrictMode atau laporan kebocoran.
- Backup Google Drive hanya dicek dari kode: penandanya membaca jarak, waktu bergerak, dan waktu selesai, jadi ride yang dilanjutkan ikut dikirim lagi.
- **Belum dicek:** kiriman ulang ke Strava sungguhan, sensor Bluetooth, HP fisik, pemulihan setelah dimatikan sistem di Android selain 17, panduan "Your first ride" berbahasa Inggris di layar, dan isi file FIT dari ride yang dilanjutkan dua kali (filenya berhasil dibuat).
- Waktu 0,6 detik berlaku di emulator. HP murah lebih lambat dan belum diukur.

## 7. Keamanan (akhir fase)
| Pemeriksaan | Hasil |
|---|---|
| CVE dengan `scripts/osv-scan.py` | Tidak ada High/Critical. 8 temuan rendah dan sedang di alat build, sama dengan rilis 0.14.0, tidak masuk APK |
| CVE dengan `dependencyCheckAggregate` | Tidak dijalankan. Di T41.5 gagal karena server CISA menjawab 403 |
| Dependency | Tidak berubah sejak 0.14.0. Versi baru belum dicek |
| Lisensi | `generateLicenseReport` berhasil |
| Rahasia di commit | `gitleaks`: 32 commit sejak 0.14.0, tidak ada temuan |
| Manifest release | Izin sama dengan 0.14.0, komponen ter-export tetap 4 |
| Threat model | Baris upload Strava diperbarui |
| MobSF | **Belum dijalankan.** Alatnya tidak terpasang. Wajib sebelum rilis |

## 8. Penyimpangan dari spesifikasi
Tidak ada.

## 9. Risiko & bug yang diketahui
Lihat [BUGS.md](BUGS.md). Temuan kecil lain yang masih terbuka ada di BUGS [T37.3](../T37.3-lanjut-ride-tersimpan/BUGS.md) dan [T37.4](../T37.4-aturan-strava/BUGS.md).

## 10. Cara menguji
1. Buka **Setelan**, lalu **Bantuan & panduan**. Baca **Ride pertamamu** langkah 5 dan 6.
2. Baca **Upload ke Strava & ekspor**, bagian "Melanjutkan ride yang sudah terkirim?".
3. Rekam ride pendek, selesaikan, lalu lanjutkan dengan mengikuti panduannya.
