# Bug & temuan — T29.3 Laju rekor sebenarnya di segmen live

| # | Temuan | Sumber | Status | Perbaikan |
|---|---|---|---|---|
| 1 | Di segmen putar atau bolak-balik, satu posisi dekat garis mulai bisa cocok dengan ujung segmen, sehingga selisih salah sepanjang segmen. | `/code-review medium` | fixed | Tempat di segmen dihitung dari jarak tempuh rekor, bukan dari posisinya. Test: lingkaran 1,6 km. |
| 2 | Satu ride rekor yang gagal dibaca membuat semua segmen kembali ke laju rata-rata. | `/code-review medium` | fixed | Tiap segmen dibaca dan dicatat gagalnya sendiri-sendiri. |
| 3 | Segmen di dekat titik mulai bisa memakai laju rata-rata karena menunggu semua segmen lain selesai dibaca. | `/code-review medium` | fixed | Laju dipasang begitu satu segmen selesai dibaca. Sisa risikonya ada di REPORT §8. |
| 4 | Bila rekor memuat jalan memutar atau rekaman terputus, tempatnya di segmen bergeser jauh dan selisih salah. | `/code-review medium`, ronde 2 | fixed | Laju rekor hanya dipakai bila jarak tempuhnya beda paling banyak 10% dari panjang segmen; selain itu laju rata-rata. |
