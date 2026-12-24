# Bug & temuan — T16.12 Kartu homepage

| # | Temuan | Sumber | Status | Perbaikan |
|---|---|---|---|---|
| 1 | Setelah ride disimpan, rencana hari ini dihitung ulang dengan beban ride itu, jadi target yang baru selesai bisa berubah jadi istirahat. | Baca kode | fixed | Rencana hari ini dikunci setelah ada ride (D-262). |
| 2 | Homepage tidak memuat ulang latihan setelah ride. | Baca kode | fixed | Dimuat ulang saat ride terakhir berubah dan saat app dibuka lagi. |
| 3 | "Tempo" terpotong di tengah kata di layar 320 dp dengan huruf besar. | Tes emulator | fixed | Judul memakai ukuran layar kecil. |
| 4 | Tujuan latihan yang diganti setelah ride hari ini baru mengubah target besok. | Review | wontfix | Konsekuensi D-262: target yang sudah dijalani tidak diubah. |
| 5 | Homepage bisa membaca rencana sebelum yang baru tersimpan. | Review | wontfix | Homepage memuat ulang data setiap kali dibuka, jadi tidak terlihat pengguna. |
