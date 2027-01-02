# Bug & temuan — T31.7 Simpan file GPX

| # | Temuan | Sumber | Status | Perbaikan |
|---|---|---|---|---|
| 1 | Salinan kedua bernama `Rute.gpx (1)`, jadi tidak dikenali aplikasi lain. | Emulator | fixed | Tipe file mengikuti yang dikenal HP untuk `.gpx`. |
| 2 | Di halaman rute, menyeret peta kecil tidak menggulir halaman. Di HP kecil petanya hampir memenuhi layar, jadi tombol di bawahnya susah dicapai. Ada juga di 0.13.1. | Emulator | fixed | Peta kecil di halaman rute tidak menerima sentuhan. Untuk menggeser ada tombol layar penuh. |
| 3 | Masalah nomor 2 juga ada di detail ride, dan mungkin di Simpan rute dan halaman segmen yang memakai peta yang sama. | Emulator (detail ride), kode (lainnya) | open | Belum diubah: halaman itu tidak punya tombol layar penuh, jadi cubit untuk memperbesar akan hilang. |
| 4 | Halaman peta di layar ride menampilkan Samudra Atlantik kalau dibuka saat GPS belum dapat posisi. Seharusnya menampilkan rutenya. | Emulator | fixed di [T10.25](../../phase10-beta-release/T10.25-bug-sebelum-rilis/REPORT.md) | Begitu GPS dapat posisi, peta pindah sendiri selama belum digeser (dari kode, belum diuji). |
