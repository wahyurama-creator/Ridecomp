# BUGS — T26.1

| ID | Temuan | Asal | Status |
|---|---|---|---|
| B1 | Kartu macet di "Mengambil ramalan…" bila setelan dinyalakan saat pra-ride tersimpan | review | fixed |
| B2 | Peluang 45% dengan 5 mm ditulis "Tidak ada hujan" | review | fixed |
| B3 | Setelah sekali gagal, ramalan tidak diminta lagi | review | fixed |
| B4 | Ramalan lama tetap tampil saat layar dibuka lagi | review | fixed |
| B5 | Kebijakan privasi, README, dan komentar manifest belum menyebut Open-Meteo | review | fixed |
| B6 | Tautan menutup app di HP tanpa browser; berlaku juga di Beranda dan Pembaruan aplikasi | review | fixed (belum dicoba di HP tanpa browser) |
| B7 | Lokasi ±1 km tetap tersimpan setelah fitur dimatikan | review | fixed |
| B8 | Jam dengan peluang tertinggi disebut, padahal hujan 2 mm mungkin turun sekarang | review ulang | fixed |
| B9 | Tanpa sinyal, layar pra-ride meminta ramalan tiap 30 detik tanpa henti (boros baterai) | review ulang | fixed: jeda 30 detik, berlipat dua sampai 2 menit |
| B10 | Balasan yang datang setelah fitur dimatikan bisa menyimpan lokasi lagi | review ulang | fixed: simpan dan hapus dalam satu langkah database |
| B11 | Setelah lama offline, ramalan baru muncul sampai 15 menit setelah internet kembali (akibat B9) | review ketiga | fixed: jeda dihapus begitu jaringan tersambung lagi; jaringan yang tidak bisa dipastikan Android tetap dicoba |
| B12 | Peluang kecil di jam awal menutupi hujan lebih deras di jam berikutnya (akibat B8) | review ketiga | fixed: kartu menyebut jam mulai, lalu peluang, curah, dan angin dari jam dengan hujan terbanyak |
| B13 | "Puncaknya" dihitung dari peluang × jumlah air, jadi jam itu bisa berpeluang lebih kecil daripada jam lain | review ketujuh | wontfix: jam, peluang, dan jumlahnya disebut apa adanya |
