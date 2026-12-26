---
Phase: phase27-advanced-maps
Status: in-progress
Depends on: T27.4, T27.6
Related: D-64, D-90, D-129, D-258, D-259, D-271, D-272, D-273, D-276
---

# Rancangan — T27.7: Nama daerah dan tempat di peta

![Tiga tingkat, zoom jauh, dan Setelan](mockup.png)

Data gambar: © OpenStreetMap contributors, OpenMapTiles, OpenFreeMap, Overture Maps Foundation. Gambar dibuat di browser, belum dari app.

## Tujuan
Pengguna melapor peta tidak menampilkan nama kota, kecamatan, wilayah, dan tempat seperti Indomaret atau masjid. Pesepeda perlu tahu
sedang di mana dan di mana bisa berhenti, dengan atau tanpa internet, di 38 provinsi.

## Lingkup
- Nama kota, kecamatan, desa, dan jalan.
- Ikon dan nama tempat di peta ride, peta detail, dan pembuat rute.
- File tempat per provinsi untuk 38 provinsi, dirilis bersamaan.
- Tingkat detail otomatis sesuai HP, bisa diganti pengguna.

Di luar lingkup: cari tempat, ketuk untuk info, jam buka. Gambar kecil di Riwayat dan kartu bagikan tetap tanpa teks.

## Pilihan sumber data
| Pilihan | Plus | Minus |
|---|---|---|
| A. Paket Protomaps zoom 15 | Skrip sudah ada | 38 provinsi 1,3 GB menjadi 3,4 GB, tempat di kota besar sekitar setengah peta online |
| B. File tempat dari OpenStreetMap | Kecil, tanpa unduh ulang peta | Daerah sepi tetap sepi |
| **C. B ditambah Overture (dipilih pemilik)** | Paling lengkap, daerah sepi ikut terisi | Perlu saring data ragu dan buang yang dobel |

Tidak dipakai: data Google Maps (aturan dan biaya), unduh massal dari server peta online (dilarang aturan proyek), ambil tempat dari internet
saat ride (baterai, kuota, sinyal), semua tempat di dalam APK.

### Hasil uji 2026-12-26
OpenStreetMap dari Geofabrik, Overture rilis 2026-12-16.0, batas keyakinan 0,8, batas wilayah memakai kotak provinsi.

| | DKI Jakarta | Papua |
|---|---|---|
| OpenStreetMap | 41.885 | 1.432 |
| Tambahan Overture | 85.662 | 3.345 |
| Total | 127.547 | 4.777 |
| Ukuran file | 2,98 MB | 0,20 MB |
| Tempat terbanyak dalam satu kotak zoom 14 | 2.857 | 241 |

## Data
- Tempat Overture di bawah keyakinan 0,8 (bengkel: lihat di bawah), tanpa nama, atau tutup dibuang. Gerbang dan portal juga dibuang.
- Kalau tempat yang sama ada di kedua sumber, yang dari OpenStreetMap dipakai. Pencocokan di uji awal terlalu longgar
  ("rawamangun" dianggap sama dengan "SCT Rawamangun Jakarta Timur") dan harus diperketat.
- **Bengkel paling penting (pemilik, 2026-12-26).** Urutan saat nama bertabrakan: bengkel dan toko sepeda, lalu tambal ban dan bengkel motor,
  lalu tempat penting lain. Bengkel mobil masuk lapis penting dengan urutan terakhir.
- Batas keyakinan khusus bengkel sepeda, bengkel motor, dan tambal ban: 0,65. Di Jakarta bengkel dan toko sepeda naik dari 141 menjadi 228,
  dan contoh nama yang dibaca mutunya mirip. Di uji awal bengkel hampir kosong karena kategorinya belum dipetakan.
- Setiap file memuat satu lapis `places`, urut dari yang paling penting di tiap kotak. App menyaring menurut `rank`.
- Lisensi: ODbL (OpenStreetMap), CDLA-Permissive-2.0, Apache-2.0, dan CC0 (Overture). Sumber dicantumkan di peta dan halaman Lisensi.

## Unduhan
- Satu item per provinsi: peta dan tempat bersama. Pengguna lama hanya mengunduh file tempatnya.
- File tempat provinsi dipakai saat online maupun offline. Tanpa file itu, peta online menampilkan tempat dari OpenStreetMap.
- Tempat dari paket peta dan dari file tempat tidak boleh tampil dobel.

## Tingkat detail
| | Mati | Ringan | Sedang | Lengkap |
|---|---|---|---|---|
| Kota, kecamatan, desa | Ya | Ya | Ya | Ya |
| Nama jalan | Tidak | Jalan besar, jalan kecil mulai zoom 16 | Semua | Semua |
| **Bengkel sepeda, tambal ban, bengkel motor** | Tidak | Ya | Ya | Ya |
| Minimarket, tempat ibadah, SPBU, rumah sakit, bengkel mobil | Tidak | Ya | Ya | Ya |
| Warung, kafe, sekolah, hotel, bank, ATM, taman | Tidak | Tidak | Ya | Ya |
| Toko lain, kantor, jasa | Tidak | Tidak | Tidak | Ya |

