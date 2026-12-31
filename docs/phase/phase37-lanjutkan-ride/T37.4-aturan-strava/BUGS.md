# Bugs — T37.4

| # | Temuan | Status |
|---|---|---|
| 1 | Kiriman pertama sampai di Strava tetapi jawabannya tidak diterima (waktu habis), lalu ride dilanjutkan. Kiriman berikutnya dijawab duplikat, dan app menganggap Strava sudah versi baru. App tidak bisa membedakannya tanpa izin membaca aktivitas | open, jarang terjadi |
| 2 | Di Riwayat, ride yang versinya masih lama di Strava tetap berlabel "Di Strava". Labelnya benar, tetapi tidak menyebut versi lama | open, dampak kecil |
| 3 | Lanjut lalu langsung simpan menambah waktu bergerak beberapa detik (T37.3 #3), jadi kartu versi lama muncul walau jaraknya sama | open, dampak kecil |
| 4 | Kartu tidak punya tombol tutup. Kalau pengguna tidak pernah upload lagi, kartunya tetap ada di ride itu | wontfix, disebut di rencana yang disetujui pemilik |
| 5 | Upload lagi tanpa menghapus yang lama, dan Strava tidak mengenalinya sebagai duplikat: kartu hilang dan ada dua aktivitas di Strava. App tidak bisa memeriksanya tanpa izin membaca aktivitas. Langkah hapus sudah disebut di konfirmasi dan di kartu | open, dicek saat uji dengan akun pemilik |
| 6 | Aktivitas yang dihapus di Strava sebelum app sempat membaca hasilnya membuat ride macet di "Strava sedang memproses", dan tidak bisa di-upload lagi. Bug lama sejak Fase 5 | fixed, unit test |
