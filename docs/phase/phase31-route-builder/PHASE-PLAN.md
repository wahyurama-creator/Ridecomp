# Rencana Fase 31 — Buat rute sendiri

Status & checklist: [STATUS.md](STATUS.md) · Indeks: [../../MEMORY.md](../../MEMORY.md)

**Judul di roadmap:** Fase 31 — Buat rute sendiri

**Hasil/tujuan:** Pengguna membuat rute dengan mengetuk peta di tab Rute. Garis mengikuti jalan tanpa internet, titiknya bisa diubah, lalu rute disimpan atau dibagikan sebagai GPX.
**Status saat dokumen ini dibuat:** ⬜ Belum mulai (0/6), rencana disetujui pemilik 2026-12-25 (D-266).

**Mockup:** [Buat rute sendiri](https://claude.ai/artifact/UNAiPccbzpZAPE2Ar2ngow), pilihan pemilik: A, ketuk titik (2026-12-25).

**Catatan fase:** Tidak ada dependency, izin, atau layanan luar baru. Pencari jalan memakai data jalan di paket peta provinsi (D-261), ketinggian memakai paket tanjakan (D-252).

## Yang sudah ada dan dipakai ulang
- Pembaca petak dan penyusun jaringan jalan T27.0 (`core/engine/wayback`). Sekarang hanya membaca paling jauh 2,4 km di sekitar pesepeda, dan mencari jalan ke garis rute, belum ke satu titik.
- `TerrainClimb` dan paket ketinggian untuk tanjakan, `ClimbDetector` dan `TurnDetector` untuk tanjakan dan belokan.
- `RouteBuilder`, `RouteRepository`, `GpxWriter`, FileProvider, dan peta detail Fase 19.
- Rute buatan sendiri disimpan sebagai rute biasa, jadi panduan ride, peringatan keluar jalur, ghost, dan jalur balik langsung berlaku.

## Daftar task
- [x] T31.1 Pencari jalan antara dua titik di `:core`, ditambah pengukuran.
  - Hasil per potongan: garis, jarak, dan jenisnya (ikut jalan atau garis lurus).
  - Ukur waktu dan memori untuk potongan 1, 5, 10, dan 20 km di desa, Yogyakarta, dan Jakarta. Batas panjang potongan ditetapkan dari hasil ini. Sasaran di HP low-end: potongan 5 km paling lama 1 detik. Kalau tidak tercapai, lapor pemilik sebelum lanjut.
- [x] T31.2 Aturan mengedit rute di `:core`: tambah, geser, hapus, sisip, balik arah, tutup dan buka putaran, hapus semua, urungkan. Tanpa UI, semua aturan di bawah punya unit test.
- [x] T31.3 Layar Buat rute: peta, lembar titik, daftar titik, peta belum diunduh.
- [ ] T31.4 Grafik tanjakan: angka ketinggian dan kilometer, warna kemiringan, keterangan tanjakan, nomor titik, bisa disentuh.
- [ ] T31.5 Simpan, bagikan GPX, dan ubah rute yang sudah disimpan. Room v18 menyimpan titik ketukan, dengan migrasi dan tesnya. Tombol "Buat rute" di tab Rute.
  - Daftar di tab Rute jadi ringkas (permintaan pemilik 2026-12-25): bentuk garis kecil, nama, jarak, nanjak, dan asal rute. Tanpa gambar peta per baris. Ketuk barisnya untuk membuka detail, petanya ada di sana.
- [ ] T31.6 Uji menyeluruh: semua kasus di bawah di emulator, layar 320 dp, huruf besar, TalkBack, ride simulasi di rute buatan sendiri, dan build release. HP asli bersama pemilik.

## Kasus yang harus benar

### Menambah titik dan mencari jalan
| # | Kasus | Yang terjadi |
|---|---|---|
| 1 | Ketukan paling jauh 60 m dari jalan (sampai 500 m saat peta diperkecil) | Titik menempel ke jalan. |
| 2 | Ketukan jauh dari jalan (sawah, danau) | Titik tetap di tempatnya, disambung garis lurus putus-putus. |
| 3 | Tidak ada jalan yang nyambung (sungai, pulau lain) | Garis lurus putus-putus dan pemberitahuan, tidak diam-diam. |
| 4 | Potongan lebih dari 20 km, atau lebih dari sekitar 10 km di kota padat (T31.1) | Sama seperti 3, dengan saran menambah titik di antaranya. |
| 5 | Jalan satu arah | Dipatuhi. Tol, tangga, dan jalan pribadi tidak dipakai (aturan T27.0). |
| 6 | Dua titik di tempat yang sama atau ketukan ganda | Titik kedua diabaikan. Batasnya 10 m dari titik sebelum atau sesudahnya, berlaku juga saat menggeser (T31.2). |
| 7 | Mengetuk cepat berkali-kali | Titik langsung muncul, garis menyusul sesuai urutan. Hasil lama tidak menimpa yang baru. |
| 8 | Titik ke-101 | Ditolak dengan pemberitahuan. Kalau garisnya lebih dari 50.000 titik (batas GPX), rute tidak bisa disimpan. |
| 9 | Rute menyeberang batas provinsi | Jalan dibaca dari semua paket yang mencakupnya. Bagian tanpa paket jadi garis lurus. |

### Mengedit
| # | Kasus | Yang terjadi |
|---|---|---|
| 10 | Hapus titik tengah | Dua tetangganya disambung lewat jalan, nomor diurutkan ulang. |
| 11 | Hapus titik awal atau akhir | Titik di sebelahnya jadi awal atau akhir. |
| 12 | Hapus sampai tinggal satu atau nol titik | Garis dan grafik hilang, Simpan mati, petunjuk "Ketuk peta" muncul lagi. |
| 13 | Geser titik | Hanya potongan di kiri dan kanannya yang dihitung ulang, setelah jari dilepas. Selama digeser tampil garis lurus sementara. |
| 14 | Geseran dibatalkan atau keluar layar | Titik kembali ke tempat semula. |
| 15 | Titik dan garis berdempetan | Titik terdekat yang dipilih. Titik menang atas garis, garis menang atas tambah titik. |
| 16 | Garis lewat jalan yang sama dua kali, lalu diketuk | Titik disisipkan di lintasan pertama. |
| 17 | Balik ke awal | Titik akhir sama dengan titik 1. Menggeser titik 1 ikut menggeser akhirnya, titik baru disisipkan sebelum pulang. Tombolnya berubah jadi "Buka putaran". |
| 18 | Hapus titik 1 saat putaran tertutup | Titik 2 jadi awal sekaligus akhir. Kurang dari dua titik: putaran terbuka. |
| 19 | Balik arah | Jalan dicari ulang karena ada jalan satu arah, jadi jaraknya bisa berubah. |
| 20 | Urungkan | Berlaku untuk semua perubahan, 50 langkah terakhir. Potongan yang pernah dihitung diambil dari memori. |
| 21 | Hapus semua | Tanpa dialog, bisa diurungkan. |

### Peta dan data tanjakan
| # | Kasus | Yang terjadi |
|---|---|---|
| 22 | Paket peta belum ada | Layar "Peta daerah ini belum diunduh": unduh, atau pakai garis lurus. Sepulang dari unduhan, garis lurus dihitung ulang jadi ikut jalan. |
| 23 | Tanpa paket dan tanpa internet | Peta kosong, jadi tombol garis lurus disembunyikan dan hanya unduh yang ditawarkan. |
| 24 | Paket dihapus atau rusak saat layar terbuka | Garis yang ada tetap. Potongan baru jadi garis lurus. |
| 25 | Paket tanjakan belum ada | Grafik diganti ajakan mengunduh. Total nanjak tampil "–", bukan 0. |
| 26 | Paket tanjakan hanya mencakup sebagian | Grafik terputus di bagian itu dan total nanjak ditandai belum lengkap. |
| 27 | Rute sangat pendek atau datar | Skala tinggi paling kecil 20 m, supaya jalan datar tidak tampak seperti gunung. |
| 28 | Satuan imperial | Grafik, jarak, dan daftar titik mengikuti setelan. |

### Aplikasi dan penyimpanan
| # | Kasus | Yang terjadi |
|---|---|---|
| 29 | Tombol kembali saat ada titik belum disimpan | Ditanya dulu: buang atau lanjut. Kalau lembar titik terbuka, kembali hanya menutup lembarnya. |
| 30 | Android mematikan aplikasi, layar diputar, bahasa diganti | Titik, putaran, dan nama kembali. Riwayat urungkan tidak. |
| 31 | Simpan ditekan saat garis masih dihitung | Tombol menunggu hitungan selesai. Ketukan ganda hanya menyimpan sekali. |
| 32 | Ada potongan garis lurus saat menyimpan | Diingatkan bahwa bagian itu tidak mengikuti jalan. Tetap boleh disimpan. |
| 33 | Nama kosong, terlalu panjang, atau berisi `<` `&` | Nama kosong diisi "Rute 4,7 km". Paling panjang 100 huruf. Isi GPX di-escape. |
| 34 | Penyimpanan penuh | Pesan gagal, rute di layar tidak hilang. |
| 35 | Ubah rute buatan sendiri | Titiknya terbuka lagi dan rute yang sama diperbarui. Kalau paket petanya sudah dihapus, garis lama tetap dipakai sampai titik di sebelahnya diubah. |
| 36 | Rute dari GPX atau dari ride | Tidak punya titik ketukan, jadi tombol "Ubah" tidak ada. |
| 37 | Rute sedang dipakai ride yang berjalan | Tidak bisa diubah sampai ride selesai. |
| 38 | Sedang merekam ride | "Buat rute" tidak tersedia, supaya peta kedua tidak mengganggu perekaman di HP RAM kecil. |
| 39 | Bagikan GPX tanpa menyimpan | Boleh. File sementara lewat FileProvider dan dibersihkan. Hasilnya harus bisa di-import lagi dengan jarak yang sama. |
| 40 | Backup dan restore | Titik ketukan ikut. Backup lama tanpa titik ketukan tetap bisa dipulihkan. |

### Daftar rute
| # | Kasus | Yang terjadi |
|---|---|---|
| 44 | Belum ada rute | Ajakan membuat rute atau import GPX, kedua tombol tetap ada. |
| 45 | Nama panjang atau huruf besar | Nama dipotong dengan titik-titik, jarak dan nanjak tetap utuh. |
| 46 | Rute tanpa data ketinggian | Nanjak tidak ditampilkan, bukan 0 m. |
| 47 | Ratusan rute | Garis kecil dimuat hanya untuk baris yang terlihat, tanpa petak peta dan tanpa internet. |

### Lokasi dan GPS
| # | Kasus | Yang terjadi |
|---|---|---|
| 41 | Peta dibuka | Di sekitar ride terakhir, lalu rute terakhir, lalu provinsi yang petanya diunduh. GPS tidak menyala sendiri. |
| 42 | Tombol posisi saya | GPS menyala sampai posisi didapat, paling lama 30 detik, lalu mati. Juga mati saat layar ditinggal. |
| 43 | Izin lokasi ditolak atau GPS mati | Pemberitahuan. Membuat rute tetap bisa. |

## Keputusan (D-266, disetujui pemilik 2026-12-25)
1. **Lingkup PRD §4.4 ditambah:** membuat rute di peta offline. Navigasi belokan dengan hitung ulang penuh tetap di luar lingkup.
2. **Rute tersimpan bisa diubah lagi.** Butuh Room v18. Tanpa ini, satu titik yang salah setelah disimpan berarti membuat ulang dari nol.
3. **Tidak tersedia saat merekam** (kasus 38).
4. **Putaran otomatis (pilihan D di mockup) tidak termasuk.** Dinilai lagi setelah hasil ukur T31.1.

## Risiko
- **Kecepatan di HP RAM kecil.** Ini yang paling belum pasti, karena itu diukur lebih dulu di T31.1. Kalau berat, batas panjang potongan diperpendek.
- **Sambungan jalan yang salah.** Di uji T27.0 sekitar 2% di Jakarta, hampir nol di Yogyakarta dan desa. Pengguna melihat garisnya dan bisa menggeser titik. Teks simpan menyebut rute perlu dicek sebelum berangkat.
- **Ketinggian dari satelit.** Jembatan dan terowongan bisa terbaca sebagai tanjakan.

## DoD
- Semua kasus di atas punya unit test atau bukti uji emulator, dicatat per nomor di laporan task.
- GPS, peta, dan berkas paket dilepas saat layar ditutup (09 §1). Tidak ada koordinat di log.
- Rute buatan sendiri dipakai ride simulasi sampai selesai: petunjuk belok, tanjakan, dan peringatan keluar jalur berjalan.
