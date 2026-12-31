# Bugs — T38.3

| # | Temuan | Bukti | Status |
|---|---|---|---|
| 26 | Detik rekaman terlewat saat HP sibuk. `RecordingService.tickLoop` menunggu 1 detik **setelah** pekerjaan tiap detik selesai, jadi putarannya selalu lebih dari 1 detik. Jarak dan waktu bergerak tetap benar, karena dihitung dari selisih waktu. Kalori dan waktu di zona dihitung per detik yang tercatat, jadi kurang. Bug lama, bukan dari T38.3 | Dua ride simulasi di emulator. Emulator sibuk: 83 dari 410 detik hilang (20 %), kalori 53 kkal padahal sekitar 65. Emulator santai: 9 dari 380 detik hilang (2,4 %). Besarnya di HP sungguhan belum diukur | open, diusulkan masuk T38.3e (kalori dan waktu) |

Nomornya melanjutkan daftar temuan [T38.2](../T38.2-audit-sensor/REPORT.md). Nomor 25 dipakai untuk dugaan jarak GPS, yang ternyata kecil.
