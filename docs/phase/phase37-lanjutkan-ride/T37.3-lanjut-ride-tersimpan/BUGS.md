# Bugs — T37.3

| # | Temuan | Status |
|---|---|---|
| 1 | Analisis yang masih berjalan saat ride dibuka lagi akan menandai ride "sudah dianalisis", sehingga rekor dan beban latihannya tidak pernah dihitung ulang. Hasil analisis, tanjakan medan, dan catatan ekspor sekarang hanya ditulis ke ride yang sudah disimpan | fixed, sebelum rilis |
| 2 | File FIT darurat untuk ride yang dibuka lagi memakai waktu selesai yang lama, jadi timernya berhenti sebelum bagian baru | fixed, sebelum rilis |
| 3 | Lanjut lalu langsung jeda tanpa bergerak menambah waktu bergerak sampai sekitar 5 detik, karena jeda otomatis baru aktif setelah 5 detik. Rata-rata ikut turun sedikit; di ride 0,46 km dari 17,3 ke 16,5 km/jam, di ride panjang hampir tidak terlihat. Perilakunya sama dengan PAUSE biasa saat berhenti | open, dampak kecil |
| 4 | Lanjutkan di kartu Beranda membuka layar jeda, jadi perlu satu tekan lagi untuk merekam. Perilaku lama untuk semua ride yang dipulihkan. Sekarang langsung merekam (D-351) | fixed, diuji di emulator |
| 5 | Tanpa izin lokasi, **Lanjutkan ride ini** membuat app crash (`SecurityException` di `RecordingService.enterForeground`, Android 14 ke atas), dan ride tertinggal dalam keadaan terbuka. Bisa terjadi kalau izinnya "hanya kali ini". Sekarang izin dicek sebelum ride dibuka, dan muncul pesan | fixed, diuji ulang di emulator |
| 6 | Crash yang sama di **Lanjutkan** dan **Simpan** pada kartu Beranda, juga untuk ride biasa. Sudah ada sebelum T37.3. Kedua tombol sekarang dimatikan dengan penjelasan | fixed, diuji ulang di emulator |
| 7 | Kalau rekaman gagal jalan dalam 10 detik, halaman detail tetap terbuka dan ride yang setengah terbuka masih bisa dihapus atau dikirim ke Strava. Sekarang app pindah ke Beranda, dan kedua tombol itu tidak bekerja selama ride dibuka lagi | fixed |
| 8 | Mulai ride baru dengan sepeda Indoor tanpa izin lokasi membuat app crash dengan sebab yang sama. Tombol Mulai aktif karena Indoor tidak memakai GPS, tetapi service rekaman selalu bertipe lokasi. Bug lama, diperbaiki di sini atas permintaan pemilik. Sekarang Indoor juga memerlukan izin lokasi: baris GPS "Belum diizinkan" dan tombol mulai mati (D-350) | fixed, diuji di emulator |
| 9 | Izin lokasi dicabut saat merekam: sistem mematikan app lalu menyalakan service lagi, dan service itu crash dua kali. Bug lama, diperbaiki di sini atas permintaan pemilik. Sekarang service berhenti dengan tenang dan ride menunggu di kartu Beranda. App tetap dimatikan sistem saat izin dicabut; itu perilaku Android | fixed, diuji di emulator |
| 10 | Beberapa detik pertama setelah Lanjutkan, layar ride menampilkan "Sinyal GPS hilang · tetap merekam" sampai GPS dapat posisi. Hilang sendiri, jarak dan waktu tidak terpengaruh | open, dampak kecil |

## Temuan code review yang tidak diubah

Review 2026-12-31 memberi enam temuan. Temuan pertama menjadi #7. Lima lainnya sudah dicek ke kode:

| Temuan | Alasan tidak diubah |
|---|---|
| File FIT bisa tertinggal kalau ekspor berjalan saat ride dibuka lagi | Menu tidak ada selama ekspor berjalan, dan ride yang antre atau diproses Strava ditolak. Nama filenya tetap sama, jadi ekspor berikutnya menimpanya |
| Menu tidak hilang sendiri saat lewat 12 jam | Syarat dicek ulang saat ditekan. Muncul pesan dan ride tidak berubah (dicoba di emulator) |
| "Ride terakhir" dilihat dari waktu mulai, bukan waktu simpan | Disengaja. Melanjutkan ride yang mulai lebih dulu bisa bertumpuk dengan waktu ride berikutnya |
| `isReopened` juga benar untuk status `DISCARDED` | Status itu tidak pernah ditulis, dan `ended_at` hanya ditulis saat Simpan |
| Service yang telat bisa tetap merekam setelah dinyatakan gagal | Dengan #7, app sudah di Beranda. Kartunya mengikuti keadaan ride dan berganti jadi "Ride sedang berjalan" |
