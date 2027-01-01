# Bugs — T39.6b

| # | Temuan | Bukti | Status |
|---|---|---|---|
| 1 | Latar Ramadan dari mockup: bintang kecil menempel di "kilometer" dan "km/h rata-rata", ujung kubah di Kotak menyentuh "waktu" | Terlihat di emulator. Kode app benar; gambarnya melanggar area "polos" di panduan template | fixed di [T39.8b](../T39.8b-ramadan-lebaran/REPORT.md): latar akhir tanpa hiasan di area polos, kubah Kotak mulai di bawah 720 px |
| 2 | Petak di Gayaku tampil tanpa latar kalau gaya yang disimpan memakai ukuran lain dari kartu yang terbuka | Ditemukan saat meninjau kode | fixed: gambar untuk ukuran itu ikut dimuat. Dicek di emulator |
| 3 | Judul dua baris di kartu "selesai" menempel ke medali | `CardRenderTest` dengan judul 40 huruf | fixed: medali mengecil |
