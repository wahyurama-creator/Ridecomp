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
