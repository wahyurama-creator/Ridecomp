# Bug & temuan — T27.7 Nama tempat di peta

| # | Temuan | Sumber | Status | Perbaikan |
|---|---|---|---|---|
| 1 | Tulisan putih di lencana kuning tidak terbaca di tema terang (kontras 1,6:1), misalnya di kartu Latihan. Lencana merah juga kurang jelas di kedua tema (3,2:1). Bug lama. | Perhitungan warna | fixed | Lencana memakai warna teks milik warna latarnya. Dijaga `ThemeContrastTest`. |
| 2 | Tips di layar Peta menyebut unduhan provinsi "di bawah", padahal daftarnya di atas tips. | Tes emulator | fixed | Kata "di bawah" dan "below" dihapus. |
