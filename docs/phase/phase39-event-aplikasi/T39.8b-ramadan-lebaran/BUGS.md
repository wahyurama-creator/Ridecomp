# Bugs — T39.8b

| # | Temuan | Bukti | Status |
|---|---|---|---|
| 1 | Lembar Lebaran menulis "sejauh apa pun", padahal ride baru dihitung kalau jaraknya minimal 1 km atau lamanya 10 menit (`BadgeConfig`) | Ditemukan saat mencocokkan teks dengan kode | open: teks yang disetujui dipakai apa adanya, menunggu pilihan pemilik. Mengubahnya cukup di `isi.ini` |
| 2 | Tanggal di kartu share ditulis "Selasa, 09 Maret 2027", sedangkan kartu "selesai" menulis "9 Maret 2027" | Terlihat di emulator dengan ride 9 Maret. Nol di depan datang dari format tanggal lengkap bahasa Indonesia milik Android (`CardInput.kt`), dan berlaku di semua kartu share | open: sudah ada sebelum task ini, perlu perubahan kode app |
| 3 | Satu bintang di medali Ramadan menempel di ujung bulan | Terlihat di gambar 512 px | fixed: bintangnya digeser |
