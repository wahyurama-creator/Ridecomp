# Bugs — T37.4

| # | Temuan | Status |
|---|---|---|
| 1 | Kiriman pertama sampai di Strava tetapi jawabannya tidak diterima (waktu habis), lalu ride dilanjutkan. Kiriman berikutnya dijawab duplikat, dan app menganggap Strava sudah versi baru. App tidak bisa membedakannya tanpa izin membaca aktivitas | open, jarang terjadi |
| 2 | Di Riwayat, ride yang versinya masih lama di Strava tetap berlabel "Di Strava". Labelnya benar, tetapi tidak menyebut versi lama | open, dampak kecil |
| 3 | Lanjut lalu langsung simpan menambah waktu bergerak beberapa detik (T37.3 #3), jadi kartu versi lama muncul walau jaraknya sama | open, dampak kecil |
| 4 | Kartu tidak punya tombol tutup. Kalau pengguna tidak pernah upload lagi, kartunya tetap ada di ride itu | wontfix, disebut di rencana yang disetujui pemilik |
| 5 | Upload lagi tanpa menghapus yang lama, dan Strava tidak mengenalinya sebagai duplikat: kartu hilang dan ada dua aktivitas di Strava. App tidak bisa memeriksanya tanpa izin membaca aktivitas. Langkah hapus sudah disebut di konfirmasi dan di kartu | open, dicek saat uji dengan akun pemilik |
| 6 | Aktivitas yang dihapus di Strava sebelum app sempat membaca hasilnya membuat ride macet di "Strava sedang memproses", dan tidak bisa di-upload lagi. Bug lama sejak Fase 5. Setelah code review, status itu juga dikenali kalau kalimat dari Strava sedikit berubah | fixed, unit test |
| 7 | Belum terbukti: kalau sistem mematikan app di latar saat merekam, `startForeground` pada service yang dinyalakan ulang mungkin ditolak Android 12 ke atas dengan `ForegroundServiceStartNotAllowedException`, yang tidak ditangkap. Kode lama sejak Fase 1, tidak berubah di T37.4 | tidak terbukti: pulih 5 dari 5 kali di Android 17 ([T37.5](../T37.5-uji-menyeluruh/BUGS.md)) |

## Temuan code review yang tidak diubah

Review 2026-12-31 memberi delapan temuan, dua di antaranya jadi perbaikan #6 dan catatan #7. Enam lainnya sudah dicek ke kode:

| Temuan | Alasan tidak diubah |
|---|---|
| Kartu tidak hilang kalau Strava menjawab duplikat dari aktivitas yang sama | Disengaja (D-353). Jawaban itu berarti versi lama masih ada di Strava. Kartunya hilang setelah versi baru diterima |
| Lanjutkan di Beranda langsung merekam | Keputusan pemilik (D-351). Perintah kedua menunggu ride selesai dipulihkan karena keduanya memakai kunci yang sama |
| Kiriman yang antre tidak diproses setelah ride disimpan lagi | Diproses. Antrean berjalan setiap kali jumlah ride tersimpan berubah, juga setelah ride yang dilanjutkan disimpan (`AppViewModel`) |
| Lanjutkan dan Simpan di Beranda tidak bereaksi tanpa izin lokasi | Kedua tombol mati dan ada penjelasannya (T37.3 #6) |
| File FIT dihapus sebelum rekaman pasti jalan | File itu dibuat ulang setiap kali diekspor atau dikirim. Ride-nya tetap bisa disimpan dari Beranda |
| Tombol lanjut bisa basi kalau ada ride lain yang belum disimpan | Syarat dicek ulang saat ditekan, dan ride tidak berubah |
