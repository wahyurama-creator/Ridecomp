# Bugs — T37.3

| # | Temuan | Status |
|---|---|---|
| 1 | Analisis yang masih berjalan saat ride dibuka lagi akan menandai ride "sudah dianalisis", sehingga rekor dan beban latihannya tidak pernah dihitung ulang. Hasil analisis, tanjakan medan, dan catatan ekspor sekarang hanya ditulis ke ride yang sudah disimpan | fixed, sebelum rilis |
| 2 | File FIT darurat untuk ride yang dibuka lagi memakai waktu selesai yang lama, jadi timernya berhenti sebelum bagian baru | fixed, sebelum rilis |
| 3 | Lanjut lalu langsung jeda tanpa bergerak menambah waktu bergerak sampai sekitar 5 detik, karena jeda otomatis baru aktif setelah 5 detik. Rata-rata ikut turun sedikit; di ride 0,46 km dari 17,3 ke 16,5 km/jam, di ride panjang hampir tidak terlihat. Perilakunya sama dengan PAUSE biasa saat berhenti | open, dampak kecil |
| 4 | Lanjutkan di kartu Beranda membuka layar jeda, jadi perlu satu tekan lagi untuk merekam. Perilaku lama untuk semua ride yang dipulihkan, tidak diubah di sini | open, menunggu keputusan pemilik |
