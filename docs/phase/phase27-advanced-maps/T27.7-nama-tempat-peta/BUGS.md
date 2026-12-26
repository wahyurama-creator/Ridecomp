# Bug & temuan — T27.7 Nama tempat di peta

| # | Temuan | Sumber | Status | Perbaikan |
|---|---|---|---|---|
| 1 | Tulisan putih di lencana kuning tidak terbaca di tema terang (kontras 1,6:1), misalnya di kartu Latihan. Lencana merah juga kurang jelas di kedua tema (3,2:1). Bug lama. | Perhitungan warna | fixed | Lencana memakai warna teks milik warna latarnya. Dijaga `ThemeContrastTest`. |
| 2 | Tips di layar Peta menyebut unduhan provinsi "di bawah", padahal daftarnya di atas tips. | Tes emulator | fixed | Kata "di bawah" dan "below" dihapus. |
| 3 | Di layar 320 dp dengan huruf 2.0, tulisan di bar bawah terpotong ("Riwa...", "Lati...", "Sete..."). Tab di atas Riwayat memakai pola yang sama. Bug lama. | Tes emulator | fixed | Tulisan tab mengecil bersama sampai yang terlebar muat. Ukuran biasa tidak berubah. Dijaga `LabelScaleTest`; dilihat di emulator 2026-12-26 dalam dua bahasa. |
| 4 | Peta tersendat yang stabil di 45 gambar per detik hampir tidak terdeteksi: 7% terhitung, 31% di layar. | Tes emulator Task 4c | fixed | Keterlambatan kecil dijumlahkan, bukan hanya jeda di atas 28 ms. Dijaga `MapStutterTest`. |
| 5 | Riwayat kosong di layar 320 dp dengan huruf 2.0 terpotong dan tidak bisa digulir: tombol menjadi "MULAI RIDE...", tautan "Punya backup? Restore dari file" hampir tidak terlihat. Bug lama. | Tes emulator Task 4c | open | Perlu gulir di `EmptyHistory`. Test layarnya tidak bisa jalan di emulator Android 17 karena versi Espresso sekarang; perlu izin memperbarui dependency test. |
