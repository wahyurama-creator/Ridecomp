---
Phase: phase38-akurasi-sensor
Status: in-progress
Depends on: [T38.2](../T38.2-audit-sensor/REPORT.md)
Related: D-356, D-357, D-360
---

# Feature Report — T38.3: Data sensor

**Tanggal:** 2026-12-31
**Branch:** `feature/T38.3-data-sensor`
**Status:** Menunggu review pemilik

## 1. Ringkasan
Tujuh temuan audit T38.2 diperbaiki: #1, #2, #3, #4, #6, #9, dan #11. Sinyal yang putus tidak lagi menurunkan rata-rata, dua sensor sejenis tidak saling merusak, dan nilai mustahil tidak sampai ke layar atau rekaman. Tidak ada layar baru, perubahan database, atau dependency baru. Ride lama tidak berubah.

| # | Kejadian | Sebelum | Sesudah |
|---|---|---|---|
| 4 | Ride 200 W, power meter putus 60 detik | Rata-rata 181 W, 200 W kalau app sempat mati | 200 W di dua-duanya. Selama putus tampil `--` |
| 4 | Power meter diam setelah 0 W, sambungan masih ada | 0 W | 0 W |
| 1 | Dua sensor kecepatan roda, ride 0,48 km | 221.159 km | 0,48 km |
| 1 | Dua sensor cadence | 4,9 juta rpm | Sensor pertama dipakai, yang kedua cadangan |
| 1 | Satu dari dua sensor putus | Peringatan hilang begitu yang lain tersambung | Peringatan tetap ada, angka dari cadangan tetap tampil |
| 2 | Penghitung roda mundur atau kembali ke 0 | Bertambah 8,6 juta km | Tidak menambah jarak |
| 2 | Putaran pertama setelah berhenti lebih dari 64 detik | Cadence acak, bisa di atas 200 rpm | Kosong sampai putaran berikutnya |
| 3, 11 | Kecepatan GPS NaN, negatif, atau di atas 120 km/jam | Crash, atau maksimum 176 km/jam | Dihitung dari jarak antar titik |
| 11 | Tekanan udara 0 hPa | Tanjakan bertambah 4.423 m | Dibuang |
| 6 | Watt sedikit di bawah 0 | Seluruh paket hilang, termasuk cadence | 0 W, cadence tetap terbaca |
| 9 | Sensor jantung lepas dari kulit, atau 5 bpm | Dipakai | Dibuang |

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `SensorFusion`, `SensorReading`, `SensorState` | Penghitung, sambungan, dan baterai per alamat perangkat. `isAnyLost` memisahkan "ada yang putus" dari "masih ada nilai" |
| | `RevolutionCalculator` | Batas 200 rpm dan 120 km/jam berlaku untuk nilai yang dipakai |
| | `BleParsers`, `SmartTrainer` | Watt negatif, batas bawah 30 bpm, tanda kontak kulit |
| | `PowerMetrics`, `SensorRideMetrics`, `LapTracker` | Detik tanpa nilai tidak dihitung, sama saat pemulihan |
| | `BestEfforts`, `Segments`, `RideTrack`, `WorkoutResultUseCases` | Aturan yang sama setelah ride |
| | `RideMetricsAccumulator`, `BarometricAltitude` | Kecepatan GPS dan tekanan yang mustahil |
| Platform (`:platform`) | `AndroidSensorConnector`, `RecordingService` | Mengirim alamat perangkat, melewati tekanan yang rusak |
| Presentation (`:feature-ride`) | `RideComponents` | Ikon status kuning kalau salah satu sensor putus |
| Debug (`:app`) | `SimulatedSensors` | Power meter simulasi ikut putus 12 detik |

## 3. Dependency baru
Tidak ada.

## 4. Resource & siklus hidup
Tidak ada resource baru. Data per perangkat hidup selama ride, sebanyak sensor yang dipasangkan.

## 5. Checklist kode
Dependency rule, penamaan, konstanta di config, KDoc, dan `when` lengkap: ya. Tidak ada `!!`, catch kosong, scope baru, atau string baru. Hal lain: N/A.

## 6. Hasil testing
- 26 test gagal dulu sebelum perbaikan, lalu lulus. Test baru yang utama: `SeveralSensorsTest` (dua sensor, putus, kontak kulit) dan `SensorDropoutRideTest` (ride penuh dengan putus, pemulihan, roda ganda, GPS rusak).
- `./gradlew ktlintCheck detekt lint test koverVerify`: BUILD SUCCESSFUL, 1.686 test, 0 gagal, 2 dilewati (setelah perbaikan code review).
- Review kode sendiri menemukan satu celah: power meter yang tersambung lagi dianggap 0 W sampai paket pertamanya datang. Sudah diperbaiki, dengan test.
- Code review: 8 temuan. Dua benar dan sudah diperbaiki ([R1 dan R2](BUGS.md)), dengan test yang gagal dulu. Enam tidak diubah:

