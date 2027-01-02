# Bugs — T38.3

| # | Temuan | Bukti | Status |
|---|---|---|---|
| 26 | Detik rekaman terlewat saat HP sibuk. `RecordingService.tickLoop` menunggu 1 detik **setelah** pekerjaan tiap detik selesai, jadi putarannya selalu lebih dari 1 detik. Jarak dan waktu bergerak tetap benar, karena dihitung dari selisih waktu. Kalori dan waktu di zona dihitung per detik yang tercatat, jadi kurang. Bug lama, bukan dari T38.3 | Dua ride simulasi di emulator. Emulator sibuk: 83 dari 410 detik hilang (20 %), kalori 53 kkal padahal sekitar 65. Emulator santai: 9 dari 380 detik hilang (2,4 %). Besarnya di HP sungguhan belum diukur | fixed di [T38.3e](../T38.3e-kalori-auto-pause/REPORT.md) |
| R1 | Code review: rekor power bisa disusun dari potongan sebelum dan sesudah sinyal putus yang panjang, lalu menaikkan perkiraan FTP | 10 menit 300 W, putus 10 menit, 10 menit 300 W: tercatat rekor 20 menit 300 W | fixed (D-363), dengan test |
| R2 | Code review: rata-rata 3 dan 10 detik setelah putus masih memuat angka sebelum putus. Hasil latihan juga | 300 W, putus, lalu 200 W: dua detik pertama dinilai di atas target | fixed, dengan test |

Nomornya melanjutkan daftar temuan [T38.2](../T38.2-audit-sensor/REPORT.md). Nomor 25 dipakai untuk dugaan jarak GPS, yang ternyata kecil.
