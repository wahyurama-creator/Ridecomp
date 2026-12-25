# Bug & temuan — T28.1 Setelan ride panjang

| # | Temuan | Sumber | Status | Perbaikan |
|---|---|---|---|---|
| 1 | Saat HP baru diisi, banner berkata baterai cukup sampai ride selesai, padahal belum tentu. | `/code-review medium` | fixed | Teks: "Baterai sedang diisi atau sudah cukup." |
| 2 | Saat GPS dipercepat dari 5 ke 3 detik, banner berkata jejak jadi lebih kasar. | `/code-review medium` | fixed | Teks netral yang benar ke dua arah: "Mengikuti baterai, supaya cukup sampai ride selesai." |
| 3 | Di layar 320 dp dengan semua sensor, label "GPS 3 dtk · 75%" bisa mendesak jam. | `/code-review medium` | fixed | Label dipendekkan jadi "3 dtk · 75%"; ikon GPS sudah ada di sebelahnya. |
| 4 | Setelan yang diubah saat ride berjalan tidak berlaku untuk ride itu, tanpa pemberitahuan. | `/code-review medium` | fixed | Penjelasan setelan: "Berlaku mulai ride berikutnya." |
