---
Phase: phase38-akurasi-sensor
Status: done
Depends on: [T38.2](../T38.2-audit-sensor/REPORT.md), [T38.3](../T38.3-data-sensor/REPORT.md)
Related: [BUGS](BUGS.md), [T38.3d](../T38.3d-rekor-ringkasan/REPORT.md), D-366, D-367
---

# Feature Report — T38.3e: Kalori, auto-pause, beban latihan, detik yang terlewat

**Tanggal:** 2027-01-01
**Branch:** `feature/T38.3e-kalori-auto-pause`
**Status:** Selesai, digabung ke `development` atas delegasi pemilik 2027-01-01

## 1. Ringkasan
Enam temuan diperbaiki: #14, #15, #19, #21, #24 dari audit T38.2, dan #26 dari T38.3. Satu bug lama lain (#27) ditemukan dan ikut diperbaiki. Tidak ada layar baru, perubahan skema database, izin, atau dependency baru.

| # | Kejadian | Sebelum | Sesudah |
|---|---|---|---|
| 14 | Satu jam. Power meter 10 menit pertama, detak jantung penuh | 121 kkal | 843 kkal |
| 14 | Satu jam. Detak jantung 10 menit pertama, sisanya tanpa sensor | 145 kkal | 531 kkal, sisanya dari POWER EST |
| 15 | 20 kali berhenti, tiap berangkat 300 W | 141 W (asli 163) | 163 W, selisih di bawah 2 % |
| 19 | Power meter tanpa data kecepatan, 100 detik | Zona power kosong | 100 detik |
| 21 | Sensor jantung hanya ada separuh ride 2 jam | Beban 100 | Beban 201, sama dengan sensor penuh |
| 21 | Power meter 10 menit pertama, detak jantung penuh 2 jam | Beban dari 10 menit power | Beban dari detak jantung |
| 24 | Hari ini segar, lalu ride berat | Besok interval | Besok istirahat |
| 26 | HP hanya sempat mencatat tiap dua detik | 360 kkal | 720 kkal |
| 27 | FTP naik 200 ke 250, lalu membuat segmen | Beban ride lama 100 menjadi 64 | Tetap 100 |

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `OpenSeconds`, `RideRecorder` | Detik yang belum jelas dikayuh ditahan, paling banyak 60. Jadi jeda: dibuang. Jalan lagi: masuk rata-rata, lap, dan rekaman |
| | `AutoPauseDetector`, `RideMetricsAccumulator` | Detik berhenti dan berangkat dikenali dari kecepatan sebelum dihaluskan. Keputusan jeda dan lanjut tetap memakai yang sudah dihaluskan |
| | `SensorRideMetrics` | Kalori per detik: power meter, lalu detak jantung, lalu POWER EST |
| | `RollingPower` | Power 3 dan 10 detik di layar dipisah dari rata-rata, jadi tetap bergerak saat berdiri |
| | `TickSchedule` | Perekam bekerja sekali di tiap detik jam, selama apa pun pekerjaannya |
| | `SampleSeconds` | Satu aturan untuk "sampel ini mewakili berapa detik", dipakai zona, cadence, beban, dan pemulihan |
| | `TrainingLoadCalculator` | Aturan separuh ride (D-366) |
| | `AnalysisStep.isOnlyForNewRides` | Beban ride lama tidak ditimpa (D-367) |
| | `GenerateDailyPlanUseCase` | Form tiap hari dari hari sebelumnya, termasuk hari tanpa ride yang belum tersimpan |
| Platform | `RecordingService.tickLoop` | Memakai `TickSchedule` |

## 3. Dependency baru
Tidak ada.

## 4. Resource & siklus hidup
Tidak ada resource baru. Daftar detik yang ditahan dibatasi 60 (MEM-01).

## 5. Checklist kode
Dependency rule, penamaan, konstanta di config, KDoc: ya. Tidak ada `!!`, catch kosong, scope baru, atau string baru. Hal lain: N/A.

## 6. Hasil testing
- 19 test gagal dulu, lalu lulus. Isinya termasuk app mati di tengah ride lalu dipulihkan, dengan rata-rata, NP, dan kalori yang sama.
- `./gradlew ktlintCheck detekt lint test koverVerify :app:assembleDebug`: BUILD SUCCESSFUL, 1.739 test, 0 gagal, 2 dilewati.
- Kode lama dan baru dibandingkan lewat perekam asli. Tiap baris rata-rata 8 ride buatan, dengan GPS bersih, berisik, dan buruk:

| Ride | GPS | Watt lama | Watt baru | Kalori lama | Kalori baru | Jarak lama | Jarak baru |
|---|---|---|---|---|---|---|---|
| Kota, 40 kali berhenti dalam 36 km | bersih | -7,4 % | -0,7 % | -4,7 % | 0,0 % | -0,13 % | -0,01 % |
| | berisik | -8,0 % | -0,7 % | -4,9 % | -0,1 % | +0,14 % | +0,27 % |
| | buruk | -9,7 % | -2,1 % | -5,9 % | -0,3 % | +1,65 % | +1,81 % |
| Luar kota, 40 kali dalam 86 km | bersih | -3,2 % | -0,1 % | -2,1 % | 0,0 % | -0,06 % | -0,01 % |
| | berisik | -3,8 % | -0,1 % | -2,3 % | 0,0 % | +0,18 % | +0,24 % |
| | buruk | -4,4 % | -1,1 % | -2,6 % | -0,2 % | +1,50 % | +1,57 % |
| Macet, 60 kali berhenti | bersih | -16,7 % | -1,3 % | -11,2 % | 0,0 % | -0,34 % | -0,03 % |
| | berisik | -18,2 % | -1,4 % | -11,9 % | -0,2 % | -0,03 % | +0,30 % |
| | buruk | -22,2 % | -5,7 % | -13,9 % | -0,8 % | +1,92 % | +2,35 % |

