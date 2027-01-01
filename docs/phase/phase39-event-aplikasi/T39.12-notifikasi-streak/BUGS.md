# Bugs — T39.12

| # | Temuan | Bukti | Status |
|---|---|---|---|
| 1 | Notifikasi lama menempel sampai digeser, jadi setelah ride hari Minggu atau di minggu berikutnya tulisannya masih "belum ada ride" | Dilihat di emulator: notifikasi 2 Januari masih ada pada 16 Januari | fixed: hilang saat ride disimpan, app dibuka, atau setelah 31 jam. Yang pertama dicek ulang di emulator |
| 2 | Rencana menulis alarm bisa meleset "beberapa menit". Android memberi jendela 1 jam | `dumpsys alarm`: `window=+1h0m0s0ms` | fixed: teks sakelar menjadi "Sekitar jam 16.00" (D-396) |
| 3 | Ride yang disimpan lalu app langsung ditutup belum dianalisis, jadi tidak ikut daftar ride untuk badge. Pengingat akan bilang minggu itu kosong | Ditemukan saat membaca `BadgeDao.getRides` | fixed sebelum kode jalan: pengingat membaca semua ride tersimpan. Ada test |
| 4 | Pengingat latihan hilang setelah HP di-restart sampai app dibuka, padahal tabel resource menulis "app start/reboot" | Tidak ada penerima siaran restart di manifest. Kode lama | fixed: `BootReceiver` memasang keduanya, dicek di emulator |
| 5 | Sakelar "Pengingat harian" di Latihan bisa menyala walaupun notifikasi RideComp diblokir di HP, tanpa meminta izin | Dibaca di `TrainingUi.kt`, belum dicoba di emulator. Kode lama | open. Bisa memakai cara yang sama seperti sakelar streak |
