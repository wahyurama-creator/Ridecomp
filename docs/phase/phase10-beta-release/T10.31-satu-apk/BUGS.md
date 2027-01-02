# Bugs — T10.31

| # | Temuan | Sumber | Status |
|---|---|---|---|
| 1 | "Aplikasi tidak terinstal" saat memasang `RideComp-0.14.0-arm64-v8a.apk` | Laporan pengguna 2026-12-31, disebut POCO X7 Pro Android 17 | fixed: satu APK untuk semua HP (D-447). Berlaku mulai rilis berikutnya. Penyebab di HP pelapor belum terbukti |
| 2 | Landing page menyebut pesan "Aplikasi tidak kompatibel", padahal yang muncul "Aplikasi tidak diinstal" tanpa alasan | Dicoba di Android 17 | fixed: kalimatnya diganti tautan 64-bit dan 32-bit. Situs belum diunggah |
| 3 | APK universal pertama 48 MB: pustaka Android ikut membawa kode untuk prosesor x86 | Build rilis | fixed: dikeluarkan lewat `packaging`, jadi 25,6 MB |
| 4 | Bilah atas dan semua sepeda 3D hilang dari landing page, karena pemicunya ikut terhapus bersama `opening.js` | Halaman lama dan baru dibandingkan | fixed: dipindah ke `site/start.js`, dan `site/check.mjs` sekarang memeriksanya |
| R1 | Tautan statis menunjuk APK universal 0.14.0 yang tidak ada | `/code-review` | wontfix: `releases.js` mengarahkannya ke file yang ada, dan `release.py isi` menulis versi baru sebelum situs diunggah. Situs tidak diunggah sebelum rilis |
| R2 | Ukuran file di halaman masih 17 MB, padahal APK universal 25,6 MB | `/code-review` | wontfix: diisi `release.py isi` dari APK rilis. `release.py cek` menolak selama belum diisi |
| R3 | Perangkat berprosesor Intel (x86) tetap mendapat "Aplikasi tidak diinstal" | `/code-review` | wontfix: dari dulu tidak didukung, dan menambahkannya membuat APK 48 MB. Dicatat di REPORT §7 |
| R4 | Kalau unduhan otomatis diblokir, panduan disebut tidak punya tautan | `/code-review` | bukan bug: tautan "Unduh lagi" tampil sebelum unduhan dicoba, diperiksa di `site/check.mjs`. Kalau `sessionStorage` diblokir, tombolnya mengunduh langsung seperti biasa |

**Nomor 1, yang sudah dicek (2027-01-02):**
- Screenshot pelapor menunjukkan total penyimpanan 22,98 GB, jadi HP 32 GB. Angka di halaman Download Chrome itu total, bukan sisa: di HP uji 10,41 GB = ukuran partisinya. POCO X7 Pro paling kecil 256 GB, dan dialog pemasang di Android 17 bentuknya lain. Screenshot itu dari HP lain yang lebih lama.
- Dugaan: HP itu memakai Android 32-bit, filenya 64-bit. Di Android 17, file yang salah jenis memberi `INSTALL_FAILED_NO_MATCHING_ABIS` dan pesan yang sama. Belum terbukti di HP pelapor.
- Pesan yang sama juga muncul kalau pengguna memilih "Jangan instal" di Play Protect.
- Situs tidak bisa mendeteksi jenis HP: Chrome di Android selalu melaporkan `Linux armv81` dan mengosongkan arsitektur serta bit prosesornya.
