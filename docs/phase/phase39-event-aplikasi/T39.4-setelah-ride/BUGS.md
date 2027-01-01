# Bugs — T39.4

| # | Temuan | Bukti | Status |
|---|---|---|---|
| 1 | Ringkasan "Kamu sudah punya 29 badge" terbuka lagi setelah ditutup, karena Beranda masih memegang jawaban lama | Dilihat di emulator, lalu dibuat test yang gagal | fixed, dicek ulang di emulator |
| 2 | Tepi stempel di halaman Paspor terpotong setelah stempel bisa diketuk | Dilihat di emulator | fixed, dicek ulang di emulator |
| 3 | Di layar mendatar, lima badge menumpuk di kiri dengan kolom kosong di kanan | Dilihat di emulator | fixed, dicek ulang di emulator |
| 4 | Animasi medali terukur 85 ms per frame | Emulator saat itu memakai GPU perangkat lunak, dan gulir Setelan sama lambatnya. Dengan GPU Mac, 1 sampai 4 dari sekitar 40 frame tersendat | wontfix, bukan masalah app. Percobaan menggambar medali sekali ke satu lapisan tidak memberi beda yang jelas, jadi dicabut |
| 5 | Selama merekam, jumlah ride dihitung ulang 4 kali setiap 5 detik, untuk pengingat backup, backup Drive, dan antrean setelah ride | Query dicatat selama 59 detik: 44 kali `SELECT COUNT(*)`. Kode lama, tidak disentuh task ini | open. Query ringan, tapi bertentangan dengan arah D-389. Diusulkan masuk T39.9 |
