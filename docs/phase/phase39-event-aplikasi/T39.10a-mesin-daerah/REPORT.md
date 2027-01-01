---
Phase: phase39-event-aplikasi
Status: done
Depends on: [T39.5](../T39.5-mesin-event/REPORT.md), [T39.2](../T39.2-mesin-badge/REPORT.md)
Related: D-380, D-413 sampai D-418, [bugs](BUGS.md), [mockup T39.1](../T39.1-mockup-badge-event/REPORT.md)
---

# Feature Report — T39.10a: Mesin badge daerah dan isi Semarang

**Tanggal:** 2027-01-01
**Branch:** `feature/T39.10a-mesin-daerah`
**Status:** Diterima pemilik 2027-01-01

## 1. Ringkasan
App sekarang tahu ride mana yang melewati tempat terkenal di satu kota, lalu memberi badgenya. Delapan tempat di Semarang sudah siap. Badgenya **belum tampil di layar mana pun**; halaman, medali, dan kartu share dibuat di T39.10b.

- **Daftar kota** diambil dari situs dan bertanda tangan seperti event. Kota baru tidak butuh rilis.
- **Setelah ride disimpan,** app melihat kotak wilayah ride itu. Jalurnya baru dibaca kalau ada tempat di dekatnya. Selama merekam tidak ada yang dihitung.
- **Ride lama** dilihat sekali di belakang, dan dilihat lagi kalau daftar tempat di dekatnya bertambah.
- **Badge jatuh ke ride pertama** yang sampai di sana. Kalau semua tempat satu kota sudah didapat, badge kota ikut masuk.

## 2. Isi Semarang
| Tempat | Syarat | Panjang, naik, rata-rata |
|---|---|---|
| Gombel | Jalan Setiabudi, dari Jatingaleh ke puncak | 1,10 km, 115 m, 10,4 % |
| Sigar Bencah | Jalan Kolonel H. Imam Soeparto | 1,47 km, 145 m, 9,9 % |
| Trangkil | Jalan Kolonel HR Hardijanto, sampai daerah Trangkil | 1,60 km, 136 m, 8,5 % |
| Gedong Songo | Jalan ke gerbang candi, setelah semua jalan masuk bergabung | 1,43 km, 203 m, 14,2 % |
| Simpang Lima | Dalam 170 m dari tengah lapangan | |
| Tugu Muda | Dalam 100 m dari tugu | |
| Kota Lama | Dalam 120 m dari Gereja Blenduk | |
| Goa Kreo | Dalam 150 m dari gerbang dan parkiran | |

