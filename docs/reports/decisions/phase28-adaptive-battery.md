# Keputusan — Fase 28 (Baterai adaptif ride panjang)

→ [`docs/phase/phase28-adaptive-battery/`](../../phase/phase28-adaptive-battery/)

Kembali ke indeks: [`../DECISIONS.md`](../DECISIONS.md).

| # | Tanggal | Task | Keputusan | Alternatif | Alasan | Oleh |
|---|---|---|---|---|---|---|
| D-235 | 2026-12-24 | T28.0 | Sisa waktu ride dihitung dari perkiraan lama ride yang dipilih pengendara (6, 10, 16, 24 jam). Tanpa pilihan itu, tidak ada yang berubah. | Menebak dari % baterai saja, atau dari ETA rute | 40% baterai cukup untuk 2 jam tetapi tidak untuk 10 jam. ETA hanya ada bila memakai rute. | agent |
| D-236 | 2026-12-24 | T28.0 | Jeda GPS bertingkat 1, 3, lalu 5 detik, tidak lebih. | Sampai 10–30 detik | Lebih jarang dari 5 detik memotong tikungan (±40 m pada 30 km/jam) dan memperlambat jeda otomatis. | agent |
| D-237 | 2026-12-24 | T28.0 | Laju baterai diukur antara dua saat angka persennya turun, paling singkat 20 menit, lalu diukur ulang setelah tiap perubahan. | Dihitung dari tiap pembacaan | Angka baterai bulat per persen. Ukuran yang singkat membuat jeda GPS berubah-ubah. | agent |
| D-238 | 2026-12-24 | T28.0 | Pada jeda GPS yang lebih panjang, batas umur posisi ikut panjang dan tiap posisi diberi bobot lebih besar dalam kecepatan. | Ambang tetap | Tanpa ini kecepatan kosong di antara dua posisi, dan jeda otomatis serta deteksi jatuh terlambat. | agent |
| D-239 | 2026-12-24 | T28.0 | Saat mengikuti rute, jeda GPS paling lama 3 detik. Segmen live yang dilewati sangat cepat pada jeda 5 detik bisa tidak muncul. | Posisi live diperkirakan di antara dua fix | Getar sebelum belokan memakai jarak 30 m. Memperkirakan posisi live berisiko menunjuk tempat yang salah. | agent |
| D-240 | 2026-12-24 | T28.0 | Detik tanpa fix ditahan paling banyak 10 detik, lalu posisi dan jaraknya dibagi rata saat fix berikutnya datang. Bila app atau HP mati, detik yang ditahan hilang. | Disimpan apa adanya, atau hanya detik yang punya fix | Tanpa ini rekor jarak palsu sampai 4 detik lebih cepat dan GPX melompat. Menyimpan lebih sedikit titik mengubah semua analisis per detik. | agent |
