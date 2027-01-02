# Bugs — T10.29

| # | Temuan | Sumber | Status |
|---|---|---|---|
| R1 | Layar yang sudah redup menyala lagi 15 detik saat baterai turun ke mode hemat, kalau pilihannya 30 atau 45 detik | `/code-review` | fixed: perubahan lama tunggu tidak lagi memulai ulang hitungannya. Dicek di emulator |
| R2 | Kalau nanti ada pilihan di bawah 15 detik, mode hemat justru memanjangkannya | `/code-review` | wontfix: pilihan terpendek 15 detik. Diubah kalau pilihannya ditambah |
| R3 | Nilai yang dipilih tetap tersimpan saat "Layar saat ride" diganti, lalu dipakai lagi | `/code-review` | bukan bug: memang begitu perilaku yang diinginkan |
