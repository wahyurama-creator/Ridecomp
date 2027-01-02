---
Phase: phase38-akurasi-sensor
Status: done
Depends on: -
Related: [BUGS.md](BUGS.md), D-354, D-355
---

# Feature Report — T38.1: Alat ukur dan angka awal

**Tanggal:** 2026-12-31
**Branch:** `feature/T38.1-alat-ukur`
**Status:** Diterima pemilik 2026-12-31

## 1. Ringkasan
POWER EST sekarang bisa diukur terhadap power meter asli. App tidak berubah. Ride pembandingnya dari GoldenCheetah OpenData (CC0): 10 pengendara (80 ride) untuk memperbaiki rumus, dan 5 pengendara lain (40 ride) khusus untuk menguji hasil akhir.

## 2. Angka awal

Dengan sensor cadence. "Rata-rata sebenarnya" menghitung semua detik bergerak, sama seperti power meter. "Yang tampil" adalah angka di ringkasan ride.

| | 80 ride perbaikan | 40 ride uji |
|---|---|---|
| Rata-rata sebenarnya: selisih tengah | 10,3 % | 7,9 % |
| Rata-rata sebenarnya: dalam 10 % | 40 dari 80 | 23 dari 40 |
| **Yang tampil: selisih tengah** | **16,2 %** | **24,5 %** |
| **Yang tampil: dalam 10 %** | **27 dari 80** | **1 dari 40** |
| Yang tampil: rata-rata terlalu tinggi | 18,7 % | 25,0 % |
| Selisih per 30 detik (median) | 30,0 % | 34,0 % |

Tanpa sensor cadence, selisih tengah yang tampil 17,3 % di ride perbaikan dan 23,8 % di ride uji.

| Medan (80 ride) | Porsi waktu | Power asli | POWER EST |
|---|---|---|---|
| Datar | 63 % | 156 W | 155 W |
| Menanjak (2 % ke atas) | 26 % | 194 W | 217 W |
| Menurun (2 % ke atas) | 11 % | 106 W | 64 W |

Koreksi 2026-12-31 (T38.2): pembagian medan di tabel ini memakai kemiringan dari app, yang terlambat 7 sampai 10 detik. Dengan kemiringan pembanding, tanjakan 198 W (asli 205) dan turunan 100 W (asli 79).

Yang bisa dibaca dari sini:
- Kesalahan yang paling besar dan paling jelas ada di cara menghitung rata-rata ([BUGS #1](BUGS.md)). Kalau itu saja diperbaiki, ride uji yang masuk 10 % naik dari 1 menjadi 23 dari 40.
- Sisanya banyak ikut pengendaranya, dari -22 % sampai +28 %. Kalau tiap ride dikoreksi dengan ride lain dari pengendara yang sama, ride yang masuk 10 % naik dari 40 ke 63 dari 80, dan di ride uji dari 23 ke 28 dari 40. Koreksi itu butuh power meter, jadi ini gambaran batas atas untuk T38.5 dan bukan hasil yang dijanjikan. Penyebabnya bisa posisi badan, ban, berat sepeda, atau power meter yang meleset; datanya tidak bisa membedakan.
- Angka per 30 detik masih kasar.

## 3. Perubahan
| Lapisan | File | Keterangan |
|---|---|---|
| Test `:core` | `PowerEstimateBenchmark.kt`, `PowerEstimateBenchmarkTest.kt` | Memutar ulang ride lewat `SensorRideMetrics`, `ElevationTracker`, dan penghalus kecepatan milik app |
| Skrip | `scripts/power/get_rides.py`, `README.md` | Mengambil sampel ride dengan seed tetap |

Dependency baru, izin, komponen, dan resource: tidak ada.

## 4. Hasil testing
- `./gradlew ktlintCheck detekt lint test koverVerify`: BUILD SUCCESSFUL, 1.658 test, 0 gagal, 2 dilewati. Salah satu yang dilewati adalah pengukuran ini, karena butuh data.
- Tiga test baru memeriksa alatnya: ride buatan yang pas dengan rumus harus berselisih di bawah 1 %, ride yang separuhnya tanpa mengayuh membuktikan BUGS #1, dan berkas ride terbaca benar.
- Tujuh ride dihitung ulang dengan kode Python terpisah. Enam searah dan berdekatan. Satu berbeda karena hitungan pembandingnya memakai percepatan mentah; tanpa percepatan hasilnya kembali dekat (103 W, alat ukur 111 W).
- Satu pengendara uji (`03ca9de9`) dibuang karena power-nya mustahil: di tanjakan hanya 0,79 kali tenaga untuk mengangkat badan dan sepeda, sedangkan 15 pengendara yang dipakai 1,11 sampai 1,58. Dengan data itu EST terlihat 94 % terlalu tinggi. Aturannya berlaku untuk semua pengendara, ada test-nya, dan sampel diambil ulang dari nol sesudahnya.
- Pengambilan kedua dari nol menghasilkan berkas yang sama persis untuk 14 pengendara yang tidak berubah.
- Pasangan berkas dan ringkasan dicek pada satu arsip: 194 dari 194 cocok.
- Uji perangkat, LeakCanary, StrictMode: N/A, kode app tidak berubah.

## 5. Keamanan
Skrip hanya mengunduh lewat HTTPS dari OSF, membatasi ukuran arsip dan isinya, dan membaca arsip tanpa mengekstraknya ke disk. Data anonim dan tidak masuk repo. Poin §D lain: N/A, tidak ada perubahan di app.

## 6. Batas pengukuran
- Lokasi, angin, berat sepeda, ban, dan posisi badan tidak ada di data. Dipakai nilai bawaan app: sepeda 9 kg, aspal, tangan di hoods. Ride beriringan di belakang orang lain juga tidak bisa dikenali.
- Kecepatan dan ketinggiannya berasal dari cycling computer, jadi derau GPS HP dan HP tanpa barometer belum terukur.
- Sampelnya pengguna GoldenCheetah, umumnya pengendara serius. Pemula bisa berbeda.
- Pengendara yang kolom datanya ada yang kosong, ride-nya kurang dari delapan, atau tidak punya tanjakan untuk memeriksa power-nya dilewati.
- Hasil T38.4 (angin) dan T38.5 (ban, CdA) tidak bisa dibuktikan dengan data ini saja.

## 7. Cara menguji
Ikuti [scripts/power/README.md](../../../../scripts/power/README.md).
