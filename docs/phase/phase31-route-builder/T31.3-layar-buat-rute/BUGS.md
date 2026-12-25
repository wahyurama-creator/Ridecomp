# Bug & temuan — T31.3 Layar Buat rute

| # | Temuan | Sumber | Status | Perbaikan |
|---|---|---|---|---|
| 1 | Sepulang dari layar unduh, peta pindah ke koordinat 0,0 di laut. | Emulator | fixed | Posisi lama dibaca sebelum peta baru melaporkan posisi awalnya. |
| 2 | Setelah aplikasi dimatikan Android, peta kembali ke posisi pembuka, bukan ke posisi terakhir. | Emulator | fixed | Posisi terakhir selalu dipulihkan. |
| 3 | Setelah memilih garis lurus, tidak ada jalan ke unduhan peta. | Emulator | fixed | Tombol unduh di panel utama. |
| 4 | Di 320 dp, titik terpilih tertutup keterangan dan "Selesai" terpotong dua baris. | Emulator | fixed | Peta bergeser sampai titik terlihat, dan urungkan disembunyikan di lembar itu. |
| 5 | Keterangan "Ketuk peta" menutupi peta saat daftar titik terbuka. | Emulator | fixed | Keterangan tidak tampil di daftar. |
| 6 | Ride yang dimulai dari tile atau widget saat layar ini terbuka: peta kedua tetap bisa tampil selama merekam. | Code review | fixed | Peta dan GPS layar ini berhenti selama ride, titiknya tetap ada. |
| 7 | Setelah "Balik arah" atau urungkan, lembar titik bisa menunjuk titik lain dengan nomor yang sama. | Code review | fixed | Lembar ditutup kalau titiknya sudah bukan yang sama. |
| 8 | Titik yang menempel di sebelah titik terpilih tidak bisa dipilih dengan ketukan. | Code review | fixed | Sentuhan tanpa geseran dihitung sebagai ketukan. |
| 9 | Saat jari kedua membatalkan geseran, peta menerima sisa sentuhan tanpa awalnya. | Code review | fixed | Peta menunggu sentuhan berikutnya. Belum dicoba dengan dua jari. |
| 10 | Semua kesalahan GPS ditelan dan tampil sebagai "posisi tidak ditemukan". | Code review | fixed | Hanya izin yang dicabut yang ditangani, dengan pesan izin. |
| 11 | Peta bisa melompat ke tempat pembuka setelah posisi pengguna ditemukan. | Code review | fixed | Tempat pembuka tidak menimpa posisi yang sudah ada. |
| 12 | Data titik tersimpan yang terpotong bisa membuat layar crash. | Code review | wontfix | Data hanya ditulis layar ini dan selalu utuh. |
