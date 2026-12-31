# Bugs — T37.2

| # | Temuan | Status |
|---|---|---|
| 1 | GPS mati selama ringkasan dan butuh beberapa detik untuk menyala lagi. Selama itu waktu bergerak sudah jalan, tapi jarak belum bertambah, dan banner "Sinyal GPS hilang" muncul sebentar. Di emulator sekitar 3 detik. Perilakunya sama dengan sinyal GPS yang hilang di tengah ride | open, dampak kecil |
| 2 | Code review: sesi lama dilepas sebelum ride selesai dibaca dari database. Kalau pembacaan gagal, app crash di ringkasan. Datanya aman, tapi baru bisa dilanjutkan dari kartu pemulihan. Sekarang sesi lama dipegang sampai ride pulih, dan kegagalan muncul sebagai pesan | fixed |
| 3 | Code review: kalau Android menolak menyalakan service, app crash di ringkasan. Sekarang muncul pesan gagal | fixed |
