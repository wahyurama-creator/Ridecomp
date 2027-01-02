# Bugs — T39.7

| # | Temuan | Bukti | Status |
|---|---|---|---|
| 1 | Lembar yang dibuka dari dalam lembar lain memakai warna kartunya, jadi pilihan misi tidak terlihat sebagai kartu | Dilihat di emulator, tema terang. Kode lama di `SheetShell`, baru tampak karena lembar misi dibuka dari lembar streak | fixed: warna latar lembar pertama diteruskan ke lembar berikutnya |
| 2 | Ride minggu ini bisa ikut menentukan target tanpa ada test yang gagal | Perubahan sengaja di `possibleMissions` lolos | fixed: data testnya diubah supaya minggu ketiga menggeser nilai tengah |
| 3 | Badge misi berikutnya dihitung dari badge yang tersimpan, bukan dari jumlah misi. Kalau keduanya tidak cocok, sisa misinya salah | Ketahuan dari test `RewardsViewModel` | fixed: dihitung dari jumlah misi yang selesai |
| 4 | App yang terbuka melewati Minggu tengah malam masih menampilkan minggu lama | Dibaca di `ObserveBadgesUseCase`, belum dicoba. Berlaku juga untuk streak sejak T39.3 | open, hilang begitu halamannya dibuka lagi |
