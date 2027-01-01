# Bugs — T10.24

| # | Temuan | Bukti | Status |
|---|---|---|---|
| 1 | Merapikan salinan database memakai memori sebesar databasenya, karena SQLite di Android selalu menyimpan file sementara `VACUUM` di memori | Emulator: 387 MB memori native dengan database uji 339 MB. Dengan 500 ride databasenya 76 MB. Kode lama | open. Baru jadi masalah di HP RAM kecil dengan ribuan ride |
| 2 | Setelah halaman dibuka lagi, backup yang masih berjalan tidak terlihat: tulisannya ada di bawah layar | Emulator, screenshot | fixed: pindah ke banner di atas |
| 3 | Penyimpanan habis di tengah backup: file dihapus dengan benar, tapi Android ikut mematikan app. Penyedia folder Download miliknya jatuh, dan app yang sedang memakainya ditutup | `logcat`: "Killing com.ridecomp.app: depends on provider DownloadStorageProvider in dying proc" | fixed: ruang kosong dicek sebelum mulai |
| 4 | Pemeriksaan ruang menolak HP dengan sisa 400 MB, padahal yang dibutuhkan 172 MB. Android menyisihkan sekitar 500 MB | Emulator | fixed: memakai ruang kosong sebenarnya, juga untuk Google Drive |
| R1 | Code review: galat selain I/O dari lokasi yang dipilih membuat app berhenti, atau status tersangkut di "sedang diproses" | Benar | fixed, dua test baru |
| R2 | Code review: kebutuhan ruang turun dari 3 kali ke 2 kali ukuran database, padahal `VACUUM` masih punya file sementara | File sementaranya di memori, bukan di penyimpanan (nomor 1). Terukur: `VACUUM` hanya menulis 76 MB untuk database 76 MB | wontfix |
| R3 | Code review: Android bisa mematikan app di tengah backup, dan file rusak tertinggal | Benar, batas yang disetujui di rencana. Ditulis di `12-FEATURE-SPECS.md` §12.3. Peluangnya jauh lebih kecil karena backup sekarang beberapa detik | wontfix |
| R4 | Code review: file kosong yang sengaja dipilih pengguna ikut dihapus, dan pesan "hapus sendiri" menutupi sebab aslinya | File kosong tidak berisi apa pun. Kalau file rusak tertinggal, yang perlu diketahui pengguna adalah menghapusnya | wontfix |
| R5 | Code review: backup yang selesai bisa membuka tombol saat restore masih berjalan | Tidak bisa terjadi: selama salah satunya berjalan, tombol lainnya mati, dan restore dari Drive menunggu | wontfix |
| R6 | Code review: hasil backup yang belum dilihat bisa tertimpa backup berikutnya | Tidak bisa terjadi: backup hanya dimulai dari halaman yang langsung menampilkan hasil sebelumnya | wontfix |
| R7 | Code review: tanpa jurnal, salinan yang terputus jadi rusak dan bisa ikut terkirim | Salinan selalu dibuang kalau gagal (`BackupWriter`, `finally`). Google Drive juga memeriksa keutuhannya sebelum mengirim | wontfix |
