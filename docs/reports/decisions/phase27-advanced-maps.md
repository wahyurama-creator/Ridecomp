# Keputusan — Fase 27 Peta lanjutan

Indeks: [../DECISIONS.md](../DECISIONS.md) · Rencana: [../../phase/phase27-advanced-maps/PHASE-PLAN.md](../../phase/phase27-advanced-maps/PHASE-PLAN.md)

| # | Tanggal | Task | Keputusan | Alternatif | Alasan | Oleh |
|---|---|---|---|---|---|---|
| D-241 | 2026-12-24 | T27.1 | Setiap ride digambar sebagai garis setengah transparan; tumpukannya membuat jalan yang sering dilewati lebih pekat. | Hitung kepadatan per petak lalu warnai | Tidak perlu tabel atau perhitungan tambahan, ringan di HP lemah, dan garisnya tetap mengikuti jalan. | agent |
| D-242 | 2026-12-24 | T27.1 | Paling banyak 60.000 titik; ride terlama tidak ditampilkan bila lebih, dan ini disebutkan di layar. Peta dibuka di sekitar ride terbaru. | Semua ride tanpa batas; dibuka memuat semua ride | Memori HP 2 GB terbatas. Satu ride di luar kota membuat peta terbuka terlalu jauh. | agent |
| D-243 | 2026-12-24 | T27.1 | Dibuka dari kartu di Riwayat. Tidak ada tombol bagikan. | Tab baru, atau bisa dibagikan sebagai gambar | Gambar ini menunjukkan rumah dan kebiasaan pengendara. | agent |
| D-247 | 2026-12-24 | T27.2 | Sumber data ketinggian: Copernicus GLO-30, dengan teks sumbernya di app. Uji ukuran dan ketelitian dulu, baru UI. | NASADEM, FABDEM, DEMNAS | Lisensinya tegas mengizinkan penyebaran dan perubahan. | pemilik |
| D-252 | 2026-12-24 | T27.3 | Tanjakan dari data ketinggian menjadi angka resmi ride di HP tanpa barometer; angka GPS asli tetap disimpan. Paket ketinggian diunduh terpisah per provinsi. Ride lama lewat tombol "Hitung ulang tanjakan" di detail ride. | Hanya tampil di detail ride; digabung ke paket peta; hanya ride baru | Rekap dan tantangan ikut benar, dan paket peta tidak perlu dibuat ulang. | pemilik |
| D-253 | 2026-12-24 | T27.3a | Ketinggian dirata-rata sepanjang 200 m, lalu tanjakan dihitung mulai 3 m. Bila satu titik saja di luar paket, ride tidak dikoreksi. Lompatan > 500 m antara dua posisi tidak dihitung. | Rata-rata 100 atau 300 m; ambang 5 m; koreksi sebagian | Paling dekat dengan acuan di ride pemilik (119 m, acuan 116 m). Tanjakan sebagian ride menyesatkan. | agent |
| D-254 | 2026-12-24 | T27.3a | Format paket sendiri (`.rcel`): blok 256 × 256 titik berjarak 60 m, dikompres deflate, dibaca per blok. | GeoTIFF, PMTiles berisi gambar ketinggian | Dibaca tanpa library baru, dan ride 18 km hanya membaca 30 KB. | agent |
| D-255 | 2026-12-24 | T27.3b | Data tanjakan tersedia untuk 38 provinsi, di bagian sendiri di layar Peta. Bisa dicari dengan nama provinsi, kota, atau kabupaten, tanpa internet. | Jawa dan Bali saja; digabung ke baris peta provinsi; tanpa pencarian | Pemilik ingin pilihannya nasional dan mudah dicari. | pemilik |
