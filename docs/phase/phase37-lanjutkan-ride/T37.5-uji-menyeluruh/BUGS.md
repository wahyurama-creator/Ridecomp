# Bugs — T37.5

| # | Temuan | Status |
|---|---|---|
| 1 | Panduan menyebut tiga tombol yang tidak ada: "SELESAI & SIMPAN", "Simpan", dan "Lihat di Strava". Nama aslinya SELESAI, Simpan ride, dan View on Strava | fixed, unit test |
| 2 | Jumlah ride di pesan backup dan dialog restore hanya menghitung ride tersimpan. Backup yang dibuat saat satu ride belum disimpan tertulis "1 ride", padahal ride yang belum disimpan juga ada di dalamnya. Dialog restore lalu memperingatkan bahwa satu ride bisa hilang. Perilaku lama, datanya tidak hilang | open, dampak kecil |
| 3 | Kekhawatiran di T37.4 #7: Android menolak service yang dinyalakan ulang setelah sistem mematikan app. Lima kali dimatikan di emulator Android 17, lima kali pulih sendiri. Android 12 sampai 16 belum dicoba | tidak terbukti |
