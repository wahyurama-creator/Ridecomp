# Bugs — T10.28

| # | Temuan | Sumber | Status |
|---|---|---|---|
| 1 | Tanjakan curam di bawah ± 3 km/h tidak menambah tanjakan dan jarak: ride terjeda sendiri | Komentar pengguna | fixed |
| 2 | Kode yang belum dirilis membuang tanjakan selama jeda sepenuhnya, jadi lebih buruk dari 0.14.0 untuk kasus nomor 1 | Simulasi | fixed |
| 3 | GPS yang meloncat saat HP diam tercatat sebagai ride: 220 m dan 60 km/h di awal, 192 m saat istirahat | Ride asli pemilik | fixed |
| 4 | Lanjut pelan dari posisi bisa menambah jarak GPS di atas jarak sensor roda | Baca ulang kode | fixed: hanya tanpa sensor roda, ada test |
| 5 | HP yang melaporkan 0 di bawah 4 km/h masih kehilangan sebagian tanjakan di bawah 3 km/h | Simulasi | fixed untuk HP dengan barometer (D-446), ada test. Tanpa barometer: wontfix, tidak ada bukti yang membedakannya dari GPS yang bergoyang saat diam |
| 6 | Jeda otomatis dimatikan dan GPS bergoyang kuat (± 8 m): istirahat 30 menit mencatat 260 m, dulu 161 m. Dengan goyangan biasa turun dari 65 ke 28 m | Simulasi | fixed: 33 m (D-446), ada test |

## Code review (2027-01-02)

| # | Temuan | Penilaian | Status |
|---|---|---|---|
| R1 | Lanjut pelan dihitung dari posisi yang satu detik lebih tua dari 30 detik yang diperiksa | Benar | fixed, ada test |
| R2 | Komentar di `creepStart` terbaca kebalikan dari kodenya | Kodenya benar, komentarnya rancu | fixed: komentar ditulis ulang |
| R3 | Sesudah menuntun sepeda atau mulai pelan, jeda menunggu 30 detik dan waktu bergerak terus bertambah | Labelnya memang lebih lambat (D-444). Waktu dan jaraknya tidak bertambah, dibuktikan dengan test baru | wontfix |
| R4 | Detik cepat sesudah detik pelan ditahan kalau majunya kurang dari 5 m | Disengaja: jaraknya dihitung dari titik yang ditahan begitu lewat 5 m | wontfix |
| R5 | `creptFrom` bisa terpakai dua kali | `AUTO_RESUME` hanya dikirim tepat sesudah `onAutoPaused`, yang selalu mengisinya ulang | wontfix |
| R6 | GPS yang meloncat tepat sesudah jeda mulai tidak terdeteksi | Benar | fixed, ada test |
| R7 | Angka tanpa nama: setengah kecepatan, dan paruh jendela | Yang pertama benar. "Kedua paruh" adalah bentuk pemeriksaannya, bukan angka yang disetel | fixed: `CREEP_MIN_SPEED_SHARE` |
| R8 | `PAUSED_CHANGES_S` harus sama dengan `CREEP_DELAY_MS` tapi ditulis terpisah | Benar | fixed: diturunkan dari sana |
