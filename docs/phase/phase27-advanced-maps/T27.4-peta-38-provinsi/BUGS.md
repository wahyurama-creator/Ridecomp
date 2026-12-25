# Bug & temuan — T27.4 Peta offline untuk 38 provinsi

| # | Temuan | Sumber | Status | Perbaikan |
|---|---|---|---|---|
| 1 | Pesan "tidak muat" menempel setelah pengguna memilih unduhan yang lebih kecil. | Review agent | fixed | Bagian yang tidak dipilih dibersihkan. Ada test. |
| 2 | Jeda tepat saat satu bagian selesai menandainya "dijeda" lagi. | Review agent | fixed | Pencatatan selesai tidak bisa terpotong. |
| 3 | Unduhan yang dibatalkan bisa tetap tampak berjalan dan menghalangi unduhan lain. Bug lama. | Review agent | fixed | Unduhan yang sudah berhenti tidak bisa melapor lagi. Ada test. |
| 4 | Menutup app tepat setelah menekan unduh tidak menghentikan unduhan. Bug lama. | Review agent | fixed | Mulai dan jeda langsung berurutan. Ada test. |
| 5 | Ketukan unduh kedua dalam jeda singkat hilang tanpa tanda. Bug lama. | Review agent | fixed | Progres tampil seketika sehingga tombol lain nonaktif. |
| 6 | Hapus memakai data saat dialog dibuka, bukan yang terbaru. | Review agent | fixed | Provinsi dibaca ulang saat dikonfirmasi. |
| 7 | Unduhan yang dijeda tidak bisa dihapus. Bug lama. | Review agent | fixed | Ada tombol hapus. |
| 8 | Mengunduh saat ride hanya menampilkan "terhenti". | Tes emulator | fixed | "Tidak saat ride, unduh setelah selesai". |
| 9 | Tombol hapus muncul di provinsi yang ditolak tanpa data apa pun. | Tes emulator | fixed | Hanya bila ada yang bisa dihapus. Ada test. |
| 10 | Tautan "+ Data tanjakan" terlalu jauh; perbaikan pertama membuatnya bertabrakan di 320 dp. | Tes emulator | fixed | Teks menempel di atas area sentuhnya. |
| 11 | Pesan menyuruh menyalakan data seluler, tetapi sakelarnya hilang saat mencari. | Tes emulator | fixed | Sakelar selalu tampil. |
| 12 | Pesan "tidak ada internet" tetap tampil setelah internet kembali. | Tes emulator | wontfix | Hilang saat unduh diketuk lagi; app tidak memantau jaringan terus-menerus. |
| 13 | Batal di tengah unduhan gabungan menyimpan data tanjakan yang sudah selesai. | Tes emulator | wontfix | Datanya utuh dan berguna, bisa dihapus dengan satu ketukan. |
| 14 | Dengan 320 dp, huruf 1,3×, dan layar mendatar, tombol unduh menutupi sebagian besar panel. | Tes emulator | wontfix | Pilihan tetap bisa digulir. |
| 15 | "Tercepat 30 dtk" 38,3 km/jam di atas kecepatan maks 25,9 pada satu ride simulasi. | Tes emulator | wontfix | Tidak muncul lagi saat posisi dikirim tepat tiap detik (26,9); kecepatan yang dikirim simulasi tetap. |
| 16 | Gagal membaca atau menulis penyimpanan saat mengunduh membuat baris macet "mengunduh" atau app tertutup. | Review agent (putaran 2) | fixed | Tampil sebagai gagal dan bisa dicoba lagi. Ada test. |
| 17 | Unduhan yang baru dibatalkan bisa muncul lagi sebagai "dijeda" bila layar segera dibuka ulang. | Review agent (putaran 2) | fixed | File yang sedang dihapus tidak dianggap jeda. Ada test. |
| 18 | Batal tepat saat file selesai dipasang tetap menyisakan provinsi terpasang. | Review agent (putaran 2) | wontfix | Hanya sepersekian detik; datanya utuh dan bisa dihapus. |
