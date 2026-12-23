---
Phase: phase27-advanced-maps
Status: menunggu keputusan pemilik
Depends on: -
Related: T27.3 (koreksi tanjakan), T11.12 (paket peta per provinsi), D-148
---

# Evaluasi — T27.2: Sumber data ketinggian offline

**Tanggal:** 2026-12-24
**Status:** Evaluasi selesai, belum ada data atau kode yang dipakai. Menunggu keputusan pemilik.

## 1. Rekomendasi
Pakai **Copernicus GLO-30**, dikemas per provinsi seperti paket peta offline (T11.12). Lisensinya tegas mengizinkan
penyebaran dan perubahan, datanya bisa diunduh tanpa akun, dan ketelitiannya paling baik di antara data yang bebas dipakai.

**Yang perlu diputuskan pemilik:** setuju memakai Copernicus GLO-30 dan mencantumkan teks sumbernya di app?

## 2. Mengapa perlu
HP tanpa barometer menghitung tanjakan dari ketinggian GPS, yang melayang. Kasus D-148: ride 9,5 km mencatat 698 m, sedangkan
Strava 17 m. Setelah diperbaiki masih ±273 m, karena layangan GPS tidak bisa dibedakan dari tanjakan sungguhan. Dengan peta
ketinggian, tanjakan dihitung dari posisi, bukan dari ketinggian GPS.

## 3. Perbandingan
| Sumber | Jarak titik | Boleh disebarkan di app? | Catatan |
|---|---|---|---|
| **Copernicus GLO-30** | ±30 m | Ya. Pasal 4: reproduksi, distribusi, dan perubahan, gratis, tanpa batas waktu. Wajib mencantumkan sumber dan pernyataan tanggung jawab (pasal 6). | Mengukur permukaan, termasuk pucuk pohon dan atap. Kesalahan di lahan terbuka < 0,55 m. |
| NASADEM (SRTM diolah ulang) | ±30 m | Ya, "tanpa batasan" menurut NASA | Data tahun 2000. Kesalahan di lahan terbuka ±1,5 m. Cadangan yang baik. |
| FABDEM | ±30 m | Tidak aman: lisensinya nonkomersial | Copernicus tanpa pohon dan bangunan, paling cocok secara teknis. |
| DEMNAS (BIG) | ±8 m | **Tidak ditemukan.** Halaman resminya tidak memuat syarat penyebaran. | Paling rinci untuk Indonesia. Perlu daftar akun, dan izin tertulis BIG sebelum dipakai. |

Angka ketelitian berasal dari studi global. Tidak ditemukan angka khusus Indonesia.

## 4. Ukuran
Diukur dari server datanya: petak S08 E110 (1° × 1°) 46,0 MB dan S09 E110 5,5 MB (sebagian besar laut). DI Yogyakarta
menutup sekitar seperempat satu petak, jadi perkiraannya ±12 MB sebelum dikecilkan. Dengan hitungan yang sama, Jawa Timur
±180 MB. Ini terlalu besar untuk HP low-end, jadi data harus dikecilkan, misalnya dengan membulatkan ketinggian atau memakai jarak titik
±60 m. Hasilnya **belum diuji** dan menjadi langkah pertama T27.3. Paketnya opsional dan terpisah dari paket peta.

## 5. Cara pakai yang diusulkan (T27.3)
1. Skrip di `scripts/maps` memotong data per provinsi dan mengemasnya menjadi format petak sederhana. Tidak ada library baru di app.
2. Paket diunggah di GitHub Releases yang sama dengan paket peta, dengan pemeriksaan SHA-256 yang sudah ada.
3. Setelah ride selesai, tanjakan dihitung ulang dari jejaknya, hanya untuk ride tanpa barometer dan hanya bila seluruh jejak
   tercakup paket.
4. Angka asli tetap disimpan. Ringkasan menyebutkan bila tanjakannya sudah dikoreksi.

## 6. Risiko
- Jembatan, terowongan, dan jalan di tepi tebing terbaca salah, karena data mengukur permukaan di sekitarnya.
- Di bawah pohon rapat, tinggi pohon ikut terbaca. Perlu dihaluskan dan diuji dengan ride yang tanjakannya diketahui.
- Ketelitian koreksi belum terbukti. T27.3 harus mulai dengan uji pada ride pemilik dari D-148 (acuan 17 m) sebelum ada UI.

## 7. Teks sumber yang wajib tampil
> produced using Copernicus WorldDEM-30 © DLR e.V. 2010-2014 and © Airbus Defence and Space GmbH 2014-2018 provided under
> COPERNICUS by the European Union and ESA; all rights reserved

Ditambah: "The organisations in charge of the Copernicus programme by law or by delegation do not incur any liability for any use
of the Copernicus WorldDEM-30".

## 8. Sumber
- [Lisensi Copernicus GLO-30](https://documentation.dataspace.copernicus.eu/APIs/SentinelHub/Data/DEM/resources/license/License-COPDEM-30.pdf) (dibaca penuh)
- [NASADEM di NASA Earthdata](https://www.earthdata.nasa.gov/data/catalog/lpcloud-nasadem-hgt-001)
- [FABDEM di katalog GEE](https://gee-community-catalog.org/projects/fabdem/index.md): CC BY-NC-SA 4.0. Situs Bristol menyebut lisensi nonkomersial lain untuk V1-0.
- [DEMNAS, BIG](https://big.go.id/en/content/produk/demnas)
- Ketelitian lahan terbuka: Simard dkk. 2024, dari ringkasan hasil pencarian; artikelnya tidak dibaca langsung.
