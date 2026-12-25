# Bug & temuan — T28.0 Mesin jeda GPS adaptif

Semua temuan berasal dari `/code-review medium` dan hanya berlaku saat GPS lebih jarang dari 1 detik.

| # | Ronde | Temuan | Status | Perbaikan |
|---|---|---|---|---|
| 1 | 1 | Satu fix lambat bisa menjeda ride yang masih jalan. | fixed | Jeda otomatis hanya dinilai pada detik yang punya fix baru. |
| 2 | 1 | Jarak sampai titik berhenti hilang. | fixed | Fix berhenti yang mengikuti fix jalan tetap dihitung bila cukup jauh. |
| 3 | 1 | Persen baterai yang naik sendiri merusak pengukuran. | fixed | Pengukuran diulang dari awal. |
| 4 | 1 | Satu kecepatan salah menjadi kecepatan maksimum. | fixed | Lihat #11. |
| 5 | 1 | Segmen live yang dilewati kencang bisa terlewat pada jeda 5 detik. | wontfix | Batasan, tertulis di spesifikasi §3.1 dan D-239. |
| 6 | 1 | Getar sebelum belokan bisa terlewat. | fixed | Jeda paling lama 3 detik saat mengikuti rute (D-239). |
| 7 | 1 | Selisih ghost dan segmen naik-turun di antara dua fix. | fixed | Hanya dihitung saat ada fix baru. |
| 8 | 2 | Tanjakan terbaca terlalu rendah dan naik-turun, daya perkiraan ikut salah. | fixed | Jarak untuk tanjakan diteruskan dengan kecepatan terakhir. |
| 9 | 2 | Diam bisa menambah jarak karena posisi GPS bergeser. | fixed | Dua fix berhenti berurutan baru dihitung bila bergeser lebih dari 3× akurasi. |
| 10 | 2 | Rekor jarak palsu sampai 4 detik lebih cepat, dan GPX melompat. | fixed | Posisi dan jarak dibagi rata di antara dua fix (`SampleSpreader`, D-240). |
| 11 | 2 | Kecepatan maksimum ride terlalu rendah, maksimum lap terlalu tinggi. | fixed | Kecepatan satu fix harus didukung jarak yang ditempuh; ride dan lap memakai nilai yang sama. |
| 12 | 2 | Istirahat panjang dianggap baterai awet. | fixed | Jeda ≥ 5 menit tidak ikut diukur. |
| 13 | 3 | Dengan sensor roda, jarak tersimpan bisa mundur. | fixed | Jarak hanya dibagi bila semua detik yang ditahan masih sama. |
| 14 | 3 | Satu fix yang terlewat tetap membuat lompatan. | fixed | Detik tanpa posisi ikut ditahan, paling banyak 10. |
| 15 | 3 | Istirahat tidak dikenali bila app pulih saat dijeda. | fixed | Waktu jeda dimulai saat ride dipulihkan. |
| 16 | 3 | Penyimpanan darurat di baterai 5% membuat lompatan. | fixed | Detik yang ditahan menunggu fix. Bila HP mati sebelum itu, paling banyak 10 detik hilang (D-240). |
| 17 | 3–4 | Tanpa kecepatan dari GPS, satu posisi salah menjadi maksimum. | fixed | Dibandingkan juga dengan jarak yang melewati posisi itu. |
| 18 | 3 | Geseran pendek di antrean (kurang dari 3× akurasi) tidak dihitung. | wontfix | Menghitungnya membuat diam lama menambah jarak (ronde 4). Beberapa meter lebih baik hilang daripada bertambah palsu. |
| 19 | 4 | Saat sinyal hilang lama, data sensor ditulis tiap 11 detik, bukan 5. | fixed | Setelah 10 detik tanpa fix, data langsung disimpan lagi sampai sinyal kembali. |
| 20 | 4 | Kecepatan sebelum jeda bisa membenarkan kecepatan salah sesudahnya. | fixed | Riwayat dihapus saat ride dilanjutkan. |
| 21 | 5 | Pada GPS yang kadang tidak melaporkan kecepatan, jarak terakhir sebelum berhenti (kurang dari 3× akurasi) hilang. | wontfix | Kebalikannya (ronde 4) membuat diam menambah jarak berulang kali. Kehilangan sekali yang kecil dipilih. |
