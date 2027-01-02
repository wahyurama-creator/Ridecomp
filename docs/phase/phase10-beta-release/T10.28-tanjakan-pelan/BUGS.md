# Bugs — T10.28

| # | Temuan | Sumber | Status |
|---|---|---|---|
| 1 | Tanjakan curam di bawah ± 3 km/h tidak menambah tanjakan dan jarak: ride terjeda sendiri | Komentar pengguna | fixed |
| 2 | Kode yang belum dirilis membuang tanjakan selama jeda sepenuhnya, jadi lebih buruk dari 0.14.0 untuk kasus nomor 1 | Simulasi | fixed |
| 3 | GPS yang meloncat saat HP diam tercatat sebagai ride: 220 m dan 60 km/h di awal, 192 m saat istirahat | Ride asli pemilik | fixed |
| 4 | Lanjut pelan dari posisi bisa menambah jarak GPS di atas jarak sensor roda | Baca ulang kode | fixed: hanya tanpa sensor roda, ada test |
| 5 | HP yang melaporkan 0 di bawah 4 km/h masih kehilangan sebagian tanjakan di bawah 3 km/h | Simulasi | open: kecepatan dan posisinya saling bertentangan, percaya ke posisi saja memunculkan gerakan palsu saat diam |
| 6 | Jeda otomatis dimatikan dan GPS bergoyang kuat (± 8 m): istirahat 30 menit mencatat 260 m, dulu 161 m. Dengan goyangan biasa turun dari 65 ke 28 m | Simulasi | open: hanya saat jeda otomatis dimatikan |
