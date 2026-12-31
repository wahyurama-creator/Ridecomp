# Bugs — T38.3f

| # | Temuan | Bukti | Status |
|---|---|---|---|
| R1 | Code review: batas 20 dan 60 detik saat memeriksa sensor dihitung per putaran, jadi molor di HP sibuk. Waktu menanyai perangkat dari pencarian luas juga tidak dihitung | Di emulator 24 dan 63 detik. Kalau menanyai butuh 15 detik, sensor ditahan 75 detik | fixed, dihitung dari jam, dengan dua test yang gagal dulu |
| R2 | Code review: Bluetooth HP mati saat ride tampil sebagai "cek sensornya" | Pesepeda memeriksa sensor yang tidak bermasalah | fixed: "Bluetooth HP mati · nyalakan dulu", dibuktikan di emulator, tanpa unit test |
| R3 | Izin Bluetooth yang dicabut setelah sensor disimpan tetap tampil sebagai "cek sensornya" | Dibaca dari kode: tanpa izin, penyambung diam seperti saat Bluetooth mati | open, jarang terjadi |
