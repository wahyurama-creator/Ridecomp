---
Phase: phase27-advanced-maps
Status: in-progress
Depends on: T27.4, T27.6
Related: D-129, D-258, D-271, D-272, D-273
---

# Ukur kelancaran — T27.7: nama daerah dan tempat di peta

**Hasil: tingkat awal HP lemah (Mati, hanya nama daerah) LULUS.** Saat peta digeser, frame terlambat Mati 0,7% dan peta tanpa nama 0,2%. Memorinya setara.
Ringan 9,4%, Sedang 40,6%, dan Lengkap 41,1%, jadi ketiganya masih tersendat di emulator ini. Tingkat awal untuk HP di atas 3 GB: Ringan (D-274).
Lihat [Pengukuran ketiga](#pengukuran-ketiga-gaya-sekarang).

| Pengukuran | Gaya peta dari commit |
|---|---|
| Pertama | Sebelum 565a811a |
| Kedua | 565a811a |
| Ketiga | d7246b10 (gaya sama dengan 43bdaa35) |

# Pengukuran pertama (sebelum perbaikan)

## Perangkat dan cara
- Emulator Pixel 10 Pro (Android 17, arm64, layar 1280x2856), dijalankan dengan `-memory 3072` (sistem melaporkan 4,0 GB). Mac M-series.
  Emulator menggambar dengan GPU virtual, bukan GPU HP. Angka mutlak tidak berlaku untuk HP asli; yang berguna adalah perbandingan antartingkat.
- Build release (R8 aktif), dibuat sementara `debuggable` agar `run-as` jalan. Penyedia label dan layar uji sementara; tidak di-commit.
- Adegan: `RouteMap` di Blok M (-6,2443; 106,799), zoom ride, tema gelap, online, cache tile hangat, file tempat Jakarta terpasang.
- Tingkat: NONE (label null, app hari ini), OFF, LIGHT, MEDIUM, FULL. 3 putaran, urutan bergantian per putaran.
- Satu run: app dimulai dari nol, tunggu 15 detik, lalu 60 detik geser peta dengan skrip `input swipe` yang sama (siklus 8 geseran yang kembali ke awal).
- Frame diambil dari `dumpsys SurfaceFlinger --latency` untuk layer SurfaceView peta (peta MapLibre memakai SurfaceView, jadi `gfxinfo` tidak melihatnya:
  nilainya 0 sampai 1 frame). Dicuplik tiap detik, duplikat dibuang. "Terlambat" = jarak antarframe di atas 25 ms (1,5 kali 16,7 ms);
  jarak di atas 200 ms dianggap jeda antargeseran dan dibuang. Memori: `dumpsys meminfo` 3 detik setelah run. CPU: waktu `utime+stime` proses selama run.

## Geser peta, online (median dan rentang dari 3 run)
| Tingkat | fps | Frame terlambat | Frame di atas 50 ms | p95 (ms) | PSS total (MB) | Native heap (MB) | CPU 60 dtk (dtk) |
|---|---|---|---|---|---|---|---|
| NONE | 59,1 (58,8-59,6) | 1,8% (1,1-2,4) | 0,0% | 20,2 | 106,5 (103-109) | 46,8 (43-49) | 39,0 (38-43) |
| OFF | 56,6 (55,9-57,6) | 4,9% (4,2-7,5) | 0,0% | 24,5 | 110,2 (109-111) | 50,3 (49-51) | 44,5 (44-51) |
| LIGHT | 36,2 (35,4-38,3) | 65,5% (56,8-68,7) | 0,5% | 36,6 | 115,9 (116-124) | 54,5 (54-63) | 60,5 (60,5-60,8) |
| MEDIUM | 32,1 (32,1-32,4) | 85,6% (85,6-86,1) | 0,7% | 38,5 | 167,9 (153-181) | 105,3 (91-119) | 61,9 (61,9-62,8) |
| FULL | 29,7 (28,1-30,2) | 97,3% (96,2-98,9) | 0,9% | 41,9 | 174,2 (157-183) | 111,5 (94-120) | 63,2 (62,7-64,0) |

Offline (1 run, peta Jakarta terpasang): NONE 59,1 fps, 1,9% terlambat, PSS 91 MB; LIGHT 35,3 fps, 69,8%, PSS 107 MB; FULL 28,0 fps, 99,3%, PSS 165 MB.
Sama dengan online.

## Hasil terhadap batas
| Syarat | Hasil | Putusan |
|---|---|---|
| fps tidak turun | NONE 59 menjadi LIGHT 36 (OFF 57 menjadi LIGHT 36) | **Gagal** |
| LIGHT dibanding OFF: frame terlambat naik paling banyak 2 poin | naik 60,6 poin (4,9% menjadi 65,5%); LIGHT dibanding NONE naik 63,7 poin | **Gagal** |
| LIGHT dibanding OFF: memori naik paling banyak 40 MB | PSS naik 5,7 MB (LIGHT dibanding NONE: 9,4 MB) | Lulus |
| MEDIUM dan FULL: memori | PSS 58-64 MB di atas OFF | Di atas 40 MB (batas hanya untuk Ringan) |

Selisih antartingkat jauh lebih besar dari sebaran antarrun (sebaran terlebar 12 poin pada LIGHT, selisihnya 60 poin), jadi hasilnya bukan derau.
Tidak perlu run tambahan. Jarak antarframe bergeser dari 16,7 ms ke sekitar 30-34 ms: peta menggambar tiap dua refresh, bukan tersendat panjang
(frame di atas 100 ms di bawah 0,2% di semua tingkat). Rasio terlambat tinggi karena nyaris semua frame berjarak 2 refresh.
Satu inti CPU penuh selama geser (60 dari 60 detik) saat ada label; tanpa label 39 detik.

## Baterai (CPU proses, pengganti karena emulator tidak punya baterai)
3 run 60 detik per tingkat, bergantian. Online, peta terbuka.
| Keadaan | NONE | LIGHT | FULL |
|---|---|---|---|
| (a) Peta diam: frame dari peta | 0 | 0 | 0 |
| (a) Peta diam: CPU 60 dtk | 0,05 dtk (0,05-0,06) | 0,06 dtk (0,03-0,07) | 0,06 dtk (0,06-0,07) |
| (b) Mengikuti posisi 20 km/jam, 1 kali per detik: frame | 1192 (1182-1206) | 367 (361-376) | 514 (513-517) |
| (b) Mengikuti posisi: CPU 60 dtk | 15,4 dtk (15,0-15,8) | 9,0 dtk (8,9-9,1) | 16,6 dtk (16,3-16,8) |

- Peta diam: label tidak membuat gambar ulang terus-menerus. **Lulus.**
- Mengikuti posisi: FULL memakai sekitar 8% lebih banyak CPU dari NONE, dengan sepertiga sampai separuh jumlah frame; LIGHT lebih sedikit CPU daripada NONE
  karena peta menggambar jauh lebih sedikit frame (36 lawan 59 fps pada kecepatan geser). Jumlah frame berbeda, jadi CPU tidak bisa dibandingkan langsung.
  **Tidak tegas.** Pemakaian baterai asli hanya bisa dinilai di HP.

## Kebocoran
Buka peta lalu tutup (tombol kembali), 60 putaran, GC paksa (`kill -10`) dan tunggu 6 detik sebelum `dumpsys meminfo`. Hitung `Views`, `Activities`: selalu 0 di kedua tingkat.
| Putaran | FULL PSS (MB) | FULL native (MB) | NONE PSS (MB) | NONE native (MB) |
|---|---|---|---|---|
| 10 | 79,3 | 17,8 | 68,5 | 10,0 |
| 20 | 82,0 | 19,6 | 69,7 | 10,9 |
| 30 | 84,4 | 21,8 | 72,3 | 10,7 |
| 40 | 84,3 | 20,7 | 71,3 | 10,6 |
| 50 | 85,1 | 21,4 | 71,4 | 10,6 |
| 60 | 85,8 | 21,7 | 71,5 | 10,7 |

FULL naik pada 20 putaran pertama lalu mendatar sejak putaran 30 (native 20,7-21,8 MB). NONE mendatar sejak putaran 10. **Tidak ada kebocoran.**
Sebuah run pertama 30 putaran memberi pola sama. Grafik memori (`Graphics`) selalu 0 di emulator, jadi tidak terukur.
Pada build debug dengan LeakCanary: ride, detail, dan perencana masing-masing dibuka dan ditutup 5 kali (15 `MainActivity` diawasi), GC paksa:
tidak ada objek tertahan dan tidak ada heap dump di logcat. StrictMode mencatat 195 `DiskReadViolation`; semuanya dari kode uji sementara
(pembaca file di penyedia label, `getFilesDir` di thread utama), bukan dari kode app. Tidak ada crash.

## Tidak diukur
- Waktu dari buka peta sampai label tergambar, dan porsi waktu geser untuk pemuatan tile: tidak ada cara sederhana, dilewati.
- HP asli: CPU dan GPU HP murah berbeda dari emulator ini; teks di emulator mungkin lebih mahal atau lebih murah dari di HP asli. Angka fps mutlak dan pemakaian baterai nyata
  hanya bisa diukur di HP.
- Hanya Blok M (padat tempat), satu lokasi, satu skrip geser.

## Kesimpulan pengukuran pertama
Memori Ringan dan kebocoran aman, tetapi kelancaran tidak: dengan label, geser peta turun dari 59 ke 36 fps (Ringan) dan 30 fps (Lengkap) di emulator.
Usul waktu itu, membatasi jumlah tempat per kotak, tidak didukung uji di tingkat Ringan; lihat di bawah.

# Penyebab
Dicari dengan membuang satu bagian gaya peta setiap kali, lalu menggeser peta 20 detik dengan skrip yang sama. Tiap baris hanya 1 run (gaya lengkap 2 run),
jadi selisih kecil tidak berarti.

| Yang dibuang dari Ringan | fps | Terlambat |
|---|---|---|
| Tidak ada | 38,8 | 57,3% |
| Tempat dari peta online | 38,0 | 61,2% |
| Animasi muncul dan hilang | 38,2 | 58,3% |
| Nama jalan | 40,3 | 52,1% |
| Ikon | 43,3 | 42,0% |
| Garis tepi huruf | 44,3 | 39,2% |
| `symbol-sort-key` | 47,8 | 28,7% |
| Semua tempat dari file | 53,5 | 14,9% |

Waktu MapLibre menyiapkan satu frame (median dari satu geseran 12 detik per baris):

| Gaya | Perintah gambar | Waktu (ms) |
|---|---|---|
| NONE lama | 37 | 9,3 |
| OFF lama | 41 | 9,1 dan 11,3 (2 geseran) |
| LIGHT lama | 69 | 26,4 |
| LIGHT lama tanpa `symbol-sort-key` | 51 | 20,8 |
| FULL lama | 85 | 34,8 |
| NONE baru | 21 | 5,9 |
| OFF baru | 25 | 7,2 |
| LIGHT baru | 37 | 17,5 |
| LIGHT baru tanpa lapisan bengkel terpisah | 33 | 10,7 |
| MEDIUM baru | 43 | 21,5 |
| FULL baru | 43 | 21,0 |

Yang didukung data:
- **Lapisan nama jauh lebih mahal daripada bagian peta lain.** NONE lama dan LIGHT baru sama-sama 37 perintah, tetapi LIGHT butuh hampir dua kali waktunya.
  Jumlah perintah saja tidak menjelaskan biayanya.
- **`symbol-sort-key` memperparahnya.** Satu lapisan digambar terpisah untuk ikon, tepi huruf, dan huruf di setiap kotak peta; kunci ini memecahnya lagi per nilai.
- **Penyiapan buffer dan pengiriman data ikut berperan.** Di OpenGL tiap perintah nama menulis buffernya sendiri. Kotak zoom 14 yang diperbesar juga membuat
  MapLibre mengirim ulang data nama di tiap frame selama peta bergerak: 193 KB di LIGHT. Pembagian biaya antara perintah, buffer, pengiriman, dan
  penempatan nama tidak diketahui.
- **Mengurangi tempat penting di tingkat Ringan hampir tidak menolong**: 1 sampai 5 bengkel per kotak 19,9 ms, semua tempat penting 21,0 ms (1 geseran
  per gaya). Untuk tempat umum dan lainnya, dan untuk Sedang dan Lengkap, ini tidak diuji.
- File dengan kotak lebih kecil (zoom 15 dan 16) tidak menolong di Ringan: 23,0 ms, dan file menjadi 5,9 MB.

**Mengikuti posisi.** Kamera melompat sekali per detik, tidak dianimasikan. Tanpa nama, MapLibre menggambar ulang gambar yang sama sampai 300 ms setelah
lompatan. Dengan nama, pengiriman ulang tadi memendekkan masa itu menjadi 30 ms. Frame yang lebih sedikit bukan gerakan yang terpotong.

# Perbaikan
- `symbol-sort-key` dihapus. File tempat kini satu layer. Tiap kotaknya urut dari yang paling penting, jadi bengkel sepeda
  menang atas tempat lain di kotak yang sama. Antar kotak urutannya ditentukan MapLibre.
- Ikon digambar sebagai bagian dari teks: satu lapisan, dua perintah per kotak.
- Garis rute dan posisi dipotong dalam kotak yang lebih besar (zoom 13), dan gambar kedua yang menghaluskan tepi warna hijau, taman, dan air dimatikan.
  Ini mempercepat semua tingkat, termasuk peta tanpa nama.
- Versi yang diukur menyederhanakan garis rute terlalu kasar: di tikungan bisa meleset 3,6 m. Sesudahnya `tolerance` dibuat 0,025, sehingga paling jauh
  sekitar 0,5 m (dihitung dengan geojson-vt dan pengaturan MapLibre). Titik garisnya lebih banyak, tetapi peta tidak melambat; lihat pengukuran ketiga.
- Semua tempat tetap ada. File Jakarta dibuat ulang: 2.658.388 menjadi 2.618.414 byte. File Papua: 173.326 menjadi 170.512 byte.
- Zoom awal nama mengikuti keputusan pemilik. Urutan yang diukur: nama jalan mengalahkan semua tempat kecuali bengkel, dan bengkel di atas rute.
  Urutan itu sudah diganti; yang berlaku ada di D-272.

Perintah gambar per frame: NONE 37 menjadi 21, OFF 41 menjadi 25, LIGHT 69 menjadi 37, FULL 85 menjadi 43. MEDIUM sekarang 43.

# Pengukuran kedua (setelah perbaikan)
Gaya peta dari commit 565a811a, sebelum urutan nama diganti. Perangkat, adegan, skrip, dan batas sama dengan pengukuran pertama. Median dan rentang dari 3 run 60 detik.

| Tingkat | fps | Terlambat | Terlambat sebelumnya | p95 (ms) | PSS (MB) | CPU 60 dtk (dtk) |
|---|---|---|---|---|---|---|
| NONE | 59,9 (59,3-60,0) | 0,3% (0,2-1,2) | 1,8% | 20,1 | 108,7 (97-109) | 29,8 (29-35) |
| OFF | 59,5 (59,4-59,8) | 0,9% (0,3-1,0) | 4,9% | 20,1 | 103,7 (100-108) | 33,4 (33-36) |
| LIGHT | 52,3 (49,4-52,5) | 15,8% (15,1-22,4) | 65,5% | 33,7 | 118,1 (114-122) | 55,6 (55-58) |
| MEDIUM | 43,3 (42,9-44,8) | 38,1% (34,6-39,9) | 85,6% | 37,5 | 144,3 (131-162) | 60,3 (59-61) |
| FULL | 43,1 (42,9-43,4) | 40,3% (38,6-40,4) | 97,3% | 37,5 | 158,7 (135-162) | 60,4 (60-61) |

| Mengikuti posisi, 60 dtk | NONE | LIGHT | FULL |
|---|---|---|---|
| Frame | 1283 (1281-1299) | 389 (384-391) | 590 (589-593) |
| Terlambat di dalam gerakan (sebelumnya) | 2,2% (5,9%) | 19,7% (63,9%) | 19,8% (94,4%) |
| CPU (dtk, sebelumnya) | 10,1 (15,4) | 5,7 (9,0) | 10,4 (16,6) |

Peta diam: 0 frame di ketiga tingkat, CPU di bawah 0,1 detik per menit.

| Syarat | Hasil | Putusan |
|---|---|---|
| Ringan paling banyak 2 poin di atas Mati | 14,9 poin | **Gagal** |
| Memori Ringan paling banyak 40 MB di atas Mati | 14,4 MB | Lulus |
| Mengikuti posisi semulus peta tanpa nama | 19,7% lawan 2,2% | **Belum** |
| Peta diam tidak menggambar | 0 frame | Lulus |
| Kebocoran, 30 kali buka dan tutup di tingkat Lengkap | PSS 76,8 (putaran 5), 78,5 (10), 79,6 (20), 79,9 MB (30); `Views` dan `Activities` 0 | Lulus |

## Sisa biaya
Lapisan bengkel yang terpisah di atas nama jalan mahal. Tanpa lapisan itu Ringan menjadi 7,3% (6,8-10,3), sedangkan gaya yang diukur 15,3% (14,8-18,8)
di sesi yang sama (3 run 60 detik, bergantian). Urutan baru di D-272 juga tidak memakai lapisan itu; hasilnya di pengukuran ketiga.

Percobaan lain di gaya baru, 20 detik per run, dengan Ringan 7,9 sampai 16,3% sebagai pembanding (bengkel masih di bawah nama jalan):
- Tanpa nama jalan 2,8%, satu run. Jarak antarnama jalan dua kali lipat 7,4 dan 9,6%; nama jalan mendatar 8,0 dan 8,5%.
- Tanpa garis tepi bangunan dan dengan dua lapisan jalan digabung 3,8 dan 5,0%, sedangkan Mati ikut turun ke 0,4%. Tetap tidak lulus, tepi bangunan
  hilang, dan memori naik sekitar 10 MB, jadi tidak dipakai.

Frame yang terlambat datang berkelompok. Sebabnya tidak ditemukan.

## Batas pengukuran
Di emulator sebagian perintah gambar menunggu jawaban dari Mac, jadi biayanya mungkin lebih besar daripada di HP. Besarnya di HP tidak diketahui. Hanya Blok M yang diukur.

# Pengukuran ketiga (gaya sekarang)
Gaya peta dari commit d7246b10, dengan urutan nama D-272 dan garis rute yang lebih teliti. Perangkat, adegan, dan skrip sama dengan sebelumnya.
Batasnya baru (D-273): Mati dibanding NONE. Median dan rentang dari 3 run 60 detik, bergantian.

| Tingkat | fps | Terlambat | Terlambat di 565a811a | p95 (ms) | PSS (MB) | CPU 60 dtk (dtk) |
|---|---|---|---|---|---|---|
| NONE | 59,9 (59,0-60,1) | 0,2% (0,2-0,9) | 0,3% | 20,0 | 107,5 (93-115) | 31,3 (31-33) |
| OFF | 59,6 (59,4-59,6) | 0,7% (0,6-0,9) | 0,9% | 20,2 | 106,5 (97-109) | 35,5 (35-36) |
| LIGHT | 55,2 (55,0-55,2) | 9,4% (9,4-9,7) | 15,8% | 32,1 | 115,8 (107-120) | 51,4 (51-52) |
| MEDIUM | 43,1 (42,5-43,5) | 40,6% (38,2-42,4) | 38,1% | 37,4 | 152,8 (134-158) | 60,1 (60-61) |
| FULL | 42,8 (42,7-43,9) | 41,1% (37,5-41,4) | 40,3% | 37,3 | 154,3 (142-156) | 60,3 (60-61) |

| Syarat | Hasil | Putusan |
|---|---|---|
| Mati paling banyak 2 poin di atas NONE | 0,5 poin | Lulus |
| Memori Mati paling banyak 40 MB di atas NONE | 1,0 MB lebih rendah, masih dalam sebaran | Lulus |
| Peta diam tidak menggambar | 0 frame di NONE, OFF, LIGHT, dan FULL; CPU paling banyak 0,11 detik per menit | Lulus |
| Kebocoran, 30 kali buka dan tutup di FULL | PSS 79,4 (putaran 5), 81,0 (10), 80,7 (20), 78,6 MB (30); `Views` dan `Activities` 0 | Lulus |

## Mengikuti posisi
3 run 60 detik, posisi pindah sekali per detik.

| | NONE | OFF | LIGHT | FULL |
|---|---|---|---|---|
| Frame | 1272 (1272-1293) | 304 (285-305) | 392 (390-398) | 592 (576-594) |
| Jeda terlambat per menit | 30 (28-31) | 35 (34-39) | 63 (52-63) | 99 (98-105) |
| Bagian dari frame | 2,4% | 16,6% | 19,3% | 18,8% |
| CPU (dtk) | 10,2 | 3,6 | 5,4 | 10,2 |

Persentase OFF tinggi karena jumlah framenya seperempat NONE. Jumlah jeda terlambatnya sendiri hampir sama, sekitar satu setiap dua detik, dan biasanya
32 ms. Batas 2 poin hanya untuk geser peta, jadi tidak menilai bagian ini.

## Rekaman panjang
Lintasan buatan 4 jam, 14.400 titik, berkelok, 2 run 60 detik per gaya. "Lama" adalah gaya sebelum 565a811a.

| | Terlambat, lama | Terlambat, sekarang | fps, lama | fps, sekarang |
|---|---|---|---|---|
| NONE | 9,3% (8,7-9,9) | 0,2% (0,1-0,2) | 55,1 | 59,9 |
| OFF | 18,5% (18,4-18,6) | 1,0% (1,0-1,1) | 50,7 | 59,4 |

Garis yang lebih teliti tidak membuat peta tanpa nama lebih lambat dari dulu. Dengan rekaman panjang, Mati tetap kurang dari 1 poin di atas NONE.

## Dilihat di layar
Gelap dan terang, dengan rute dan lintasan berkelok di Blok M:
- Ringan dan Lengkap di zoom ride: minimarket tampil, nama jalan terbaca, tidak ada ikon di atas garis. Garis menutupi sebagian ikon dan nama tempat
  yang dilewatinya, sesuai D-272. Nama jalan besar menutupi garis di beberapa titik.
- Mati: hanya nama daerah. Di zoom ride sering hanya satu atau dua nama yang terlihat, di zoom 13 banyak.
- Zoom 17: garis mengikuti lintasan tanpa patahan yang mengganggu. Garis putus-putus jalan kembali rapi. Warna kecepatan tetap mulus di zoom 17 (gelap; tema terang dilihat di zoom awal layar detail).
- Titik posisi menempel di garis. Di zoom 17 letaknya meleset paling banyak 1,4 piksel dari yang seharusnya, tidak terlihat mata.

## Kesimpulan
Mati aman sebagai tingkat awal HP sampai 3 GB, menurut emulator. Ringan membaik dari 15,8% ke 9,4% tetapi tidak semulus Mati. Sedang dan Lengkap hampir sama
beratnya. HP asli belum diukur.

# Pengukuran keempat (pengukur di dalam aplikasi)
Untuk D-276. Build release, `RouteMap` tanpa rute, mengikuti posisi di Blok M, file Jakarta, geser peta 60 detik per run. Skrip geser dan cara
membaca SurfaceFlinger sama dengan sebelumnya, tetapi tanpa garis rute dan lintasan, jadi angkanya tidak sebanding langsung dengan pengukuran ketiga.

## Biaya pengukur
Tingkat Ringan, build sebelum (d8a8a29b) dan sesudah bergantian. Median dan rentang.

| | Run | fps | Terlambat | p95 (ms) | PSS (MB) | CPU 60 dtk (dtk) |
|---|---|---|---|---|---|---|
| Sebelum | 5 | 57,7 (55,6-58,1) | 4,2% (3,5-7,7) | 22,8 | 104 (102-107) | 45,4 (44,6-49,6) |
| Sesudah | 5 | 56,9 (56,1-57,8) | 5,9% (4,1-7,3) | 28,3 | 106 (101-117) | 49,1 (45,4-49,5) |
| Sebelum, dikompilasi penuh | 8 | 57,2 (56,1-58,6) | 5,2% (2,8-7,1) | 26,0 | 107,5 (101-110) | 47,3 (43,7-49,1) |
| Sesudah, dikompilasi penuh | 8 | 57,5 (55,1-58,3) | 4,8% (3,4-8,5) | 24,3 | 110 (96-111) | 46,2 (44,9-48,8) |

Seri pertama condong ke "lebih berat" di 4 dari 5 pasang, jadi diulang dengan kode yang dikompilasi penuh setiap kali dipasang. Di seri kedua selisih
rata-rata per pasang 0,05 poin terlambat dan -0,2 detik CPU: tidak ada biaya yang terukur.

Buka dan tutup peta 30 kali di Ringan: PSS 73,3 (putaran 5), 75,0 (10), 76,0 (20), 75,2 MB (30) sesudah; 74,2, 75,3, dan 78,7 MB (5, 10, 30) sebelum. `Views` dan
`Activities` 0 di keduanya.

## Apakah pengukur melihat hal yang sama dengan layar
| Tingkat (3 run, Ringan 5) | fps | Terlambat di layar (SurfaceFlinger) | Terlambat menurut aplikasi | Tersendat (> 25%) |
|---|---|---|---|---|
| OFF | 59,5 | 0,6% (0,5-0,9) | 0,5% (0,4-0,9) | Tidak |
| LIGHT | 56,9 | 5,9% (4,1-7,3) | 5,7% (4,1-6,6) | Tidak |
| MEDIUM | 44,6 | 35,3% (35,1-42,2) | 32,5% (32,4-38,8) | Ya |
| FULL | 44,3 | 35,6% (33,8-38,1) | 33,4% (32,3-35,5) | Ya |

Versi pertama hanya menghitung jeda tunggal di atas 28 ms. Di FULL jeda rata-rata 21,9 ms, sehingga terhitung 7,3% sementara layar menunjukkan 31,4%.
Sekarang keterlambatan kecil dijumlahkan. HP asli belum diukur.
