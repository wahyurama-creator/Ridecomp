# Bug & temuan — T31.4 Grafik tanjakan

| # | Temuan | Sumber | Status | Perbaikan |
|---|---|---|---|---|
| 1 | HP berbarometer tidak ditawari data tanjakan, jadi grafik tidak akan pernah muncul di sana. | Kode | fixed | Selalu ditawarkan, keterangannya diperbarui (D-267). |
| 2 | Nomor titik 1 menutupi angka sumbu. | Emulator | fixed | Ada ruang di kedua ujung grafik. |
| 3 | Garis tipis terlihat di antara ruas warna. | Emulator | fixed | Ruas saling menindih satu piksel. |
| 4 | Di 320 dp petunjuk "Ketuk peta" menutupi sebagian besar peta. | Emulator | fixed | Disembunyikan setelah ada dua titik, grafik lebih pendek. |
