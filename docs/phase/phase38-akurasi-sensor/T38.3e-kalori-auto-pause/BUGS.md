# Bugs — T38.3e

| # | Temuan | Bukti | Status |
|---|---|---|---|
| 27 | Membuat segmen menghitung ulang beban latihan semua ride lama dengan FTP hari ini, jadi grafik Fitness dan Kelelahan ikut berubah. Bug lama | FTP 200, beban 100. FTP naik ke 250 lalu segmen dibuat: beban ride lama menjadi 64 | fixed. Beban hanya dihitung untuk ride yang baru disimpan (D-367), dengan test |
| P1 | Menekan Jeda tepat saat mulai jalan lagi menyimpan 2 detik yang tidak masuk waktu bergerak. Dibuat oleh task ini, ditemukan saat membaca ulang kode | 72 detik tersimpan, seharusnya 70 | fixed, dengan test |
| R1 | Code review: Home menyusun rencana latihan tanpa memperpanjang tren ke hari ini, jadi memakai Form dari hari ride terakhir. Bug lama | Ride berat tiga hari lalu, tab Latihan tidak dibuka: hari ini disarankan interval, seharusnya santai | fixed, dengan test |
| R2 | Code review: satu nilai kecepatan 0 yang salah tepat sebelum sinyal hilang dianggap awal berhenti. Dibuat oleh task ini | Sinyal hilang 30 detik lalu berhenti: jeda dihitung 31 detik terlalu awal | fixed, dengan test |
| N1 | Setelah app mati paksa dan pulih, detik terekam 3 lebih banyak dari waktu bergerak | Ride B di emulator: 386 dan 383 | wontfix. Terjadi sekali per pemulihan, di bawah 1 % pada ride 6 menit |
| N2 | Sensor simulasi tidak kembali setelah app dimatikan paksa: sakelarnya dibaca sebelum selesai dimuat. Hanya di build debug | Ride B: tanpa detak jantung dan power sejak menit ke-3 | fixed di T38.3b |
