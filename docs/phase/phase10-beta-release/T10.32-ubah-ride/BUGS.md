# Bugs — T10.32

| # | Temuan | Sumber | Status |
|---|---|---|---|
| 1 | Menu bawah tampil di halaman ubah. Satu ketukan di tab membuang isian tanpa bertanya | Uji di emulator | fixed: halaman ini tanpa menu bawah, dengan uji |
| 2 | Di layar 320 dp dengan papan ketik terbuka, "Simpan" menutupi hampir semua ruang tulis | Uji di emulator | fixed: tombolnya ikut tergulir kalau ruangnya kurang |
| 3 | Judul panjang jadi enam baris di layar 320 dp karena terdesak tombol | Uji di emulator | fixed: paling banyak tiga baris. Judul lengkapnya ada di halaman ubah |
| R1 | Nama sepeda di detail ride tetap yang lama kalau diganti atau dihapus dari Setelan, karena tab Riwayat tetap hidup di belakang | Code review, dibuktikan uji yang gagal dulu | fixed: kartunya mengikuti daftar sepeda |
| R2 | Menyimpan dengan sepeda yang sudah dihapus dikira membuat aplikasi berhenti | Code review | bukan bug: `activities.bike_id` tidak punya foreign key. Nomor sepeda tidak dipakai ulang, dan kartunya tidak menampilkan sepeda yang sudah tidak ada |
| R3 | Ganti nama di halaman ringkasan menulis ulang sepeda dan catatan | Code review | bukan bug: selama halaman itu terbuka tidak ada yang mengubah keduanya |
| R4 | Penanda backup membaca kolom `note`, dikira gagal di database lama | Code review | bukan bug: database selalu dinaikkan ke v23 sebelum dibaca. Akibatnya hanya satu unggahan Drive tambahan setelah aplikasi diperbarui |
| R5 | Gagal menulis ke database (misalnya memori penuh) tidak ditangani di halaman ubah | Code review | wontfix: sama dengan halaman simpan lain, misalnya sepeda dan komponen |
| R6 | Tidak ada pilihan "tanpa sepeda" | Code review | wontfix: tidak ada di mockup yang disetujui |
| R7 | Menambah satu spasi lalu keluar tetap ditanya "Buang perubahan?" | Code review | wontfix: tidak ada isian yang hilang |
| R8 | Kembali atau Simpan saat halaman masih memuat | Code review | bukan bug: Kembali langsung menutup, Simpan belum aktif |
