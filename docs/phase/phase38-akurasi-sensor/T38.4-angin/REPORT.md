---
Phase: phase38-akurasi-sensor
Status: done
Depends on: [T38.1](../T38.1-alat-ukur/REPORT.md)
Related: [T38.3b](../T38.3b-power-est/REPORT.md), D-354, D-370
---

# Feature Report — T38.4: Angin di POWER EST

**Tanggal:** 2027-01-01
**Branch:** `feature/T38.4-angin`
**Status:** Selesai diukur. Fitur tidak dibuat, atas delegasi pemilik 2027-01-01

## 1. Ringkasan
Angin dari data cuaca hampir tidak membuat POWER EST lebih tepat, jadi tidak dipasang (D-370). Tidak ada kode app yang berubah.

Diukur di 193 ride nyata yang punya power meter dan lokasi. Hasil dengan 25 % dari angin di ketinggian 10 m, kekuatan yang terbaik untuk semuanya bersama:

| Angin rata-rata di ketinggian 10 m | Ride | Selisih per 30 detik, tanpa angin | Dengan angin | Selisih rata-rata ride, tanpa angin | Dengan angin |
|---|---|---|---|---|---|
| Di bawah 3 m/s | 138 | 17,5 % | 16,9 % | 3,7 % | 3,5 % |
| 3 sampai 5 m/s | 46 | 21,4 % | 20,3 % | 6,2 % | 6,5 % |
| 5 m/s atau lebih | 7 | 22,2 % | 20,2 % | 2,6 % | 2,2 % |

Selisih per 30 detik turun 1 sampai 2 poin. Rata-rata per ride, yang dibaca pengendara di ringkasan, praktis tetap: berangkat melawan angin dan pulang didorong angin saling menutup.

## 2. Cara mengukur
- **Data ride:** "Estimating Power without Measuring it" oleh Lemaitre dan Lemaitre, [Zenodo 1202440](https://zenodo.org/records/1202440), lisensi CC-BY 4.0. Berisi 1.057 berkas FIT dari 4 pengendara. 713 memenuhi syarat (ada power, posisi, ketinggian, dan minimal 2.400 detik). Diambil acak paling banyak 60 per pengendara: 193 ride, 2 di antaranya terlalu pendek setelah disaring.
- **Data angin:** arsip Open-Meteo per jam untuk tanggal dan tempat ride itu, dibulatkan ke 0,1 derajat (sekitar 11 km).
- Berat dan CdA tidak ada di data, jadi dicari per pengendara dari separuh ride lalu diuji di separuh lainnya. Tabel di atas memakai rata-rata kedua hasil itu; dengan nilai yang dicari ulang untuk tiap kekuatan angin, kesimpulannya sama.
- Yang dibandingkan hanya potongan 30 detik yang dikayuh terus, supaya meluncur tidak mengaburkan hasil.
- Arah angin dipastikan benar: dengan tanda terbalik selisih per 30 detik memburuk di semua kelompok.

Kekuatan angin terbaik berbeda per pengendara: 0,1 sampai 0,2 untuk dua orang, 0,4 sampai 0,5 untuk dua lainnya. Satu angka untuk semua orang akan salah bagi sebagian. Memakai angin 10 m apa adanya membuat hasil lebih buruk daripada tanpa angin.

## 3. Kenapa tidak dipasang
- Angin di jalan ditentukan rumah, pohon, dan lembah. Data cuaca memberi satu angka untuk petak belasan kilometer.
- Pengukuran ini memakai arsip cuaca, yang dibuat setelah kejadian. Di app yang ada hanya ramalan, jadi hasilnya tidak akan lebih baik dari tabel di atas.
- Harganya: permintaan data tambahan, hanya jalan kalau Cuaca dinyalakan dan ada internet, dan angka POWER EST yang berbeda antara ride dengan dan tanpa internet.

## 4. Yang tidak diuji
- Hanya 7 ride dengan angin 5 m/s atau lebih. Untuk daerah yang selalu berangin kencang, hasilnya bisa lain.
- Pengendaranya dari Eropa. Angin di Indonesia umumnya lebih lemah, jadi manfaatnya kemungkinan lebih kecil lagi.

## 5. Bisa dibuka lagi kalau
Ada ukuran angin di sepeda, atau pemilik memutuskan 1 sampai 2 poin per 30 detik cukup berharga. Skrip ukurnya tidak ikut repo; caranya ditulis di atas.

## 6. Keamanan & privasi
Berkas ride memuat lokasi pengendara lain. Hanya dipakai di komputer kerja, tidak dicetak, tidak masuk repo. Permintaan angin memakai titik tengah ride yang dibulatkan.
