---
Phase: phase27-advanced-maps
Status: in-progress
Depends on: T27.4, T27.6
Related: D-129, D-258, D-271
---

# Ukur kelancaran — T27.7: nama daerah dan tempat di peta

**Hasil: GAGAL di fps.** Nama di peta membuat geser peta jauh lebih lambat di emulator. Memori Ringan lulus, kebocoran tidak ada.
Sesuai rencana, perbaikan (batasi tempat per kotak menurut `rank`, Tugas 1) belum dikerjakan; menunggu keputusan pemilik.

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

## Kesimpulan
Memori Ringan dan kebocoran aman, tetapi kelancaran tidak: dengan label, geser peta turun dari 59 ke 36 fps (Ringan) dan 30 fps (Lengkap) di emulator.
Perlu keputusan pemilik: batasi jumlah tempat per kotak menurut `rank` (Tugas 1) lalu ukur ulang dengan skrip yang sama, dan idealnya ukur juga di HP asli.
