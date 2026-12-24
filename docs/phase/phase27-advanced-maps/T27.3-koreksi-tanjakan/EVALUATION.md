---
Phase: phase27-advanced-maps
Status: menunggu file ride pemilik
Depends on: T27.2 (pilihan sumber data)
Related: D-148 (kasus 698 m vs 17 m)
---

# Uji awal — T27.3: ukuran dan ketepatan Copernicus GLO-30

**Tanggal:** 2026-12-24
**Status:** Ukuran terbukti kecil. Ketepatan baik di jalan biasa, kurang baik di jembatan. Belum diuji dengan ride D-148. Belum ada kode app.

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