Jalur dan titiknya dari OpenStreetMap, ketinggiannya dari Copernicus GLO-30. Dua tanjakan dicocokkan dengan data tanjakan pesepeda: [Pom Bensin – Top Sigben](https://www.bikeclimbs.com/climb/indonesia/central-java/semarang/bulusan/pom-bensin---top-sigben) 1,51 km dan 136 m, [UNNES](https://bikeclimbs.com/climb/indonesia/central-java/semarang/gunung-pati/unnes-climb1) yang melewati Trangkil 2,95 km dan 172 m.

## 3. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `City`, `CitySpot`, `SpotGoal`, `Emblem` | Isi daftar dan batas-batasnya |
| | `SpotMatcher`, `CityVisits` | Pencocokan ride dan pemberian badge |
| | `CityBook`, `CheckCitiesUseCase`, `FindRideSpotsUseCase` | Ambil daftar, lihat ride |
| | `ProcessSavedRidesUseCase`, `BadgeBook` | Langkah baru di urutan yang sudah ada |
| Data (`:data`) | `ride_spots`, `CityRepositoryImpl` | Skema v22, migrasi 21 ke 22 |
| Platform | `CitiesJson`, `AndroidSiteFiles`, `SiteJson` | Pembaca daftar. Penyimpan dan alat bantunya sekarang dipakai bersama event |
| Presentation | `HomeViewModel` | Mengecek daftar kota sesudah event |
| Isi | `site/kota-sumber/semarang.json` | Belum diunggah ke situs |

## 4. Dependency baru
Tidak ada. Izin juga tidak bertambah.

## 5. Resource & siklus hidup
- Jaringan: satu permintaan paling sering seminggu sekali, dari Beranda, tidak saat merekam, dan tidak kalau event dimatikan. Daftar Semarang 8 KB.
- Di emulator, 63 ride lama selesai dilihat kurang dari 0,6 detik, termasuk satu ride 49 km dengan 16.456 titik.
- Kalau ride dimulai di tengah pekerjaan, sisanya dilanjutkan di kesempatan berikutnya.
- Tidak ada GPS, alarm, wakelock, atau service baru.

## 6. Hasil testing
- `./gradlew ktlintCheck detekt lint test koverVerify assembleDebug`: BUILD SUCCESSFUL, 2.045 test, 0 gagal, 2 dilewati. Sebelum task ini 2.004.
- `assembleRelease`: BUILD SUCCESSFUL, APK arm64 17,4 MB.
- Test database di emulator Android 17: 23 dari 23 lulus (`CityRepositoryTest`, `RideCompMigrationTest`).
- `CitySourcesTest` mensimulasikan 50 ride di tiap tanjakan Semarang dengan GPS yang meleset belasan meter. Semuanya mendapat badge tanjakan itu saja. Arah turun tidak pernah.
- 18 perubahan sengaja: 15 ketahuan test. Satu lagi (id kota ganda) lolos, lalu testnya diperbaiki dan sekarang ketahuan. Dua tetap lolos: pembatalan coroutine saat membaca jalur, dan satu titik garis yang salah ketik di `semarang.json`. Yang kedua dicegah di T39.10c, karena garisnya dibuat skrip.

Uji di emulator memakai database v21 dengan 58 ride, ditambah lima ride buatan di jalan Semarang yang asli. Situsnya diganti kait sementara yang sudah dicabut, dengan kunci khusus uji yang sudah dihapus.

| Kasus | Hasil |
|---|---|
| Update dari v21 | Ride dan badge lama utuh, semua ride dilihat |
| Gombel dinaiki dua kali | Badge untuk ride pertama |
| Turun Sigar Bencah | Tidak dihitung |
| Ride tanpa GPS | Dilewati, tanpa error |
| Tempat terakhir didapat | Badge Semarang masuk |
| App dibuka ulang | Tidak bertanya ke situs, tidak menghitung ulang |
| Daftar bertambah kota lain seminggu kemudian | Terambil. Jalur ride di Semarang tidak dibaca lagi |
| Rekam ride dengan GPS simulasi | Selama merekam tidak ada yang dicek. Setelah disimpan badgenya masuk |
| Ride itu dihapus | Badgenya ikut hilang, yang lain tetap |
| Halaman Badge | Hitungannya tetap, badge kota belum ikut |

Tidak ada crash atau laporan LeakCanary.

## 7. Keamanan
- **Input luar (1):** daftar hanya dibaca kalau tanda tangannya benar, juga salinan di HP. Ukuran (1 MB), kedalaman, jumlah kota (200), tempat (20 per kota), titik garis, teks, warna, dan huruf di gambar emblem dibatasi. Kota yang salah dilewati, yang lain tetap jalan. 3.000 daftar rusak tidak membuat app gagal.
- **Privasi (8):** semua orang mengunduh daftar yang sama. Pencocokan di HP, posisi tidak dikirim. Log tidak berisi posisi.
- Poin lain: tidak ada komponen, izin, PendingIntent, rahasia, atau dependency baru. Kueri memakai Room.

## 8. Penyimpangan dari rencana dan mockup
- **Gombel:** mockup menulis 1,49 km dan 7,7 %, dihitung dari Jatingaleh yang masih datar. Garisnya sekarang mulai setelah semua jalan masuk bergabung, jadi 1,1 km dan 10 % (D-417). Tulisan di emblemnya menjadi "10%".
- **Goa Kreo:** titiknya di gerbang, karena goanya ada di seberang jembatan dan hanya bisa dicapai dengan jalan kaki.

## 9. Risiko & batas yang diketahui
- Ketinggian Copernicus mengikuti permukaan, termasuk pohon dan atap. Angka naik bisa meleset beberapa meter.
- Batas atas Trangkil ada di dataran pertama sesudah permukiman Trangkil, 160 m di atas laut. Jalannya masih naik lagi ke arah UNNES. Disetujui pemilik.
- Hapus ride belum menyebut badge kota yang ikut hilang ([BUGS](BUGS.md) nomor 1).
- Belum dicoba di HP sungguhan dan belum ada ride asli di delapan tempat itu.

## 10. Cara menguji
1. `scripts/check-site.sh cities` memeriksa isi Semarang dengan pembaca app (sejak T39.10c; testnya sekarang `SiteCitiesTest`).
2. Di app baru terlihat setelah T39.10b selesai dan daftar diunggah ke situs.
