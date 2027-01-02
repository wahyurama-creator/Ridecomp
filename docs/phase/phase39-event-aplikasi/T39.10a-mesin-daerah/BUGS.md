# Bugs — T39.10a

| # | Temuan | Bukti | Status |
|---|---|---|---|
| 1 | Lembar hapus ride tidak menyebut badge kota yang ikut hilang (D-387) | Emulator: ride dihapus, dua badge kota ikut terhapus tanpa disebut | fixed di [T39.10b](../T39.10b-tampilan-daerah/REPORT.md) |
| 2 | Ride terbaru dilihat lebih dulu, jadi badge sempat jatuh ke ride yang lebih baru dari ride pertama di tempat itu | Test ride lama | fixed: badge kota menunggu sampai semua ride selesai dilihat (D-415) |
| 3 | Sakelar "Event musiman" juga menghentikan pembaruan daftar kota, tapi teksnya belum menyebut itu | Ditemukan saat meninjau | fixed di [T39.10b](../T39.10b-tampilan-daerah/REPORT.md) |
