# Bug & temuan — T31.5 Simpan, bagikan, dan ubah rute

| # | Temuan | Sumber | Status | Perbaikan |
|---|---|---|---|---|
| 1 | Peta kosong setelah kembali dari halaman simpan. | Emulator | fixed | Peta dipasang bersama kotaknya, sama seperti `RouteMap`. |
| 2 | Rute yang dibuka untuk diubah terpotong di tepi layar. | Emulator | fixed | Peta dibuka selebar seluruh rute. |
| 3 | Bentuk garis di daftar tidak berubah setelah rute diubah. | Emulator | fixed | Garis dibaca lagi saat panjang rute berubah. |
| 4 | Satuan "m" turun sendiri ke baris baru di layar kecil. | Emulator | fixed | Angka dan satuan tidak dipisah. |
| 5 | Tiga tombol tidak muat di 320 dp dengan huruf besar. | Emulator | fixed | "Balik ke awal" pindah ke baris bawah. |
| 6 | Waktu ride lama di rute yang diubah jadi salah untuk ghost dan perbandingan. | Kode | fixed | Waktunya dikosongkan dan dihitung ulang (D-268). |
