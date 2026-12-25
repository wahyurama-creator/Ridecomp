# Keputusan — Fase 31: Buat rute sendiri

Indeks: [../DECISIONS.md](../DECISIONS.md)

| ID | Tanggal | Task | Keputusan | Alternatif | Alasan | Oleh |
|---|---|---|---|---|---|---|
| D-266 | 2026-12-25 | T31.0 | Rute dibuat dengan mengetuk peta; garis mengikuti data jalan di paket peta offline. Lingkup PRD §4.4 ditambah untuk ini, navigasi belokan dengan hitung ulang penuh tetap di luar lingkup. Rute tersimpan bisa diubah lagi (Room v18). Tidak tersedia saat merekam. Putaran otomatis ditunda. Daftar rute jadi baris ringkas tanpa peta. | Bidik di tengah; coret pakai jari; putaran otomatis; layanan rute online | Paling mudah dipakai, tanpa internet, lokasi tidak dikirim ke luar. | pemilik |
| D-267 | 2026-12-25 | T31.4 | Data tanjakan per provinsi ditawarkan juga di HP berbarometer. Mengubah bagian D-258 yang menyembunyikannya. | Tetap disembunyikan, grafik tidak tersedia di HP itu | Barometer hanya mengukur saat ride, sedangkan pembuat rute butuh ketinggian jalan yang belum dilewati. | agent |
| D-268 | 2026-12-25 | T31.5 | Mengubah rute memperbarui rute yang sama, dan waktu ride lama di rute itu (`route_moving_ms`) dihitung ulang terhadap garis baru. Titik ketukan disimpan sebagai JSON di `routes.plan_json` (Room v18). | Simpan sebagai rute baru; tabel titik terpisah | Ride tetap terhubung ke rutenya, tetapi ghost tidak boleh membandingkan waktu di garis yang berbeda. Titik selalu dibaca sekaligus, jadi tabel sendiri tidak perlu. | agent |
