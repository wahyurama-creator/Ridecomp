# Bugs — T39.6a

| # | Temuan | Bukti | Status |
|---|---|---|---|
| 1 | Badge event yang belum didapat lebih terang dari badge lain yang terkunci, jadi terlihat seperti sudah dimiliki | Dibandingkan dengan mockup di emulator: cincinnya abu 101, di mockup 38 | fixed: gambarnya dibuat lebih transparan. Dicek lagi di tema gelap dan terang |
| 2 | Tidak ada test yang menjaga event berjalan tidak tampil dobel di rak kalau badgenya sudah didapat | Perubahan sengaja di `BadgeOverview` tidak membuat test gagal | fixed: test rak Event diperketat. Kodenya sendiri sudah benar |
