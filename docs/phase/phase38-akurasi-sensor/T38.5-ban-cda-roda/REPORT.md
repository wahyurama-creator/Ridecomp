---
Phase: phase38-akurasi-sensor
Status: done
Depends on: [T38.2](../T38.2-audit-sensor/REPORT.md), [T38.3e](../T38.3e-kalori-auto-pause/REPORT.md)
Related: D-89, D-371
---

# Feature Report — T38.5: Jenis ban, CdA, dan keliling roda

**Tanggal:** 2027-01-01
**Branch:** `feature/T38.5-ban-cda-roda`
**Status:** Selesai, digabung ke `development` atas delegasi pemilik 2027-01-01

## 1. Ringkasan
- **Jenis ban dan CdA per sepeda.** Dipakai POWER EST. Bawaannya "Sesuai jenis" dan kosong, jadi angka pengguna lama tidak berubah.
- **Jarak dari sensor roda dihitung dari jumlah putaran** (temuan 10). Dulu kecepatan dikali waktu.
- **Saran keliling roda.** Kalau GPS mengukur roda yang bedanya minimal 1 %, ringkasan ride menawarkan angka yang terukur. Pesepeda yang memutuskan.

| Jarak dari sensor roda | Sebelum | Sesudah |
|---|---|---|
| 40 kali berhenti di ride 19 km | 1,5 % terlalu jauh | Tepat dalam 20 m |
| 30 % paket Bluetooth hilang | 1,1 % terlalu pendek | Tepat dalam 20 m |

Mockup: [canvas](https://claude.ai/artifact/Fwyq2aY14i9SDb6W9SEfGr) (privat, milik pemilik), [salinan](../mockup/T38.5-T38.6-ban-roda-kalibrasi.png). Pemilik sedang tidur dan menyerahkan keputusan, jadi mockup ini belum dilihat pemilik.

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `Tyre`, `Bike`, `RiderProfile` | Jenis ban dan CdA ikut sepeda yang dipakai |
| | `EstimatedPowerModel` | Ban mengganti Crr permukaan, CdA mengganti CdA posisi tangan |
| | `WheelCount`, `WheelCounter` | Jarak putaran roda sejak sensor tersambung |
| | `RideMetricsAccumulator` | Meluruskan jarak setiap paket datang. Jarak di layar tidak pernah mundur |
| | `WheelSizeCheck` | Mengukur roda di jalan lurus |
| | `SaveBikeUseCase` | CdA di luar 0,15 sampai 1,0 ditolak |
| Data | `BikeEntity`, migrasi 19→20 | Dua kolom baru yang boleh kosong |
| Presentation | `BikesScreen` | Pilihan ban dan isian CdA. Tidak ada di onboarding |
| | `SummaryScreen` | Kartu keliling roda |

## 3. Dependency baru
Tidak ada.

## 4. Resource & siklus hidup
Tidak ada resource baru. `WheelSizeCheck` menyimpan paling banyak 300 titik.

## 5. Checklist kode
Dependency rule, penamaan, konstanta, string dua bahasa, preview, KDoc: ya. Tidak ada `!!`, catch kosong, atau scope baru.

## 6. Hasil testing
- `./gradlew ktlintCheck detekt lint test koverVerify :app:assembleDebug`: BUILD SUCCESSFUL, 1.781 test, 0 gagal, 2 dilewati.
- 19 test baru. Test jarak dan ukuran roda dijalankan dulu dengan perilaku lama: 6 dari 12 gagal, sisanya menjaga yang sudah benar.
- Satu kesalahan ditemukan test sebelum selesai: sensor yang diam saat jeda otomatis menambah 16 m setiap berhenti. Sudah diperbaiki.

Uji emulator (Android 17, build debug):

| Kasus | Hasil |
|---|---|
| Migrasi DB di perangkat (`RideCompMigrationTest`) | 18 test lulus |
| Update dari DB v19 | Skema jadi v20, dua ride lama utuh, ban dan CdA kosong |
| Halaman sepeda | Enam pilihan ban dan isian CdA tampil utuh. CdA 36 ditolak, DB tidak berubah. `0,36` tersimpan sebagai 0,36 |
| Ride 15 menit, roda simulasi yang jaraknya lebih pendek dari GPS | Kartu muncul: GPS 2.254 mm, sepeda 2.105 mm. Setelah ditekan sepeda jadi 2.254 mm dan jarak ride tetap 5,27 km |
| Log | Tidak ada crash, pelanggaran StrictMode, kebocoran, atau kesalahan migrasi |

- Angka 2.254 mm dihitung ulang di luar app dari titik GPS ride itu: 2.252 mm.
- Dua hal diperbaiki setelah uji ini. Tombol "Pakai ... mm" sewarna dengan kartunya, jadi tidak terlihat sebagai tombol. Persennya dihitung terhadap jarak di layar, padahal harusnya terhadap jarak sebenarnya (7,1 % menjadi 6,6 %). Tampilan barunya dicek di uji emulator T38.6.
- CdA yang sudah disimpan tampil dengan titik (`0.36`), sama seperti isian berat sepeda.

## 7. Keamanan
Input baru hanya CdA. Angka yang bukan angka, NaN, dan di luar rentang ditolak. Tidak ada izin, komponen, jaringan, atau log baru.

## 8. Penyimpangan dari spesifikasi
Tidak ada. `05-DATA-MODEL` §3.1, §3.7, dan tabel `bikes`, `04-INTEGRATIONS` §A.2, dan `13-UI-SCREENS` #10 diperbarui.

## 9. Risiko & batas yang diketahui
- Belum diuji dengan sensor roda asli. Pemilik tidak punya.
- Nilai Crr per jenis ban adalah perkiraan umum dari data uji ban yang dipublikasikan. Merek, tekanan, dan aspal mengubahnya. Selisih 0,001 berarti sekitar 6 W di 25 km/jam untuk 84 kg.
- CdA yang salah membuat POWER EST lebih buruk daripada dikosongkan. Karena itu bawaannya kosong, dengan keterangan.
- Putaran di detik pertama setelah jeda otomatis tidak dihitung, 1 sampai 2 m per berhenti. Perilaku ini sudah ada sebelumnya.
- Saran keliling roda butuh 5 km jalan yang cukup lurus. Di ride pendek atau berkelok kartunya tidak muncul.
- Sensor yang diam lebih dari 3 detik di akhir ride meninggalkan kelebihan paling banyak 3 detik kecepatan terakhir.
