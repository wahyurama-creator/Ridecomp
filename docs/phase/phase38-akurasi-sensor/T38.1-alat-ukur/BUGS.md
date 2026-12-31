# Bugs — T38.1

Semua ada di app, bukan di alat ukurnya. T38.1 hanya mengukur, jadi belum ada yang diperbaiki.

| # | Temuan | Bukti | Status |
|---|---|---|---|
| 1 | Rata-rata POWER EST membuang detik 0 watt (`AverageMax.add`), jadi terlalu tinggi | Lebih tinggi dari rata-rata perkiraan per detik di 120 dari 120 ride. Ride dalam 10 % turun dari 40 ke 27 (dari 80), dan di ride uji dari 23 ke 1 (dari 40) | open, T38.3 |
| 2 | Nilai negatif dipotong ke 0 tiap detik, jadi derau kecepatan dan percepatan menaikkan EST | Terlihat di ride `88f24f3a-2`, yang jaraknya tercatat dalam langkah 2 m: 111 W dengan percepatan, 103 W tanpa. Besarnya di ride lain belum diukur | open, diperiksa di T38.2 |
| 3 | EST terlalu tinggi di tanjakan (217 W, asli 194 W) dan terlalu rendah di turunan (64 W, asli 106 W) | `report.txt`, 80 ride perbaikan. Di ride uji polanya sama: 205 lawan 172 W dan 37 lawan 91 W. Sebagian bisa berasal dari cara mengelompokkan: kemiringan yang meleset menentukan kelompok sekaligus watt-nya | open, diperiksa di T38.2 |
