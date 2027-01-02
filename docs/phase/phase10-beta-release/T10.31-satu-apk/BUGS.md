# Bugs — T10.31

| # | Temuan | Sumber | Status |
|---|---|---|---|
| 1 | "Aplikasi tidak terinstal" saat memasang `RideComp-0.14.0-arm64-v8a.apk` | Laporan pengguna 2026-12-31, disebut POCO X7 Pro Android 17 | open |
| 2 | Landing page menyebut pesan "Aplikasi tidak kompatibel", padahal yang muncul "Aplikasi tidak diinstal" tanpa alasan | Dicoba di Android 17 | open |

**Nomor 1, yang sudah dicek (2027-01-02):**
- Screenshot pelapor menunjukkan total penyimpanan 22,98 GB, jadi HP 32 GB. Angka di halaman Download Chrome itu total, bukan sisa: di HP uji 10,41 GB = ukuran partisinya. POCO X7 Pro paling kecil 256 GB, dan dialog pemasang di Android 17 bentuknya lain. Screenshot itu dari HP lain yang lebih lama.
- Dugaan: HP itu memakai Android 32-bit, filenya 64-bit. Di Android 17, file yang salah jenis memberi `INSTALL_FAILED_NO_MATCHING_ABIS` dan pesan yang sama. Belum terbukti di HP pelapor.
- Pesan yang sama juga muncul kalau pengguna memilih "Jangan instal" di Play Protect.
- Situs tidak bisa mendeteksi jenis HP: Chrome di Android selalu melaporkan `Linux armv81` dan mengosongkan arsitektur serta bit prosesornya.
