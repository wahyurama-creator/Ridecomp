# Bug & temuan — T27.3 Koreksi tanjakan

| # | Temuan | Sumber | Status | Perbaikan |
|---|---|---|---|---|
| 1 | Paket provinsi yang hilang dari daftar tertinggal di HP dan tidak bisa dihapus. | Review agent T27.3b | fixed | Dihapus saat layar Peta dibuka. |
| 2 | Pesan gagal unduh tidak menyebut sebabnya (Wi‑Fi, internet, ruang HP). | Tes emulator T27.3b | fixed | Pesan sendiri per sebab, juga untuk peta provinsi. |
| 3 | Unduhan yang dimulai tepat setelah membatalkan unduhan lain tidak dijeda saat ride dimulai atau app ditinggalkan. Bug lama sejak T11.12. | Pengecekan hasil `/code-review` | fixed | `pause()` melihat job yang aktif, bukan catatan yang bisa dihapus unduhan lama. Ada test. |
| 4 | Ruang terpakai di layar memakai ukuran dari daftar, padahal paket lama yang menunggu pembaruan bisa berbeda. | `/code-review` | fixed | Memakai ukuran file di HP. |
| 5 | Paket ketinggian yang rusak dilaporkan sebagai error PMTiles. | `/code-review` | fixed | Diganti nama menjadi `INVALID_FILE`. |
| 6 | Unduhan kedua bisa berjalan bersamaan dari layar lain. | `/code-review` | wontfix | Keliru: `MapPackDownloads.start` sudah menolaknya. |
| 7 | Pengecekan barometer di main thread. | `/code-review` | wontfix | Keliru: hanya membaca nilai yang sudah disimpan. |
| 8 | Upload Strava bisa berjalan sebelum koreksi, jadi Strava menerima tanjakan GPS. | Review agent T27.3c | fixed | Upload menunggu analisis (D-257). |
| 9 | Ganti nama atau ekspor FIT menulis seluruh baris ride, sehingga bisa menimpa tanjakan yang baru dikoreksi. | Review agent T27.3c | fixed | Hanya kolomnya yang ditulis (`SavedRideEdits`). |
| 10 | Data ketinggian yang tidak bisa dibaca membuat ride baru kehilangan rekor, segmen, dan beban latihan. | Review agent T27.3c | fixed | Hanya koreksinya yang dilewati. Ada test. |
| 11 | Kegagalan saat hitung ulang bisa membuat app crash atau tombol macet. | Review agent T27.3c | fixed | Ditangkap di use case, ada pesan gagal. Ada test. |
| 12 | Pesan "di luar data" muncul juga untuk sebab lain. | Review agent T27.3c | fixed | Alasan dibedakan (`ClimbRecalculation`). |
| 13 | Tes migrasi 15 ke 16 gagal setiap versi database naik. | Tes emulator T27.3c | fixed | Tes membuka database dengan semua migrasi. |
