# Bug & temuan — T31.3 Layar Buat rute

| # | Temuan | Sumber | Status | Perbaikan |
|---|---|---|---|---|
| 1 | Sepulang dari layar unduh, peta pindah ke koordinat 0,0 di laut. | Emulator | fixed | Posisi lama dibaca sebelum peta baru melaporkan posisi awalnya. |
| 2 | Setelah aplikasi dimatikan Android, peta kembali ke posisi pembuka, bukan ke posisi terakhir. | Emulator | fixed | Posisi terakhir selalu dipulihkan. |
| 3 | Setelah memilih garis lurus, tidak ada jalan ke unduhan peta. | Emulator | fixed | Tombol unduh di panel utama. |
| 4 | Di 320 dp, titik terpilih tertutup keterangan dan "Selesai" terpotong dua baris. | Emulator | fixed | Peta bergeser sampai titik terlihat, dan urungkan disembunyikan di lembar itu. |
| 5 | Keterangan "Ketuk peta" menutupi peta saat daftar titik terbuka. | Emulator | fixed | Keterangan tidak tampil di daftar. |
