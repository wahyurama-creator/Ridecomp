---
Phase: phase38-akurasi-sensor
Status: in-progress
Depends on: [T38.1](../T38.1-alat-ukur/REPORT.md)
Related: [T38.1 BUGS](../T38.1-alat-ukur/BUGS.md)
---

# Feature Report — T38.2: Audit semua sensor

**Tanggal:** 2026-12-31
**Branch:** `feature/T38.2-audit-sensor`
**Status:** Menunggu review pemilik

## 1. Ringkasan
Semua pembacaan sensor diperiksa dengan data buatan, karena pemilik tidak punya sensor. Ada 12 temuan dan 3 dugaan yang ternyata salah. App tidak berubah. Pemilik memilih temuan mana yang diperbaiki.

## 2. Temuan

### Parah: angka ride rusak atau app crash
| # | Temuan | Bukti | Saran |
|---|---|---|---|
| 1 | Dua alat yang mengirim data sejenis masuk ke satu penghitung. Contohnya power meter atau trainer yang juga mengirim cadence, ditambah sensor cadence terpisah | Dua sumber 90 rpm terbaca 4.902.912 rpm. Dua sumber kecepatan roda membuat ride 0,48 km menjadi 221.159 km | Penghitung terpisah per alat. T38.3 |
| 2 | Batas 200 rpm dan 120 km/jam tidak bekerja. Nilai di atas batas ditolak saat masuk (`add`), tetapi layar dan rekaman membaca `current`, yang tanpa batas | 614 rpm lolos. Penghitung roda yang mundur satu putaran, atau kembali ke 0 tanpa terputus, menambah 8,6 juta km. Setelah berhenti lebih dari 64 detik, 0,5 % cadence pertama di atas 200 rpm | Batas dipasang di nilai yang dipakai. T38.3 |
| 3 | Kecepatan GPS yang rusak (NaN) membuat perekaman crash | `IllegalArgumentException: Cannot round NaN value` di `EstimatedPowerModel.watts`. Belum pernah terlihat di HP | Nilai rusak dibuang saat masuk. T38.3 |

### Sedang: angka meleset
| # | Temuan | Bukti | Saran |
|---|---|---|---|
| 4 | Power meter putus dihitung 0 watt, dan hasilnya beda kalau app sempat mati (temuan 1 dan 2 di rencana) | Ride 200 W dengan putus 60 detik: 181 W. Ride yang sama dengan pemulihan: 200 W. Putus permanen di tengah: 101 W. Lap, usaha terbaik, segmen, dan hasil latihan memakai aturan yang sama | Menunggu keputusan pemilik soal aturannya. T38.3 |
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

## 3. Dugaan yang ternyata salah
| Dugaan | Hasil |
|---|---|
| EST terlalu tinggi di tanjakan dan terlalu rendah di turunan (T38.1 BUGS #3) | Akibat cara mengelompokkan. Dengan kemiringan pembanding: datar 156 W (asli 157), tanjakan 198 W (asli 205), turunan 100 W (asli 79). Sebabnya temuan 7 |
| Derau kecepatan banyak menaikkan EST (T38.1 BUGS #2) | Kecil. Derau 0,3 m/s menaikkan rata-rata 0,6 poin. Memotong nilai negatif setelah dirata-ratakan 5 sampai 30 detik malah memperburuk hasil |
| GPS tiap 5 detik (hemat baterai) merusak EST | Kecil. Rata-rata turun 1,8 poin, selisih per 30 detik tetap |

Yang sudah benar: penghitung yang meluap (16 dan 32 bit), paket pendek atau acak, sambung ulang satu alat, nilai basi lebih dari 3 detik, dan perpindahan dari sensor roda ke GPS (14.400 m dari 14.400 m).

## 4. Cara memeriksa
- 12 test sementara mengirim data buatan ke `SensorFusion`, parser, dan `RideRecorder` milik app.
- 23 varian POWER EST dibandingkan di 80 ride perbaikan. Ride uji tidak dipakai.
- Bentuk paket dicek ke definisi resmi Bluetooth SIG ([salinan](https://github.com/oesmith/gatt-xml)).
- Test sementara tidak masuk repo. Test untuk tiap temuan masuk bersama perbaikannya.
- Perubahan di repo hanya dokumen, jadi build dan test tidak dijalankan ulang.

## 5. Keamanan
N/A, tidak ada perubahan kode. Temuan 2, 3, dan 9 adalah validasi input luar (SEC-IN) yang belum lengkap.

## 6. Batas
- Tidak ada sensor asli yang diuji. Seberapa sering temuan 1, 2, 3, dan 9 terjadi di alat sungguhan tidak diketahui.
- Derau ketinggian HP tanpa barometer ditiru dengan simpangan sekitar 4 m. Di simulasi itu rata-rata EST naik sekitar 6 poin.
- Definisi yang bisa dibuka tidak menyebut apakah penghitung roda boleh mundur. Kasusnya tetap dijaga lewat batas di temuan 2.
