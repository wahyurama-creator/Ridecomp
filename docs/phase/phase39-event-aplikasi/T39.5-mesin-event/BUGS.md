# Bugs — T39.5

| # | Temuan | Bukti | Status |
|---|---|---|---|
| 1 | Pembaca JSON Android kehabisan stack pada daftar dengan 60.000 tingkat. Di test JVM tidak terlihat, karena pustaka di sana punya batas sendiri | Dicoba di emulator: `StackOverflowError` | fixed: daftar yang lebih dalam dari 8 tingkat ditolak sebelum dibaca |
| 2 | Event dengan jenis tantangan asing dilewati dengan alasan "Collection contains no element" | Log emulator | fixed: alasannya sekarang menyebut jenis tantangannya. Ada test |
| 3 | Daftar dengan `format` lain diabaikan tanpa catatan | Log emulator | fixed. Ada test |
| 4 | Satu gambar yang dipakai untuk dua ukuran lolos, karena gambar disimpan menurut SHA-256 | Test yang gagal | fixed: event seperti itu ditolak |
