---
Phase: phase38-akurasi-sensor
Status: done
Depends on: [T38.1](../T38.1-alat-ukur/REPORT.md)
Related: [T38.1 BUGS](../T38.1-alat-ukur/BUGS.md)
---

# Feature Report — T38.2: Audit semua sensor dan rumus

**Tanggal:** 2026-12-31
**Branch:** `feature/T38.2-audit-sensor`
**Status:** Diterima pemilik 2026-12-31

## 1. Ringkasan
Semua pembacaan sensor diperiksa dengan data buatan, karena pemilik tidak punya sensor. Ada 12 temuan dan 3 dugaan yang ternyata salah.

Atas permintaan pemilik, audit lalu diperluas ke semua rumus yang menghasilkan angka di app. Hasilnya 12 temuan lagi (#13 sampai #24). App tidak berubah.

## 2. Temuan sensor

### Parah: angka ride rusak atau app crash
| # | Temuan | Bukti | Saran |
|---|---|---|---|
| 1 | Dua alat yang mengirim data sejenis masuk ke satu penghitung. Contohnya power meter atau trainer yang juga mengirim cadence, ditambah sensor cadence terpisah | Dua sumber 90 rpm terbaca 4.902.912 rpm. Dua sumber kecepatan roda membuat ride 0,48 km menjadi 221.159 km | Penghitung terpisah per alat. T38.3 |
| 2 | Batas 200 rpm dan 120 km/jam tidak bekerja. Nilai di atas batas ditolak saat masuk (`add`), tetapi layar dan rekaman membaca `current`, yang tanpa batas | 614 rpm lolos. Penghitung roda yang mundur satu putaran, atau kembali ke 0 tanpa terputus, menambah 8,6 juta km. Setelah berhenti lebih dari 64 detik, 0,5 % cadence pertama di atas 200 rpm | Batas dipasang di nilai yang dipakai. T38.3 |
| 3 | Kecepatan GPS yang rusak (NaN) membuat perekaman crash | `IllegalArgumentException: Cannot round NaN value` di `EstimatedPowerModel.watts`. Belum pernah terlihat di HP | Nilai rusak dibuang saat masuk. T38.3 |

### Sedang: angka meleset
| # | Temuan | Bukti | Saran |
|---|---|---|---|
| 4 | Power meter putus dihitung 0 watt, dan hasilnya beda kalau app sempat mati (temuan 1 dan 2 di rencana) | Ride 200 W dengan putus 60 detik: 181 W. Ride yang sama dengan pemulihan: 200 W. Putus permanen di tengah: 101 W. Lap, usaha terbaik, segmen, dan hasil latihan memakai aturan yang sama | Detik putus tidak dihitung, kaki berhenti tetap 0 W (D-356). T38.3 |
| 5 | Rata-rata POWER EST membuang detik 0 watt (temuan 8 di rencana) | [T38.1](../T38.1-alat-ukur/REPORT.md): 24,5 % menjadi sekitar 7,9 % | T38.3b |
| 6 | Paket power negatif dibuang seluruhnya, termasuk cadence di dalamnya (temuan 3 di rencana) | Paket -3 W dengan data putaran kaki hasilnya kosong | Jadi 0 W, cadence tetap dipakai. T38.3 |
| 7 | Kemiringan datang 7 sampai 10 detik setelah kecepatan, dan sekitar 20 detik di HP tanpa barometer. EST naik dan turun di tempat yang salah | Selisih per 30 detik turun dari 30 % ke 24 % kalau kecepatannya ikut dimundurkan 7 detik. Dengan saringan ketinggian GPS turun dari 41 % ke 25 %. Turunan tanpa barometer: 159 W, asli 79 W. Rata-rata ride hampir tidak berubah | Kecepatan dan kemiringan disamakan waktunya. T38.3b |
| 8 | Ketinggian GPS memakai acuan elipsoid, bukan permukaan laut. Barometer ikut bergeser karena dikalibrasi dari GPS | Dokumentasi Android untuk `getAltitude`. Selisihnya (GeographicLib): Medan -17 m, Jakarta 18 m, Surabaya 29 m, Makassar 53 m, Jayapura 76 m. Tanjakan total tidak terpengaruh | Task baru T38.3c |

### Kecil
| # | Temuan | Bukti | Saran |
|---|---|---|---|
| 9 | Detak jantung tetap dipakai saat sensornya melapor tidak menempel di kulit. Nilai 5 bpm juga diterima | Paket dengan tanda "tidak menempel" terbaca 170 bpm | Tanda itu dipatuhi, batas bawah 30 bpm. T38.3 |
| 10 | Jarak sensor roda dihitung dari kecepatan, bukan dari jumlah putaran | 40 kali berhenti: 1,5 % terlalu jauh. 30 % paket hilang: 1,1 % kurang | Hitung putaran. T38.5, bersama keliling roda |
| 11 | Satu nilai GPS atau barometer yang salah ikut dihitung | Satu kecepatan 324 km/jam: maksimum 176 km/jam. Satu tekanan 0 hPa: tanjakan bertambah 4.423 m | Batas 120 km/jam juga untuk kecepatan GPS, dan rentang wajar untuk tekanan. T38.3 |
| 12 | Jam HP yang disetel ulang saat merekam merusak rekaman | Mundur 5 detik: 5 detik data hilang. Mundur 1 jam: jarak tinggal separuh. Maju: aman, hanya waktu total bertambah | Ditunda. Jarang terjadi, dan perbaikannya menyentuh semua waktu di perekam |

Status putus dan tersambung juga tercampur kalau dua alat sejenis dipasang. Itu ikut beres di #1.

## 3. Temuan rumus

### Angka yang jelas salah
| # | Temuan | Bukti | Saran |
|---|---|---|---|
| 13 | Rekor palsu setelah sinyal GPS hilang. Jarak selama sinyal hilang masuk sekaligus di satu detik, dan `BestEffortCalculator` menganggapnya kecepatan sungguhan | Ride rata 25,2 km/jam. Sinyal hilang 60 detik: rekor 1 km jadi 83 detik (asli 143), rekor 30 detik jadi 75,6 km/jam. Hilang 120 detik: 126 km/jam. Hilang 10 detik: 33,6 km/jam. Jarak total dan kecepatan rata-rata tetap benar | Jarak itu dibagi ke detik-detik yang hilang, seperti di kartu bagikan. T38.3d |
| 14 | Kalori memakai satu sumber untuk seluruh ride. Sensor yang hanya tersambung sebentar menghapus kalori sisanya | Ride 2 jam. Detak jantung penuh: 1.555 kkal. Hanya 10 menit pertama: 130. Power meter 10 menit pertama ditambah detak jantung penuh: 90 | Sumber dipilih per detik. T38.3e |
| 15 | Auto-pause membuang detik pertama tiap kali jalan lagi dari watt, detak jantung, dan kalori, padahal mengayuhnya paling berat di situ. Lima detik diam sebelum jeda malah dihitung 0 W. Jarak hampir tidak kena, waktu bergerak lebih 2 detik per berhenti | 40 kali berhenti dalam 36 km: watt 141 (asli 153), kalori 6 % kurang. Dalam 86 km: watt 146 (asli 151), kalori 2,5 % kurang | Detik itu disimpan dulu, lalu dihitung atau dibuang bersama jaraknya. T38.3e |
| 16 | Tanjakan total dengan barometer kurang hitung. Tiap bukit kehilangan bagian bawah dan puncaknya | Bukit 10 m: 81 % dari yang asli. Bukit 20 m: 92 %. Bukit 200 m: 99,6 %. Di 77 ride nyata, totalnya 10 % lebih rendah daripada cara titik balik. Cara titik balik memberi 99,6 % di bukit 10 m, dan tetap 0 m di jalan datar | Pakai cara titik balik yang sudah ada di `ClimbCounter` (T27.3). Tanjakan rute GPX memakai aturan lama yang sama, jadi ikut. T38.3c |
| 17 | Rumus barometer menganggap udara di permukaan laut 15 °C. Di udara panas, beda tinggi terbaca terlalu kecil | Naik 1.000 m: terbaca 967 m di 25 °C, dan 951 m di 30 °C | Koreksi suhu. T38.3c |
| 18 | Perubahan ketinggian selama jeda dihitung sebagai tanjakan begitu jalan lagi. Contohnya cuaca berubah saat istirahat, atau sepeda naik mobil | Berhenti di jalan datar, ketinggian bergeser 8 m: tanjakan bertambah 8 m | Acuan dimulai lagi setelah jeda. T38.3c |
| 24 | Rencana latihan "Besok" tidak memperhitungkan ride hari ini, padahal kartunya bilang bisa berubah sesuai hasil hari ini. Besoknya rencana dihitung ulang dengan benar saat app dibuka | Hari ini berat (beban 250): besok disarankan interval, seharusnya istirahat. Beban 150: interval, seharusnya santai | Pakai Fitness dikurangi Kelelahan hari ini. T38.3e |

### Kecil
| # | Temuan | Bukti | Saran |
|---|---|---|---|
| 19 | Zona power kosong kalau tidak ada data kecepatan, misalnya power meter di dalam ruangan tanpa GPS | Satu jam 180 W tanpa kecepatan: 0 detik di semua zona | Kecepatan yang tidak diketahui tidak dianggap diam. T38.3e |
| 20 | Cadence maksimum dan titik tertinggi/terendah di detail ride diambil dari grafik yang sudah dirata-ratakan | 80 ride: cadence maksimum tampil 104, asli 118 (nilai tengah). Titik tertinggi meleset 0,4 m, paling jauh 2,9 m | Ambil dari data per detik. T38.3d |
| 21 | Beban latihan dari detak jantung hanya menghitung detik yang punya data, tanpa pemberitahuan | Sensor tersambung separuh ride: beban 84, seharusnya 168 | Aturannya diajukan di rencana T38.3e |
| 22 | Matahari terbenam tanggal 31 Desember dan terbit tanggal 1 Januari meleset satu hari. Jamnya benar, tapi pengingat lampu tidak muncul | Dihitung untuk 2026 sampai 2029 di empat kota | T38.3d |
| 23 | Batas zona di pelatih target berbeda 1 bpm atau 1 W dari zona di ringkasan. Rata-rata segmen dipotong, bukan dibulatkan | HR maks 190: 133 bpm disebut zona 2 di pelatih, zona 3 di ringkasan | Satu sumber batas zona. T38.3d |

Tambahan untuk temuan 8: barometer hanya dikalibrasi sekali di awal. Tekanan udara di daerah tropis naik turun dua kali sehari dengan simpangan lebih dari 1,2 hPa ([Schindelegger, 2014](https://repositum.tuwien.at/bitstream/20.500.12708/174/2/Schindelegger%20Michael%20-%202014%20-%20Surface%20pressure%20tide%20climatologies%20deduced%20from...pdf)). Dari puncak ke lembah itu sekitar 20 m ketinggian dalam enam jam. Dikerjakan di T38.3c.

### Rumus yang sudah benar
Sebagian dijalankan dengan jawaban yang diketahui, sebagian dicek dengan membaca kodenya.

- Jarak dua titik, kecepatan rata-rata, dan jarak lewat auto-pause (selisih 0,1 %). Waktu bergerak lebih sekitar 2 detik tiap berhenti, jadi kecepatan rata-rata turun 1,6 % di ride dengan 40 kali berhenti dalam 36 km.
- NP, W/kg, zona HR dan power, TSS, TRIMP, Fitness/Kelelahan/Form, dan perkiraan FTP, sama dengan rumus sumbernya.
- Kalori per detik (Keytel, dan 1 kJ menjadi 1 kkal).
- Rekor tanpa gangguan sinyal, split, putaran, segmen, lawan bayangan, dan perbandingan ride.
- Jam matahari terbit dan terbenam di Indonesia: selisih paling besar 0,7 menit dari rumus NOAA, di luar temuan 22.
- Skala di file FIT, konversi satuan, sisa jarak rute, dan perkiraan waktu rute.

Tanjakan di HP tanpa barometer sengaja tidak diubah. Aturan sekarang kurang hitung, dan cara titik balik malah menambah 130 sampai 690 m tanjakan palsu dalam 5 jam di jalan datar. Koreksi dari data medan (T27.3) tetap jalan keluarnya.

## 4. Urutan perbaikan
Disetujui pemilik 2026-12-31 (D-357, D-358).

| Urutan | Task | Temuan |
|---|---|---|
| 1 | T38.3 | 1, 2, 3, 4, 6, 9, 11 |
| 2 | T38.3d Rekor dan angka ringkasan | 13, 20, 22, 23. Rekor ride lama dihitung ulang (D-359) |
| 3 | T38.3e Kalori, auto-pause, dan beban latihan | 14, 15, 19, 21, 24 |
| 4 | T38.3b POWER EST | 5, 7 |
| 5 | T38.3c Ketinggian dan tanjakan | 8, 16, 17, 18 |
| 6 | T38.5 | 10, bersama keliling roda |

Temuan 12 ditunda.

## 5. Dugaan yang ternyata salah
| Dugaan | Hasil |
|---|---|
| EST terlalu tinggi di tanjakan dan terlalu rendah di turunan (T38.1 BUGS #3) | Akibat cara mengelompokkan. Dengan kemiringan pembanding: datar 156 W (asli 157), tanjakan 198 W (asli 205), turunan 100 W (asli 79). Sebabnya temuan 7 |
| Derau kecepatan banyak menaikkan EST (T38.1 BUGS #2) | Kecil. Derau 0,3 m/s menaikkan rata-rata 0,6 poin. Memotong nilai negatif setelah dirata-ratakan 5 sampai 30 detik malah memperburuk hasil |
| Jarak GPS kepanjangan karena titiknya bergoyang | Kecil. Di satu ride asli milik pemilik (18 km, direkam Strava, dibuka dengan izinnya) goyangannya 0,3 m per titik. Itu menambah sekitar 0,2 % di 25 km/jam dan 0,8 % di 13 km/jam. Aturan jarak app, ditiru di skrip, berbeda 0,6 % dari jarak Strava. Rumusnya tidak diubah |
| GPS tiap 5 detik (hemat baterai) merusak EST | Kecil. Rata-rata turun 1,8 poin, selisih per 30 detik tetap |

Yang sudah benar: penghitung yang meluap (16 dan 32 bit), paket pendek atau acak, sambung ulang satu alat, nilai basi lebih dari 3 detik, dan perpindahan dari sensor roda ke GPS (14.400 m dari 14.400 m).

## 6. Cara memeriksa
- 12 test sementara mengirim data buatan ke `SensorFusion`, parser, dan `RideRecorder` milik app.
- 23 varian POWER EST dibandingkan di 80 ride perbaikan. Ride uji tidak dipakai.
- Bentuk paket dicek ke definisi resmi Bluetooth SIG ([salinan](https://github.com/oesmith/gatt-xml)).
- Untuk rumus: file hitungan ride, sensor, latihan, rekor, segmen, dan rute di `:core` dibaca dan dibandingkan dengan `05-DATA-MODEL` §3, lalu 14 test sementara menjalankan kode app dengan ride buatan yang jawabannya diketahui. Tanjakan dan cadence juga diuji dengan 80 ride perbaikan.
- Test sementara tidak masuk repo. Test untuk tiap temuan masuk bersama perbaikannya.
- Perubahan di repo hanya dokumen, jadi build dan test tidak dijalankan ulang.

## 7. Keamanan
N/A, tidak ada perubahan kode. Temuan 2, 3, dan 9 adalah validasi input luar (SEC-IN) yang belum lengkap.

## 8. Batas
- Tidak ada sensor asli yang diuji. Seberapa sering temuan 1, 2, 3, dan 9 terjadi di alat sungguhan tidak diketahui.
- Derau ketinggian HP tanpa barometer ditiru dengan simpangan sekitar 4 m. Di simulasi itu rata-rata EST naik sekitar 6 poin.
- Definisi yang bisa dibuka tidak menyebut apakah penghitung roda boleh mundur. Kasusnya tetap dijaga lewat batas di temuan 2.
- Ketinggian "asli" di 77 ride nyata tidak diketahui. Angka 10 % adalah selisih dua cara hitung. Kebenarannya dibuktikan dengan bukit buatan.
- Temuan 15 memakai pola berhenti buatan (percepatan 8 detik dengan 300 W). Besarnya di jalan tergantung lalu lintas.
- Kesimpulan soal jarak GPS berasal dari satu ride dan satu HP. Kolom kecepatan di file itu tidak bisa dijadikan pembanding: di 19 dari 30 menit, garis lurusnya saja sudah lebih panjang dari kecepatan kali waktu.
- Tampilan di layar tidak dibuka di emulator. Yang diperiksa adalah angka yang dikirim ke layar.
- Pencarian jalan pulang, perencana rute, dan ramalan cuaca tidak diperiksa.