Tingkat otomatis menurut RAM (D-273):

| RAM HP | Tingkat awal |
|---|---|
| Sampai 3 GB | Mati |
| 4–6 GB | Ringan (D-274) |
| Di atas 6 GB | Ringan (D-274) |

- Layar Peta punya satu baris "Detail peta" yang membuka halaman sendiri ([mockup](mockup-detail-peta.png), D-275): saklar "Pilih otomatis" (default menyala), contoh peta gelap dan terang, dan empat pilihan: Nama daerah (tingkat "Mati" di dokumen ini), Ringan, Sedang, Lengkap.
- Jenis yang butuh RAM lebih besar dari HP ini ditanyakan dulu sebelum disimpan. Contoh peta berupa gambar bawaan, direkam dari peta asli aplikasi.
- Setelan menyebut RAM HP dan tingkat yang cocok. Pengguna bebas memilih tingkat lain. Tingkat yang terlalu berat diberi tanda
  "Bisa tersendat di HP ini" dan ditanyakan sekali sebelum disimpan.
- Otomatis turun satu tingkat saat mode hemat baterai Android menyala. HP sampai 3 GB sudah di tingkat terendah. Pilihan manual tidak diubah.
- Pilihan baru langsung berlaku di peta yang sedang terbuka. Posisi kamera, rute, dan jejak tetap.

### Saat peta tersendat (D-276)
- Aplikasi mengukur kelancaran selama peta digeser. Peta diam dan 3 detik pertama setelah peta terbuka atau berganti tingkat tidak dihitung.
- Setelah 10 detik gerakan dengan lebih dari 25% frame terlambat (hitungan mulai lagi tiap 30 detik gerakan), muncul kartu "Peta tersendat di HP ini": ganti ke tingkat lebih ringan, atau
  tetap pakai. Sedang dan Lengkap ditawari Ringan, Ringan ditawari Nama daerah, Nama daerah tidak ditawari apa-apa.
- Aplikasi tidak pernah menurunkan tingkat sendiri. "Ganti" tersimpan sebagai pilihan manual, jadi "Pilih otomatis" mati.
- "Tetap pakai" diingat sampai pengguna memilih tingkat lain.
- Kartu yang belum dijawab muncul sekali tiap aplikasi dijalankan. Di Buat rute letaknya di setengah atas layar, supaya Undo dan Simpan terlihat;
  kartu tidak muncul saat pertanyaan unduh peta tampil atau di halaman nama rute.
- Selama ride tidak ada kartu. Yang tersendat saat ride ditawarkan di peta pertama yang dibuka setelah ride disimpan atau dibuang.
- Halaman "Detail peta" menandai tingkat itu "Peta tersendat saat dipakai di HP ini", dan memilihnya lagi ditanyakan dulu.
- Catatan ini permanen, hanya ada di HP, dan tidak ikut backup RideComp. Modelnya ikut disimpan, jadi catatan yang tersalin ke HP model lain diabaikan.
- Tidak terlihat oleh pengukur: jeda di atas 500 ms (dianggap jari diam), sendatan saat peta melompat mengikuti posisi sekali per detik, dan waktu
  dari gambar selesai sampai tampil di layar. Hitungan yang belum cukup hilang saat aplikasi ditutup.

## Tampilan
- Zoom jauh: kota dan kecamatan. Lebih dekat: desa. Zoom ride: jalan dan tempat.
- Tempat penting tampil mulai zoom 14, tempat umum 15, tempat lainnya 16. Tingkat Ringan menamai jalan kecil mulai zoom 16.
- Nama yang bertabrakan disembunyikan. Urutan menang: kota, kecamatan, desa, jalan besar, tempat penting (bengkel dulu), jalan kecil, lalu tempat umum
  dan lainnya (D-272). Di dalam file tempat, urutan antar tempat hanya berlaku dalam satu kotak peta.
- Nama daerah dan jalan besar digambar di atas rute dan jejak ride. Tempat, ikon, dan nama jalan kecil di bawahnya. Posisi selalu paling atas.
- Masjid dan gereja memakai ikon berbeda.
- Font ikut di dalam app supaya jalan tanpa internet. Tidak ada library baru di app.

Di zoom ride, Sedang dan Lengkap hampir sama karena tempat kecil kalah saat bertabrakan. Bedanya baru jelas saat peta diperbesar.

## Risiko dan urutan
1. Ukur kelancaran dan memori dengan file Jakarta sebelum bagian lain dibangun. Hasilnya di [EVALUATION.md](EVALUATION.md).
2. Emulator bisa meniru RAM kecil, tetapi tidak prosesor lemah. Hasilnya bukan bukti untuk HP murah.
3. Ukuran 36 provinsi lain belum diukur.
4. Unggah 38 file ke GitHub menunggu izin pemilik.

## Diserahkan ke pembuat
Nama kelas, zoom awal tiap jenis tempat, bentuk ikon, format versi file, dan alat pembuat file di Mac (alat baru ditanyakan dulu).

`core/12-FEATURE-SPECS.md` §7.2 menyebut layar ride tidak menampilkan nama jalan. Bagian itu diperbarui bersama kodenya.
