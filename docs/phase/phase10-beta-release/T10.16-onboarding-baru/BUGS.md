# Bug & temuan — T10.16 Onboarding baru

| # | Temuan | Sumber | Status | Perbaikan |
|---|---|---|---|---|
| 1 | Izin lokasi yang ditolak permanen membuat pengguna mentok di langkah izin. | Baca kode | fixed | Tombol berubah jadi "Buka setelan aplikasi". |
| 2 | Tujuan latihan disimpan per jenis sepeda, jadi tujuan bisa menempel ke jenis yang salah. | Baca kode | fixed | Disimpan untuk jenis sepeda yang dipilih, dan jenis itu jadi aktif. |
| 3 | Garis penggaris berat keluar dari kartu. | Tes emulator | fixed | Isi kartu dipotong di tepinya. |
| 4 | MTB, Gravel, dan Commute mendapat ban bawaan 700x25c. | Tes emulator | fixed | Ban bawaan mengikuti jenis: 29x2.2, 700x40c, 700x35c. Sepeda yang sudah tersimpan tidak berubah. |
| 5 | Di layar 320 dp nama RideComp terlipat dan gambar menutupi pilihan. | Tes emulator | fixed | Nama disembunyikan, gambar dan angka mengecil. |
| 6 | Judul pemilih tanggal terpotong. | Tes emulator | fixed | Judul dihapus, juga di layar Latihan. |
| 7 | Layar Sensor tidak punya tombol kembali. | Tes emulator | fixed | Tombol kembali ditambahkan. |
| 8 | Di luar onboarding tidak ada yang mengganti jenis sepeda aktif untuk Latihan dan beranda, jadi keduanya tetap memakai jenis dari onboarding (atau Road) walau ride memakai jenis lain. | Baca kode | fixed | Jenis mengikuti sepeda yang dipilih (T10.17). |
| 9 | Gagal menyimpan pengalaman atau tujuan latihan membuat aplikasi crash. | Code review | fixed | Kegagalan ditangkap dan pengguna tetap lanjut, pilihannya bisa diisi lagi di aplikasi. |
| 10 | Tombol "Mulai pakai RideComp" yang diketuk dua kali berjalan dua kali. | Code review | fixed | Ketukan kedua diabaikan. |
| 11 | Onboarding mulai lagi dari tur kalau Android mematikan aplikasi di tengah jalan. | Code review | fixed | Langkah terakhir disimpan. |
| 12 | Berat badan pecahan tampil dibulatkan tapi tersimpan apa adanya. | Code review | wontfix | Tidak bisa terjadi: onboarding mulai dari 70 kg dan hanya memberi angka bulat. |
| 13 | Tanda titik legenda dan skala batang ditulis di berkas layarnya. | Code review | wontfix | Bukan teks yang perlu diterjemahkan, dan sudah berupa konstanta bernama. |
