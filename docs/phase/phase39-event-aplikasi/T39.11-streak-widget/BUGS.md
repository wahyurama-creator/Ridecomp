# Bugs — T39.11

| # | Temuan | Bukti | Status |
|---|---|---|---|
| 1 | Di ukuran pipih, "Belum ada ride, sisa 2 hari" terpotong sebelum jumlah harinya | Emulator, widget 3×2 | fixed: tulisannya "Sisa 2 hari" |
| 2 | Tombol di ukuran kotak terpotong 4 dp di HP 320 dp dengan teks 130 %. Tombol "Simpan" sesudah ride memakai tata letak yang sama | Emulator, 320 dp. Kode lama dari T33.6 | fixed: tombolnya 40 dp dan jaraknya dirapatkan. Seluruh kartu tetap bisa diketuk |
| 3 | Pembaca layar menyebut "Mulai ride" dua kali di kartu istirahat dan kartu streak | Dibaca di kode `WidgetRenderer` | fixed: gambar di kiri tidak diberi nama kalau sudah ada tombol |
| 4 | Garis ride terakhir bisa ikut dibaca walaupun tidak tampil, tanpa ada test yang gagal | Perubahan sengaja di `LoadWidgetSummaryUseCase` lolos | fixed: testnya ditambah |
