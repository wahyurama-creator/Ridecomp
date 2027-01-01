# Cara menambah kota

Kota baru muncul di halaman Badge tanpa rilis. Yang melihatnya: pengguna dengan versi app setelah 0.14.0.

Semua langkah di Mac pemilik, dari folder proyek. Butuh internet, `node` (`brew install node`), dan kunci `~/.ridecomp/ridecomp-site.pem`. Contoh yang sudah jadi: [semarang](semarang/isi.ini).

## Langkah
1. **Siapkan foldernya.** Nama folder menjadi id kota: huruf kecil, angka, dan tanda `-`.
   ```
   scripts/kota.py baru solo
   ```
2. **Isi `isi.ini`** di folder itu. Satu bagian untuk tiap tempat, dan penjelasannya ada di atas tiap baris.
   - **Tanjakan:** cukup titik bawah dan puncaknya. Skrip mencari jalannya di OpenStreetMap lalu menghitung panjang dan naiknya.
   - **Tempat:** titik tengah dan radiusnya.
3. **Buat daftarnya.** Yang salah disebut satu per satu, dan tidak ada yang diunggah.
   ```
   scripts/kota.py buat
   ```
   Tanjakan pertama di satu wilayah butuh unduhan 46 MB data ketinggian. Sesudah itu datanya dipakai lagi dari `build/`.
4. **Cocokkan hasilnya.** Skrip menulis panjang, naik, dan nama jalannya:
   ```
   Tanjakan Gombel: 1,10 km, naik 115 m, rata-rata 10,4 %. Jalan Teuku Umar, Jalan Setiabudi
   ```
   Kalau jalannya salah, isi `lewat` dengan satu titik di jalan yang benar. Gambarnya dilihat dengan `open build/kota.html`: kiri setelah didapat, kanan sebelum didapat.
5. **Unggah.** Skrip menunjukkan yang akan berubah dan bertanya dulu.
   ```
   scripts/kota.py unggah
   ```
   Mau lihat saja tanpa mengunggah: `scripts/kota.py coba`.
6. **Simpan di git:** folder kota ini dan `site/cities`.

App mengecek paling sering seminggu sekali, saat Beranda dibuka. Ride lama ikut dilihat, jadi pengguna yang pernah ke sana langsung dapat badgenya.

## Memilih titik
- Di Google Maps klik kanan tepat di jalannya, lalu klik angkanya untuk menyalin. Meleset sampai 30 m masih bisa.
- **Titik bawah** taruh sesudah semua jalan masuk bergabung. Kalau terlalu ke bawah, pesepeda yang datang dari jalan samping tidak dapat badge.
- **Radius** harus kena jalan yang dilewati pesepeda. Simpang Lima butuh 170 m karena jalannya memutari lapangan, Tugu Muda cukup 100 m.
- Jalan tanah untuk jalan kaki, tangga, dan jalan pribadi tidak dipakai.

## Gambar badge
Tanpa gambar sendiri, tempat itu memakai [tanjakan.svg](TEMPLATE/tanjakan.svg) atau [tempat.svg](TEMPLATE/tempat.svg). Lima warnanya diganti di `isi.ini`, jadi tiap tempat tetap bisa beda.

Untuk gambar sendiri:
1. Di Figma buat frame 100×100 tanpa warna latar, lalu taruh [panduan.svg](TEMPLATE/panduan.svg) paling bawah. Gambar di dalam perisainya.
2. Pakai hanya lima warna yang ditulis di `isi.ini`. Kalau dua warna sama, yang lebih dulu di `isi.ini` yang dipakai.
3. Hapus panduannya, lalu ekspor SVG dengan nama bagiannya. Untuk `[gombel]` namanya `gombel.svg`, di folder kota.

Teks, gradien, bayangan, dan bentuk yang diputar tidak bisa dipakai. Di Figma ubah dulu dengan *Outline stroke* atau *Flatten*, satu per satu supaya warnanya tidak menyatu. Gambar harus tetap terbaca sebesar kuku.

## Mengubah atau membatalkan
- **Teks, warna, atau titik salah:** ubah `isi.ini`, lalu unggah lagi. Jalan hanya dicari ulang untuk tempat yang titiknya berubah.
- **Batal:** hapus bagiannya atau folder kotanya, lalu unggah lagi.
- **Jangan mengganti nama folder dan tulisan di kurung siku** setelah tayang. App menganggapnya tempat lain.
- Badge yang sudah didapat pengguna tidak pernah ditarik.

## Batas
- Paling banyak 200 kota dan 20 tempat per kota.
- Tanjakan 200 m sampai 30 km. Radius tempat 50 sampai 500 m.
- Ketinggiannya mengikuti permukaan, termasuk pohon dan atap. Angka naik bisa meleset beberapa meter.

`jalan.json` ditulis skrip dan ikut disimpan di git. Garis yang sudah tayang jadi tidak berubah sendiri saat petanya diperbarui. Kalau jalannya memang berubah, hapus `jalan.json` kota itu lalu buat lagi; semua jalannya dicari ulang.

Format berkas yang dibaca app: [04-INTEGRATIONS §F](../../docs/core/04-INTEGRATIONS.md).
