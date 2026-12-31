---
Phase: phase38-akurasi-sensor
Status: done
Depends on: [T38.2](../T38.2-audit-sensor/REPORT.md), [T38.3b](../T38.3b-power-est/REPORT.md)
Related: D-148, D-359, D-369
---

# Feature Report — T38.3c: Ketinggian dan tanjakan

**Tanggal:** 2027-01-01
**Branch:** `feature/T38.3c-ketinggian`
**Status:** Selesai, digabung ke `development` atas delegasi pemilik 2027-01-01

## 1. Ringkasan
Empat temuan audit T38.2 diperbaiki. Tidak ada layar baru, perubahan database, izin, atau dependency.

| # | Kejadian | Sebelum | Sesudah |
|---|---|---|---|
| 8 | Ketinggian di Jakarta, Makassar, Medan | 18 m dan 53 m terlalu tinggi, 16 m terlalu rendah | Di atas permukaan laut, selisih paling banyak 1,8 m di Indonesia |
| 8 | Barometer bergeser karena cuaca selama ride 5 jam | Selisih rata-rata 5 sampai 12 m | 1,4 sampai 4 m |
| 8 | 30 detik pertama GPS meleset 300 m | Ketinggian seluruh ride ikut meleset | Hilang dalam 1 menit |
| 16 | Total tanjakan di 220 ride asli, dibanding angka Garmin-nya | 7,8 % terlalu rendah | 1,0 % terlalu rendah |
| 17 | Naik 500 m dekat khatulistiwa | 500 m terbaca, padahal 523 m | 523 m |
| 18 | Istirahat satu jam, tekanan udara berubah 8 m | Tanjakan bertambah 8 m | 0 m |

Angka cuaca di baris kedua berasal dari simulasi: GPS melayang 5 atau 10 m, barometer bergeser 3 atau 10 m.

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `Geoid` | Tinggi permukaan laut terhadap acuan GPS, dari data EGM96 tiap setengah derajat |
| | `BarometerCalibration` | Skala suhu udara, dan ketinggian yang mengikuti rata-rata GPS pelan-pelan |
| | `ClimbCounter`, `StepCounter` | Dua cara menghitung tanjakan: titik balik untuk barometer dan rute, langkah 10 m untuk GPS |
| | `ElevationTracker` | Tanjakan dan kemiringan hanya dari barometer. Perubahan selama jeda dibuang. Ketinggian kosong sampai GPS memberi angka |
| | `RouteBuilder`, `RouteTracker` | Tanjakan rute dan sisa tanjakan memakai cara yang sama dengan ride |
| | `RideRecorder` | Skala suhu juga berlaku untuk POWER EST |
| Platform | `AndroidLocationSource` | Mengurangi tinggi permukaan laut dari tiap posisi |
| App | `assets/elevation/geoid.bin` | 260 KB, 82 KB di dalam APK |
| Alat | `scripts/geoid/make_geoid.py` | Membuat file itu lagi. Hasilnya sudah dicocokkan, sama persis |

## 3. Dependency baru
Tidak ada. Data baru: EGM96 (NGA dan NASA, domain publik), dari paket GeographicLib.

## 4. Resource & siklus hidup
File dibaca sekali per proses di `Dispatchers.IO`, lalu 260 KB tinggal di memori. File yang rusak atau hilang tidak menghentikan ride: ketinggiannya hanya tidak dikoreksi.

## 5. Checklist kode
Dependency rule, penamaan, konstanta di config, KDoc: ya. Tidak ada `!!`, catch kosong, scope baru, atau string baru. Hal lain: N/A.

## 6. Hasil testing
- `./gradlew ktlintCheck detekt lint test koverVerify :app:assembleDebug`: BUILD SUCCESSFUL, 1.762 test, 0 gagal, 2 dilewati.
- 13 test baru. 11 gagal dulu, lalu lulus. Dua menjaga yang sudah benar, termasuk tanjakan sampai titik berhenti yang tetap dihitung penuh.
- Total tanjakan dibanding Garmin: 220 ride dari [Zenodo 1202440](https://zenodo.org/records/1202440) (CC-BY 4.0), dihitung dengan aturan yang sama dalam skrip terpisah. Ambang 1 m memberi 0,5 % dan ambang 3 m memberi 3,2 %. Dipilih 2 m, karena barometer HP lebih berisik dari Garmin.
- Data setengah derajat dibanding data aslinya di Indonesia: median 0,2 m, 95 % di bawah 0,6 m.

**Emulator** (GPS dan barometer simulasi, jantung dan power simulasi, satu ride 7 menit 21 detik):

| Yang diuji | Hasil |
|---|---|
| Jalan datar, GPS mentah 50 m | 31,8 m tersimpan. Android sendiri menghitung 31,93 m di atas laut |
| Tekanan udara turun setara 50 m naik | Tanjakan 52,4 m, sesuai skala udara hangat |
| App dimatikan paksa di tengah ride | Ride lanjut sendiri, jantung dan power kembali tanpa disentuh |
| Log | Tidak ada crash, pelanggaran StrictMode, atau kebocoran |

Di uji itu tiga titik setelah app hidup lagi tersimpan 50 m, padahal seharusnya 82 m. Sampai GPS memberi ketinggian, app memakai angka mentah barometer, yang bisa meleset 100 m karena cuaca. Hal yang sama terjadi di detik pertama setiap ride, juga di versi lama. Sekarang ketinggian kosong sampai GPS memberi angka, dan tanjakannya tetap dihitung. Perbaikan ini diuji dengan unit test, tidak diulang di emulator.

Di tengah tanjakan ketinggian sempat 94 m, 12 m terlalu tinggi. Penyebabnya cara uji: GPS simulasi langsung melompat 50 m sebelum barometer mulai naik. GPS asli naik bersama jalannya.

## 7. Keamanan
Tidak ada input luar baru: file ketinggian ada di dalam APK dan ukurannya diperiksa. Tidak ada izin, komponen, jaringan, atau log lokasi baru.

## 8. Penyimpangan dari spesifikasi
Tidak ada. `05-DATA-MODEL` §3.5 dan `04-INTEGRATIONS` §D diperbarui.

## 9. Risiko & batas yang diketahui
- Total tanjakan ride baru di Indonesia sekitar 12 % lebih tinggi dari ride lama di jalan yang sama. Ride lama tidak dihitung ulang (D-359), jadi perbandingan lintas versi tidak setara.
- Rute yang sudah tersimpan tetap memakai total tanjakan lamanya. Sisa tanjakan saat mengikutinya memakai cara baru, jadi bisa sedikit lebih besar dari total di halaman rute.
- Suhu diambil dari rata-rata tahunan di lintang itu, bukan suhu hari itu. Beda 5 °C berarti 1,7 % tanjakan.
- Di jalan datar, cuaca yang berubah saat bersepeda masih terbaca sebagai tanjakan kecil: rata-rata 3 sampai 10 m dalam 5 jam. GPS terlalu kasar untuk membuangnya.
- HP tanpa barometer: hanya temuan 8 dan 18 yang berlaku.
- Barometer di HP asli belum diuji.
