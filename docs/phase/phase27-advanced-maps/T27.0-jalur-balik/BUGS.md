# Bug & temuan — T27.0 Jalur balik ke rute

| # | Temuan | Sumber | Status | Perbaikan |
|---|---|---|---|---|
| 1 | Garis hilang beberapa detik saat pesepeda terus menjauh. | Tes emulator | fixed | Jeda hitung ulang 3 detik, garis lama tetap tampil sampai yang baru ada. |
| 2 | Kesalahan tak terduga saat menghitung bisa menutup app di tengah ride. | Review | fixed | Kesalahan dicatat, jalur balik berhenti sampai layar ride dibuka lagi. |
| 3 | File peta rusak atau berbahaya bisa memakan memori dan CPU. | Review | fixed | Batas jumlah entri direktori, titik per petak, dan potongan jalan. |
| 4 | Jenis petak tidak diperiksa. | Review | wontfix | Tidak berlaku: `PmTilesHeader` sudah menolak petak yang bukan vektor. |
