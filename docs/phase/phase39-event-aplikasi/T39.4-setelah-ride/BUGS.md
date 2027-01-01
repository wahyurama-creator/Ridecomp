# Bugs — T39.4

| # | Temuan | Bukti | Status |
|---|---|---|---|
| 1 | Ringkasan "Kamu sudah punya 29 badge" terbuka lagi setelah ditutup, karena Beranda masih memegang jawaban lama | Dilihat di emulator, lalu dibuat test yang gagal | fixed, dicek ulang di emulator |
| 2 | Tepi stempel di halaman Paspor terpotong setelah stempel bisa diketuk | Dilihat di emulator | fixed, dicek ulang di emulator |
| 3 | Di layar mendatar, lima badge menumpuk di kiri dengan kolom kosong di kanan | Dilihat di emulator | fixed, dicek ulang di emulator |
| 4 | Animasi medali terukur 85 ms per frame | Emulator saat itu memakai GPU perangkat lunak, dan gulir Setelan sama lambatnya. Dengan GPU Mac, 1 sampai 4 dari sekitar 40 frame tersendat | wontfix, bukan masalah app. Percobaan menggambar medali sekali ke satu lapisan tidak memberi beda yang jelas, jadi dicabut |
| 5 | Selama merekam, jumlah ride dihitung ulang 4 kali setiap 5 detik, untuk pengingat backup, backup Drive, dan antrean setelah ride | Query dicatat selama 59 detik: 44 kali `SELECT COUNT(*)`. Kode lama, tidak disentuh task ini | fixed di [T39.9](../T39.9-uji-menyeluruh/REPORT.md): 44 menjadi 0 |
| R1 | Code review: kalau streak gagal ditandai, misalnya karena HP penuh, layar langsung menutup dan medali ikut tidak tampil | Test yang gagal dulu | fixed: streak ditandai terpisah, sesudah halamannya tampil |
| R2 | Code review: lembar share yang ditutup saat gambar dibuat bisa membagikan sendiri saat dibuka lagi, dan pesan gagal yang lama masih tampil | Test yang gagal dulu | fixed, dicek di emulator |
| R3 | Code review: ride yang analisisnya gagal membuat app menunggu badge tanpa batas | Tidak benar: analisis yang gagal tetap ditandai selesai (`AnalyzeActivitiesUseCase`), jadi penantiannya berakhir | wontfix. Kasus yang mirip, ride yang dilanjutkan, sekarang punya test |
| R4 | Code review: Lanjut bisa diketuk sebelum halamannya siap | Tidak ada tombol selama memuat | wontfix |
| R5 | Code review: tanda ringkasan disimpan bersama `badges.started`, jadi bisa tertimpa atau muncul lagi dari backup | Tanda itu hanya ditulis sekali di hitungan pertama, sebelum ringkasan bisa tampil. Backup yang dibuat sebelum ringkasan ditutup memang memunculkannya sekali lagi | wontfix |
| R6 | Code review: pengguna yang memulihkan backup berisi badge melihat ringkasan lagi | Backup itu juga membawa tandanya. Syarat itu untuk hitungan pertama yang terputus | wontfix |
| R7 | Code review: ganti Story ke Kotak saat gambar dibuat bisa menghasilkan gambar yang terpotong | Gambar diambil dari satu lapisan utuh, jadi ukurannya selalu cocok dengan isinya | wontfix |
| R8 | Code review: mengetuk satu medali tertutup membuka semua yang belum dibuka | Benar, dan disengaja: kartunya menulis "n badge belum dibuka" | wontfix |
| R9 | Code review: "Sedikit lagi" menghitung seluruh koleksi di tiap detail ride, juga ride lama | Diukur di Mac: 1 milidetik untuk 500 ride, di luar thread layar, sekali saat halaman dibuka | wontfix. Diukur di T39.9 di emulator dengan 500 ride: halaman ride terbuka dengan 0,8 detik CPU, termasuk peta. HP fisik belum |
| R10 | Code review: satu string tidak punya terjemahan Indonesia | Nama aplikasi, sengaja tidak diterjemahkan | wontfix |
