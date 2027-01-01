# Bugs — T39.3

| # | Temuan | Bukti | Status |
|---|---|---|---|
| 1 | Test perangkat `a_ride_goes_on_when_damage_is_found_during_it` gagal. Test merusak halaman di tengah file, dan halaman itu sekarang berisi indeks, jadi membaca titik ride tidak menemukan kerusakan | Gagal 4 dari 4 kali, pesannya "Expected an exception … but was completed successfully" | fixed: test memilih halaman yang berisi baris data. 58 test lulus. Kode app tidak berubah |
| 2 | Lima test perangkat di `:ui-common` (3) dan `:feature-training` (2) gagal di Android 17 | `NoSuchMethodException: InputManager.getInstance` dari Espresso. Test-nya gagal sebelum menyentuh kode app | open. Perlu Espresso yang mendukung Android 17, jadi menunggu izin update dependency |
| 3 | Halaman Rekor mematahkan kata di layar 320 dp dengan teks 200 % | Dilihat di emulator. Halaman itu tidak disentuh task ini | open |
| 4 | Medali membesar di layar mendatar, dan isi lembar badge rahasia tidak di tengah | Dilihat di emulator | fixed, dicek ulang di emulator |
| 5 | Paspor menulis 12.602 km setelah sampai Merauke, padahal stempelnya 12.603 | Dilihat di emulator | fixed, dengan test yang gagal dulu (D-386) |
