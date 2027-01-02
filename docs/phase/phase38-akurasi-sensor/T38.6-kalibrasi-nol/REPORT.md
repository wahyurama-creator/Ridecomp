---
Phase: phase38-akurasi-sensor
Status: done
Depends on: [T38.3f](../T38.3f-sensor-keramaian/REPORT.md)
Related: D-372
---

# Feature Report — T38.6: Kalibrasi nol power meter

**Tanggal:** 2027-01-01
**Branch:** `feature/T38.6-kalibrasi-nol`
**Status:** Selesai, digabung ke `development` atas delegasi pemilik 2027-01-01. **Belum teruji dengan power meter asli.**

## 1. Ringkasan
Di halaman Sensor, setiap power meter tersimpan punya baris **Kalibrasi nol**. Lembarnya memberi tiga langkah, mengirim perintah ke alat, lalu menampilkan hasilnya. Sebelumnya app menyuruh memakai app pabrikan.

Mockup: [canvas](https://claude.ai/artifact/Fwyq2aY14i9SDb6W9SEfGr) (privat, milik pemilik), [salinan](../mockup/T38.5-T38.6-ban-roda-kalibrasi.png). Dipilih agent selama pemilik tidur.

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `PowerControlPoint`, `ZeroOffsetResult`, `PowerMeterCalibrator` | Perintah dan jawaban Bluetooth SIG `0x2A66` |
| | `CalibratePowerMeterUseCase` | Tidak tersedia selama ada ride |
| Platform | `AndroidPowerMeterCalibrator` | Sambung, dengar, kirim, tunggu, tutup. Paling lama 30 detik |
| Presentation (`:feature-sensors`) | `SensorsViewModel`, `CalibrationSheet`, `SensorsScreen` | Baris abu saat merekam. Trainer tidak punya baris ini |
| Debug | `DebugPowerMeterCalibrator` | Power meter simulasi menjawab bergiliran dengan keempat hasil. Tidak ada di build release |

## 3. Dependency baru
Tidak ada.

## 4. Resource & siklus hidup
Satu sambungan GATT, hanya setelah **Mulai**. Ditutup di `finally` pada jawaban, putus, 30 detik, Batal, lembar ditutup, atau app ditinggal. Layar ditahan menyala selama menunggu, karena layar mati membatalkannya. Tercatat di `09-RELIABILITY` §1.

## 5. Checklist kode
Dependency rule, penamaan, konstanta, string dua bahasa, preview, KDoc: ya. Tidak ada `!!`, catch kosong, atau scope baru.

## 6. Hasil testing
- `./gradlew ktlintCheck detekt lint test koverVerify :app:assembleDebug`: BUILD SUCCESSFUL, 1.790 test, 0 gagal, 2 dilewati.
- 9 test baru: jawaban alat (termasuk angka negatif, paket pendek, dan paket acak) dan alur lembarnya. Dijalankan dulu tanpa perilakunya: 7 gagal, dua lainnya menjaga yang memang harus diam.

Uji emulator (Android 17, build debug, power meter simulasi):

| Kasus | Hasil |
|---|---|
| Baris Kalibrasi nol | Hanya di bawah power meter. Sensor jantung, cadence, dan smart trainer tidak punya |
| Ditolak, selesai (842), tidak menjawab, tidak didukung | Keempat pesan dan tombolnya benar, Indonesia dan Inggris |
| Batal saat menunggu | Lembar tertutup, tidak ada hasil yang muncul belakangan |
| Tombol Home saat menunggu | Lembar sudah tertutup waktu app dibuka lagi |
| Saat merekam | Baris abu "Tidak bisa saat merekam", ditekan tidak terjadi apa-apa |
| Log | Tidak ada crash, pelanggaran StrictMode, atau kebocoran |

Setelah uji ini garis pemisah di bawah sensor terakhir dibetulkan, dan dicek lagi di uji T38.7. Penyambung Bluetooth aslinya (`AndroidPowerMeterCalibrator`) tidak terpakai di uji ini, karena emulator tidak punya power meter.

## 7. Keamanan
- Input luar: jawaban alat. Panjang diperiksa per byte, op code lain diabaikan, dan 1.000 paket acak tidak membuat crash (SEC-IN-03).
- Alamat hanya dari sensor yang sudah disimpan pengguna. Nama dan alamat alat tidak masuk log.
- Tidak ada izin, komponen, jaringan, atau penyimpanan baru. Angka nol tidak disimpan.

## 8. Penyimpangan dari spesifikasi
Rencana menulis baris ini "hanya tampil kalau alat mendukung". Dukungan baru diketahui setelah alat tersambung, dan halaman Sensor tidak menyambungkan apa pun. Jadi barisnya selalu tampil, dan alat yang tidak mendukung dijelaskan di hasilnya (D-372).

## 9. Risiko & batas yang diketahui
- Belum diuji dengan alat asli. Perintahnya mengikuti spesifikasi Bluetooth dan dicocokkan dengan dua implementasi terbuka, tapi tiap merek bisa berperilaku lain.
- Sebagian merek hanya mau dikalibrasi lewat app sendiri. Hasilnya "Tidak bisa dari sini".
- Kalibrasi yang diperluas (`0x10`) tidak dipakai.
