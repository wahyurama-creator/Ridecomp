---
Phase: phase27-advanced-maps
Status: menunggu keputusan pemilik
Depends on: T27.2 (pilihan sumber data)
Related: D-148 (kasus 698 m vs 17 m)
---

# Uji awal — T27.3: ukuran dan ketepatan Copernicus GLO-30

**Tanggal:** 2026-12-24
**Status:** Ukuran terbukti kecil. Ketepatan baik di jalan biasa dan di satu ride sungguhan (§5), kurang baik di jembatan. Ride D-148 sendiri tidak tersedia. Belum ada kode app.

## 1. Ukuran
Kotak yang menutup DI Yogyakarta (0,67° × 0,84°), dibulatkan, disimpan sebagai selisih antartitik, lalu dikompres:

| Jarak titik | Bulat 1 m | Bulat 0,5 m | Bulat 0,25 m |
|---|---|---|---|
| 30 m | 2,7 MB | 3,3 MB | 3,9 MB |
| 60 m | 0,8 MB | **0,9 MB** | 1,1 MB |
| 90 m | 0,4 MB | 0,5 MB | 0,5 MB |

Perkiraan T27.2 (±12 MB) terlalu besar. Dengan perbandingan yang sama Jawa Timur ±14 MB pada 60 m; ini hitungan, belum diukur.

## 2. Ketepatan
Garis jalan dari OpenStreetMap. Kedua jalan pertama hampir terus menanjak, jadi tanjakan sebenarnya kira-kira sama dengan selisih tinggi
ujungnya menurut data yang sama. Data 60 m, dibulatkan 0,5 m, dirata-rata sepanjang 100 m, ambang 2 / 3 / 5 m:

| Jalan | Acuan | Hasil |
|---|---|---|
| Parangtritis, 24,4 km | ±85 m | 88 / 85 / 85 m |
| Kaliurang, 20,1 km | ±676 m | 676 / 676 / 676 m |
| Kyai Mojo – Laksda Adisucipto, 8,7 km, melewati jembatan sungai | Tidak diketahui; ujungnya hanya berbeda 4 m | 56 / 51 / 51 m |

- Jarak titik 60 m sama baiknya dengan 30 m, asalkan dirata-rata.
- Posisi GPS yang meleset ±10 m mengubah hasil jalan ketiga paling banyak 1 m.
- **Jembatan adalah kelemahannya:** data membaca dasar lembah sungai, bukan jembatannya. Merata-rata 300 m menurunkan hasilnya
  ke 29–37 m, tetapi pengaruhnya pada tanjakan pendek sungguhan belum diuji.
- Pemeriksaan pembaca data: puncak Merapi terbaca 2900 m.

## 3. Yang belum terbukti
Acuan di atas berasal dari data yang sama, bukan dari alat ukur lain. Uji yang menentukan adalah ride pemilik dari D-148 (Strava 17 m,
RideComp ±273 m setelah perbaikan). File itu sudah dihapus setelah analisis D-148, jadi perlu diekspor lagi dari HP pemilik.

## 4. Langkah berikutnya
1. Pemilik mengekspor ride D-148 sebagai FIT atau GPX. File hanya dipakai lokal dan tidak di-commit.
2. Hitung tanjakannya dengan 60 m / 0,5 m. Bila jelas lebih dekat ke 17 m daripada ±273 m, lanjut ke desain. Bila tidak, koreksi tidak dibuat.

## 5. Uji dengan ride sungguhan (2026-12-24)
Pemilik mengirim ride lain, bukan ride D-148: ±18 km, direkam app Strava, tanjakan 116 m menurut filenya. Ketinggian di file itu menjadi acuan.
Data 60 m, dibulatkan 0,5 m; angka = tanjakan pada ambang 3 / 5 m:

| Bagian | File Strava | DEM, rata-rata 100 m | DEM, rata-rata 200 m |
|---|---|---|---|
| Seluruh ride | 120 / 117 m | 129 / 125 m | **119 / 112 m** |
| 9 km pertama, hampir datar | 18 / 18 m | 22 / 18 m | **16 / 12 m** |
| 5,5 km berbukit | 99 / 99 m | 107 / 107 m | **103 / 100 m** |
| 3,7 km terakhir, datar | 3 / 0 m | 0 / 0 m | 0 / 0 m |

- Beda ketinggian file dengan DEM: median 0,8 m, 90% titik antara −7 dan +4 m.
- Posisi GPS yang digeser ±5–20 m mengubah hasil seluruh ride menjadi 111–125 m.
- Bagian datar mirip kasus D-148. Di sana DEM meleset paling banyak 6 m, sedangkan ride D-148 dari ketinggian GPS masih kelebihan ±256 m.

**Batasnya:** satu ride. Tidak diketahui apakah Strava sudah mengoreksi ketinggian di file itu. Rata-rata 200 m dipilih setelah melihat data ini,
jadi perlu dipastikan dengan ride lain.

**Kesimpulan:** cukup untuk melanjutkan ke rencana T27.3 tanpa ride D-148.
