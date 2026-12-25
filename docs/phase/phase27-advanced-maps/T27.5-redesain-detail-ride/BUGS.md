# Bug & temuan — T27.5 Redesain detail ride

| # | Temuan | Sumber | Status | Perbaikan |
|---|---|---|---|---|
| 1 | Sentuhan di sisi kiri grafik kecepatan bisa menampilkan nilai batang sebelahnya. | Review agent | fixed | Posisi sentuh dan gambar memakai hitungan yang sama. |
| 2 | Jarak yang loncat setelah sinyal GPS kembali membuat satu km tampak terlalu cepat. | Review agent | fixed | Lompatan di atas batas kecepatan wajar dan jarak mundur tidak dihitung. Ada test. |
| 3 | "Tercepat" (sesaat) dan batang paling terang (rata-rata km tertinggi) bisa dikira sama. | Review agent | fixed | Dijelaskan di ⓘ. |
| 4 | Label jarak bertabrakan di ride 120 km dan di layar kecil. | Tes emulator | fixed | Label yang tidak muat dilewati secara teratur. |
| 5 | Teks "selisih 202 m" patah di tengah kata pada lebar 320 dp dengan huruf 1,3×. | Tes emulator | fixed | Angka dan titik mendapat tempat lebih dulu. |
| 6 | Zona detak jantung tidak muncul setelah HR maks diisi dari halaman ini, harus buka ulang ride. Bug lama. | Tes emulator | fixed | Halaman memuat ulang saat profil berubah. Ada test. |
| 7 | Angka di atas kolom power dan cadence bersentuhan di layar kecil. | Tes emulator | fixed | Bila tidak muat, hanya kolom tertinggi yang diberi angka; sisanya lewat sentuhan. |
| 8 | Batang terakhir menyebut jarak melewati akhir ride ("1,4–1,6" untuk ride 1,5 km). | Tes emulator | fixed | Dibatasi sampai jarak ride. |
| 9 | Tanggal di bawah judul tetap memakai bahasa lama setelah bahasa app diganti. Formatnya sudah begitu sebelum T27.5. | Tes emulator | fixed | Tanggal memakai bahasa aplikasi saat ditampilkan, juga di Beranda, Riwayat, dan perbandingan ride. Diperbaiki di branch T31.6. |
| 10 | Di daftar Riwayat, angka tanjakan patah ke bawah pada lebar 320 dp dengan huruf 1,3×. Tidak disentuh T27.5. | Tes emulator | fixed | Angka tanjakan pindah utuh ke baris bawah kalau tidak muat. Diperbaiki di branch T31.6. |
| 11 | Gelembung nilai detak jantung yang sedang tampil tidak menyebut zona saat zona baru muncul setelah profil diisi. | Pengecekan hasil `/code-review` | fixed | Teksnya dihitung ulang saat zona berubah. |
| 12 | Detik yang melewati batas km masuk seluruhnya ke km sebelumnya. | `/code-review` | wontfix | Jarak dan waktunya pindah bersama, data 1 kali per detik; pengaruhnya tidak terlihat. |
| 13 | "Z3", "<50", "100+" tidak ada di `strings.xml`. | `/code-review` | wontfix | Simbol dan angka, sama di semua bahasa. |
| 14 | Mengubah profil memuat ulang analisis ride yang sedang terbuka. | `/code-review` | wontfix | Disengaja (#6). Profil hanya disimpan oleh pengguna. |
| 15 | Cadence saat berhenti ikut dihitung. | `/code-review` | wontfix | Sama dengan rata-rata cadence, dan perlu untuk trainer tanpa sensor kecepatan. |