- Waktu bergerak yang berlebih turun dari 1,5 sampai 4,6 detik menjadi 0,6 sampai 2,9 detik per berhenti. Ini tidak direncanakan, dan datang dari pengenalan detik berhenti yang lebih tepat.
- Sapuan jeda T38.3d diulang (2.268 rekor): yang kelewat bagus lebih dari 1 % turun dari 162 menjadi 0. Risiko 6,7 % yang ditulis di laporan T38.3d sudah hilang.
- Code review: 11 temuan. Dua benar dan sudah diperbaiki ([R1, R2](BUGS.md)), dengan test yang gagal dulu. Sembilan tidak diubah:

| Temuan review | Alasan |
|---|---|
| Detik yang ditahan hilang saat ride diselesaikan sambil merekam | Tidak bisa terjadi. Selesai hanya bisa dari status jeda, dan Jeda menyimpan detik itu |
| Lebih dari 60 detik bergerak saat jeda otomatis dibuang | Lanjut otomatis terjadi setelah berpindah paling jauh 30 m, jadi paling lama sekitar 36 detik setelah bergerak |
| Waktu berangkat basi setelah tombol Lanjut | Lanjut saat jeda otomatis tidak mengubah status, dan detik diam berikutnya menghapusnya |
| Detik tanpa kecepatan masuk zona POWER EST | POWER EST tidak ada tanpa kecepatan |
| Beban dihitung dua kali untuk sensor di bawah separuh ride | Hasilnya memang beban dari waktu yang ada datanya. Loncatan di batas separuh adalah sifat pilihan A |
| Menit TRIMP bisa lebih dari 60 detik | Menit itu dikali lamanya sendiri, jadi jumlahnya tetap benar |
| Tick bisa lebih cepat dari satu detik | Kalori dikali lamanya tick, jadi jumlahnya sama dengan waktu sebenarnya |
| POWER EST ikut tersimpan di detik pertama walau ada power meter | Tanda power meter datang dari sensornya, sejak paket pertama |
| Pemulihan mencampur POWER EST dengan power meter | Sampel dengan power tidak pernah punya POWER EST |

**Emulator** (build debug, GPS dan sensor simulasi, database ditarik lalu diperiksa per detik):

| Ride | Detik terekam | Waktu bergerak | Detik hilang | Detik dobel | Terekam saat jeda |
|---|---|---|---|---|---|
| A. 10 menit, 3 kali jeda otomatis | 488 | 488 | 0 | 0 | 0 |
| B. App dimatikan paksa di menit ke-3, lalu dipulihkan | 386 | 383 | 5, saat app mati | 0 | 0 |
| C. 5 menit dengan HP dibuat sibuk | 244 | 243 | 0 | 0 | 0 |

- Power 3 detik turun ke 0 W saat jeda otomatis dan naik lagi setelah jalan. Tidak ada crash, temuan StrictMode, laporan kebocoran memori, atau galat database.
- B: jarak tidak pernah mundur dan rekaman lanjut sendiri. Selisih 3 detik berasal dari detik pertama setelah pulih, saat GPS belum siap, dan pembulatan. Lihat N1 di [BUGS](BUGS.md).
- B: sensor simulasi tidak kembali setelah app pulih. Sebabnya ada di alat simulasi, tidak di app (N2). Jadi sensor setelah pemulihan belum terbukti di emulator dalam task ini.

## 7. Keamanan
N/A: tidak ada input luar, izin, komponen, jaringan, atau log baru. Lint Security 0 temuan.

## 8. Penyimpangan dari spesifikasi
Tidak ada. Spesifikasi diperbarui: `05-DATA-MODEL` §3.4, §3.9, §3.10, dan `12-FEATURE-SPECS` §1.1, §10.1, §10.4.

## 9. Risiko & batas yang diketahui
- Tidak diuji dengan sensor asli. Pemilik tidak punya.
- Kalau HP mati mendadak saat berdiri di lampu merah, detik yang masih ditahan ikut hilang. Biasanya paling banyak 5 detik, sama dengan jeda simpan ke database.
- Tanpa sinyal GPS dan tanpa sensor roda, berdiri tidak bisa dikenali. Setelah 60 detik, detiknya direkam seperti biasa. Sebelumnya juga begitu.
- GPS yang buruk (akurasi 14 m) masih membuat watt di jalan macet 5,7 % terlalu rendah. Sebelumnya 22,2 %.
- Sensor yang ada di 51 % ride mewakili seluruh ride, di 49 % hanya waktunya sendiri. Bebannya bisa meloncat di sekitar batas itu.
- Kalori yang tampil saat ride dari sensor yang datang dan pergi bisa mencampur ukuran dan perkiraan. App belum menandai porsinya.
- Beban ride lama tidak dihitung ulang, jadi ride dengan sensor yang mati di tengah tetap berbeban rendah.

## 10. Cara menguji
1. Pasang build debug. Di menu pengembang nyalakan simulasi GPS dan sensor, lalu pasangkan sensor simulasi.
2. Mulai ride. Simulasi berhenti 30 detik tiap 2 menit. Setelah beberapa jeda otomatis, simpan.
3. Waktu bergerak, kalori, dan waktu di zona cocok satu sama lain.
