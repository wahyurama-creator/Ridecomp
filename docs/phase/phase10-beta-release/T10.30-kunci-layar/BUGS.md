# Bugs — T10.30

| # | Temuan | Sumber | Status |
|---|---|---|---|
| 1 | Uji sentuh tidak bisa jalan di Android 17 (`NoSuchMethodException: InputManager.getInstance`) | Uji di emulator | fixed di `:feature-ride` dengan Espresso 3.7.0. `:ui-common` dan `:feature-training` masih terkena ([T39.3](../../phase39-event-aplikasi/T39.3-halaman-badge/BUGS.md) nomor 2), perbaikannya satu baris yang sama |
| R1 | Jari yang tergeser keluar dari bar buka kunci langsung membuka kunci. SOS memakai kode yang sama (`holdToConfirm`): sentuhan sekilas, atau menggulir layar jeda dengan jari di atas SOS, langsung memulai hitungan SOS. Untuk SOS, bug ini ada di semua rilis sejak 0.9.0. Pesan tidak langsung terkirim, karena hitungannya masih bisa dibatalkan | Code review, dibuktikan dua uji yang gagal dulu | fixed: hanya waktu yang habis yang dihitung sebagai menahan |
| R2 | Baris status naik 8 dp, jadi tepi bawah SELESAI terpotong di layar jeda 320 dp (kemunduran dari T13.4) | Code review, terlihat di emulator | fixed: jarak atas layar jeda dikurangi 8 dp |
| R3 | Kalau baris status disembunyikan (ketuk dua kali), gemboknya ikut hilang | Code review | wontfix: ketuk dua kali lagi menampilkannya. Saat terkunci baris itu tidak bisa disembunyikan |
| R4 | Tombol yang masih terlihat saat terkunci (pengingat, LANJUTKAN, SELESAI) tetap bisa dijalankan lewat TalkBack | Code review | wontfix: aksi TalkBack dipilih dengan sengaja, bukan sentuhan hujan atau saku. PAUSE dan LAP memang tidak ada di layar saat terkunci |
| R5 | Kunci tersisa setelah aplikasi dimatikan sistem dan dipulihkan | Code review | bukan bug: bar buka kunci selalu tampil selama terkunci, dan kunci hilang bersama layar ride |
