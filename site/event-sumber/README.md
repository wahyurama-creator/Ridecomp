# Cara membuat event musiman

Event baru muncul di app tanpa rilis. Yang melihatnya: pengguna dengan versi app setelah 0.14.0.

Semua langkah di Mac pemilik, dari folder proyek. Butuh `cwebp` (`brew install webp`) dan kunci `~/.ridecomp/ridecomp-site.pem`.

## Langkah
1. **Siapkan foldernya.** Nama folder menjadi id event: huruf kecil, angka, dan tanda `-`.
   ```
   scripts/event.py baru merdeka-2027
   ```
2. **Isi `isi.ini`** di folder itu. Penjelasan dan contohnya ada di atas tiap baris.
3. **Taruh empat gambar** di folder yang sama, PNG atau JPG:

   | Nama file | Ukuran | Dipakai di | Panduan |
   |---|---|---|---|
   | `story.png` | 1080×1920 | Latar kartu share Story | [panduan-story.png](TEMPLATE/panduan-story.png) |
   | `kotak.png` | 1080×1080 | Latar kartu share Kotak | [panduan-kotak.png](TEMPLATE/panduan-kotak.png) |
   | `banner.png` | 1080×450 | Lembar penjelasan di Beranda | [panduan-banner.png](TEMPLATE/panduan-banner.png) |
   | `badge.png` | 512×512, latar transparan | Medali di Beranda dan halaman Badge | [badge-kosong.svg](TEMPLATE/badge-kosong.svg) |

   Di Canva atau Figma, taruh gambar panduannya sebagai lapisan paling bawah, lalu hapus sebelum ekspor. Ukuran dua atau tiga kali lipat juga boleh.
   Jangan menulis judul atau angka di gambar: app yang menulisnya. Gambar badge harus tetap terbaca sebesar kuku, jadi satu bentuk saja.
4. **Periksa.** Yang salah disebut satu per satu, dan tidak ada yang diunggah.
   ```
   scripts/event.py buat
   ```
5. **Unggah.** Skrip menunjukkan yang akan berubah dan bertanya dulu.
   ```
   scripts/event.py unggah
   ```
   Mau lihat saja tanpa mengunggah: `scripts/event.py coba`.
6. **Simpan di git:** folder event ini dan `site/events`.

Unggah sekitar dua minggu sebelum hari pertama. App mengecek paling sering sekali sehari, saat Beranda dibuka. Gambar diunduh mulai 14 hari sebelum event, dan sesudah itu event jalan tanpa internet.

## Mengubah atau membatalkan
- **Tanggal atau teks salah:** ubah `isi.ini`, lalu `scripts/event.py unggah` lagi. HP mengikuti di pengecekan berikutnya.
- **Batal:** hapus folder eventnya, lalu unggah lagi. Badge yang sudah didapat pengguna tetap ada.
- **Jangan mengganti nama folder** setelah tayang. App menganggapnya event lain, dan pengguna bisa mendapat dua badge.
- Event yang lewat lebih dari tujuh hari dilewati sendiri. Foldernya boleh disimpan untuk dicontek tahun depan.

## Batas
- Tantangannya tiga jenis: jumlah ride, total km, atau satu ride sejauh X km. Jenis lain butuh rilis app.
- Satu event paling lama 60 hari. Paling banyak 20 event sekaligus.
- Kalau dua event berjalan bersamaan, Beranda menampilkan yang berakhir lebih dulu.

Format berkas yang dibaca app: [04-INTEGRATIONS §F](../../docs/core/04-INTEGRATIONS.md).
