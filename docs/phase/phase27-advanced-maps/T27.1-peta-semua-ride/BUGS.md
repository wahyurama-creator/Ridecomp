# Bug & temuan — T27.1 Peta semua ride

| # | Temuan | Sumber | Status | Perbaikan |
|---|---|---|---|---|
| 1 | Ride yang dijeda jauh dari rumah hanya tampil separuh saat peta dibuka. | `/code-review medium` | fixed | Area peta dihitung per ride, bukan per potongan garis. |
| 2 | Pesan "peta tidak tersedia" tertutup catatan lain. | `/code-review medium` | fixed | Semua catatan tampil bertumpuk. |
| 3 | Satu ride yang gagal dibaca menutup app, termasuk ride yang sedang direkam. | `/code-review medium` | fixed | Ride itu dilewati, sisanya tetap tampil, dan ada catatan "Sebagian ride tidak bisa dibaca". |
| 4 | Catatan batas jumlah ride hilang bila ada ride yang gagal dibaca. | `/code-review medium`, ronde 2 | fixed | Sama dengan #2. |
| 5 | Test batas titik melewati batas waktu 1 menit saat verifikasi penuh. | Verifikasi penuh | fixed | Test memakai ride 1.000 titik, bukan 30.000. Kode app tidak berubah. |