| Temuan review | Alasan |
|---|---|
| Diam setelah 0 W dihitung 0 W | Keputusan D-360. Kalau baterainya habis, Android melaporkan putus dan nilainya jadi kosong |
| Tanda "menempel di kulit" tidak direset saat putus | Direset malah menerima angka dari strap yang sudah dilepas |
| Alamat sensor boleh kosong | Semua 16 pemanggil di app mengisinya. Hanya test yang tidak |
| Peringatan muncul walau sensor kedua masih jalan | Disengaja. Hanya untuk sensor yang tadinya tersambung di ride itu |
| Cadence kosong di putaran pertama setelah berhenti lebih dari 64 detik | Nilainya memang belum diketahui. Mengisinya 0 salah, karena pedalnya berputar |
| Cadence trainer dipakai saat sensor pilihan diam | Perilaku lama dan memang cadangan |

- Uji emulator dilakukan sebelum R1 dan R2. Keduanya hanya perhitungan di `:core` dan diuji lewat test.
- Uji emulator (AVD Android 17, sensor simulasi), dua ride. Angka dibaca dari layar dan dari data per detik di database:

| Yang diuji | Hasil |
|---|---|
| Power meter dan sensor detak jantung putus 2 kali, tanpa cadangan | Detik putus kosong di rekaman, cadence tetap 85 sampai 91 rpm. Rata-rata tersimpan 173 W, sama dengan rata-rata detik yang terukur. Kalau detik putus dihitung 0: 162 W |
| Power meter putus, smart trainer jadi cadangan | Watt pindah ke trainer (100 sampai 106 W, target ERG 100 W), lalu kembali ke power meter. Cadence paling tinggi 91 rpm |
| Tampilan saat putus | Peringatan "terputus" muncul, detak jantung `--` dengan tanda "terputus", lalu hilang setelah tersambung |
| Grafik detak jantung | Terputus di dua tempat, tidak jatuh ke 0 |
| Logcat | Tidak ada crash, temuan StrictMode, atau kebocoran memori |

![Sebelum putus, saat putus dengan trainer, dan detail ride](hasil.png)

- Layar saat putus tanpa cadangan tidak sempat difoto. Buktinya teks di layar (`--`, "Power meter lost") dan data per detik.
- Temuan lama di luar task ini: detik rekaman terlewat saat HP sibuk ([BUGS #26](BUGS.md)).

## 7. Keamanan
Input luar yang disentuh: BLE, GPS, dan tekanan udara. Semua pemeriksaan rentang diperketat, dan uji paket acak tetap lulus (§D poin 1). Alamat Bluetooth sensor sekarang ikut di setiap nilai, hanya di memori. Tidak ada penyimpanan atau log baru (poin 3). Poin lain: N/A. Lint Security 0 temuan.

## 8. Penyimpangan dari spesifikasi
Tidak ada. Spesifikasi diperbarui: `03-ARCHITECTURE` §4.3, `04-INTEGRATIONS` §A.1, §A.2, §A.3, §A.5, dan `05-DATA-MODEL` §3.5, §3.6.

## 9. Risiko & batas yang diketahui
- Belum pernah dicoba dengan sensor asli. Semua dari data buatan.
- Beban latihan dari power meter menganggap detik yang putus dikayuh sekeras detik lainnya. Kalau power meter mati di awal ride panjang, bebannya bisa terlalu tinggi. Sebelumnya terlalu rendah.
- Kalori masih memakai satu sumber per ride (#14). Itu bagian T38.3e.
- Power meter yang mengirim 0 W lalu kehilangan sinyal tanpa terputus dihitung 0 W sampai Android melaporkan sambungannya putus.
- Rekor yang sudah tersimpan belum dihitung ulang. Itu bagian T38.3d.

## 10. Cara menguji
1. Pasang build debug, buka Pengaturan lalu Pengembang, nyalakan simulasi GPS dan sensor.
2. Pasangkan SIM HR Strap, SIM Speed/Cadence, dan SIM Power Meter, lalu mulai ride.
3. Sekitar detik 90 power meter putus 12 detik. Power menjadi `--`, dan rata-ratanya tidak turun.
4. Tambahkan SIM Smart Trainer dan ulangi. Angka power sekarang diambil dari trainer selama putus.
