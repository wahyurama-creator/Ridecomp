# Bugs — T38.3d

| # | Temuan | Bukti | Status |
|---|---|---|---|
| R1 | Code review: istirahat dengan jeda otomatis ikut dihitung di rekor. Setelah jeda 15 menit GPS dibaca tiap 5 detik, jadi jarak pertama masuk sekaligus dan melewati batas 33 m. Dibuat oleh task ini, tidak ada di versi rilis | 16,7 menit ride 8 m/s, berhenti 20 menit, lanjut: rekor 10 km 40:50, seharusnya 20:50 | fixed, dengan test |
| R2 | Code review: HP yang tidak mencatat beberapa detik di ride pelan masih membuat rekor palsu, karena jaraknya di bawah 33 m | 4 m/s, bolong 8 detik: rekor 30 detik 4,93 m/s | fixed, dengan test |
| R3 | Code review: cadence mustahil yang disimpan versi lama akan tampil sebagai nilai tertinggi. Sebelumnya tersamar oleh rata-rata grafik | Satu detik 260 rpm: tertinggi 260 | fixed, di atas 200 rpm dilewati, dengan test |
