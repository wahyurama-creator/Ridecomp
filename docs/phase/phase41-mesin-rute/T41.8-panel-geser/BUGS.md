# Bugs — T41.8

| No | Temuan | Dari | Status | Catatan |
|---|---|---|---|---|
| 1 | Peta bergeser 1 piksel setiap panel dibuka lalu dikecilkan, dan geserannya menumpuk. | Uji sendiri di emulator | fixed | MapLibre membulatkan ukuran peta. Titik tengah sekarang diambil dari MapLibre, tidak dihitung dari ukuran layar. Diukur 0 piksel setelah lima kali buka-tutup. |
| 2 | Geseran yang mulai dan selesai dalam satu frame bisa membuat panel berhenti di tengah. | Baca ulang kode | fixed | Setiap jari diangkat dihitung (`SheetPull.releases`). Ada tes. |
| 3 | HP kecil, panel terbuka: tombol peta menimpa tombol "5 titik", dan di 360 dp tertutup tip. | Uji emulator | fixed | Tombol menyesuaikan ruang yang tersisa: satu kolom, 2 × 2, atau hanya tombol lokasi. Ada tes. |
| 4 | Setelah digeser cepat, pegangan masih berbunyi "Kecilkan panel" padahal panelnya sudah kecil (pembaca layar). | Uji emulator | fixed | Isi panel yang sedang dipegang jari tidak lagi dibuang sebelum jarinya diangkat. |
| 5 | Ubah rute: titik di tepi kanan tertutup tombol peta. | Uji emulator | fixed | Kamera menyisakan tempat untuk tombol. Titik yang dipilih juga dijauhkan dari tombol. |
| 6 | Layar diputar: peta dibuat ulang dan 3D hilang. | Uji emulator | fixed | Peta punya satu tempat yang sama untuk tegak dan mendatar. |
| 7 | Huruf 2,0: panel kecil jadi tiga baris. | Uji emulator | fixed | Yang tidak muat pindah ke baris kedua. |
| 8 | Huruf 2,0: tulisan sumber peta makan lima baris dan menutup titik. | Uji emulator | fixed | Besar hurufnya dibatasi 1,3 kali, di semua peta. |
| 9 | Peta offline: sungai dan selokan kecil tampil sebagai bidang biru lebar. Contohnya tengah kota Yogyakarta di detail rute. | Dilihat saat uji | fixed | Bug lama, ada sejak peta offline pertama (T3.3). Di paket peta, sungai disimpan sebagai garis (988 sungai, 738 anak sungai, 287 kanal di DI Yogyakarta), tapi lapisan air mewarnai semua bentuk sebagai bidang. Diperbaiki di [T27.9](../../phase27-advanced-maps/T27.9-sungai-peta-offline/REPORT.md). |
| 10 | Peta layar penuh, layar mendatar: rutenya kecil karena judul dan menu bawah menghabiskan tinggi layar. | Uji emulator | fixed di [T10.25](../../phase10-beta-release/T10.25-bug-sebelum-rilis/REPORT.md) | Bukan akibat T41.8. Rutenya tetap terlihat utuh. Belum dijadwalkan. |
| 11 | Layar 320 dp, huruf 2,0, panel terbuka: pesan tiga baris (misalnya "Titik 1 dan 2 terlalu jauh…") terpotong panel. | Uji emulator | wontfix | Ruang petanya tidak cukup. Pesannya terbaca utuh begitu panel dikecilkan. |
