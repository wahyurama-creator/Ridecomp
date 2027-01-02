# Bugs — T39.3

| # | Temuan | Bukti | Status |
|---|---|---|---|
| 1 | Test perangkat `a_ride_goes_on_when_damage_is_found_during_it` gagal. Test merusak halaman di tengah file, dan halaman itu sekarang berisi indeks, jadi membaca titik ride tidak menemukan kerusakan | Gagal 4 dari 4 kali, pesannya "Expected an exception … but was completed successfully" | fixed: test memilih halaman yang berisi baris data. 58 test lulus. Kode app tidak berubah |
| 2 | Lima test perangkat di `:ui-common` (3) dan `:feature-training` (2) gagal di Android 17 | `NoSuchMethodException: InputManager.getInstance` dari Espresso. Test-nya gagal sebelum menyentuh kode app | open. Perlu Espresso yang mendukung Android 17, jadi menunggu izin update dependency |
| 3 | Halaman Rekor mematahkan kata di layar 320 dp dengan teks 200 % | Dilihat di emulator. Halaman itu tidak disentuh task ini | fixed di [T10.25](../../phase10-beta-release/T10.25-bug-sebelum-rilis/REPORT.md) |
| 4 | Medali membesar di layar mendatar, dan isi lembar badge rahasia tidak di tengah | Dilihat di emulator | fixed, dicek ulang di emulator |
| 5 | Paspor menulis 12.602 km setelah sampai Merauke, padahal stempelnya 12.603 | Dilihat di emulator | fixed, dengan test yang gagal dulu (D-386) |
| R1 | Code review: menekan Hapus aktivitas bisa membuat app crash kalau database rusak, karena daftar badge dibaca tanpa penjaga | Test dengan pembacaan yang gagal | fixed: lembarnya tetap terbuka, tanpa daftar badge |
| R2 | Code review: lembar hapus terbuka sebelum daftar badge selesai dibaca, jadi bisa dikonfirmasi tanpa melihatnya. Saat dibuka lagi, daftar lama sempat tampil | Test dengan pembacaan yang ditahan | fixed: lembar terbuka setelah daftarnya ada |
| R3 | Code review: id badge bulanan yang rusak, misalnya dari file backup, membuat app crash sejak Beranda | Test dengan lima id rusak, lalu dua di antaranya di database emulator | fixed: id itu dilewati |
| R4 | Code review: di layar sempit persen baterai hilang dari Beranda walau tempatnya ada, juga tanpa streak | Dibaca dari kode | fixed: dihitung dari tempat yang tersisa, dicek di 360 dp dengan teks 130 % |
| R5 | Code review: tinggi lima gunung ditulis dua kali, di `BadgeConfig` dan di layar | Dibaca dari kode | fixed, dengan test yang mencocokkan keduanya |
| R6 | Code review: `BadgesViewModel` menyimpang dari aturan `UdfViewModel` tanpa tanda | Aturan di CLAUDE.md | fixed: diberi `RULE-EXCEPTION` dan dicatat (D-388) |
| R7 | Code review: gambar sepeda di Paspor bisa crash di wadah yang lebih sempit dari 38 dp | Dibaca dari kode, tidak ada HP sesempit itu | fixed |
| R8 | Lembar hapus menulis "Desember 2026" hilang, padahal medalinya hanya turun dari 3 ke 2 tantangan | Dibaca ulang setelah review, dibuktikan di emulator | fixed: "Desember 2026 (3 dari 3)" |
| R9 | Dua `when` memakai `else`, jadi kelompok badge baru bisa terlewat tanpa peringatan (KT-08) | Dibaca ulang setelah review | fixed |
| R10 | Di layar 360 dp, nama badge terbaru yang berdampingan hampir menempel | Dilihat di emulator | fixed |
| R11 | Code review: streak tidak berganti tepat tengah malam kalau app terus terbuka di layar | Dari cara kerja kode: angkanya dihitung ulang setiap app dibuka lagi setelah lebih dari 5 detik di belakang | wontfix, hanya terjadi saat layar menyala melewati tengah malam |
| R12 | Code review: lembar badge bulan ini menutup sendiri kalau tantangan tercapai saat lembarnya terbuka | Dibaca dari kode | wontfix, butuh ride yang selesai diproses tepat saat itu |
