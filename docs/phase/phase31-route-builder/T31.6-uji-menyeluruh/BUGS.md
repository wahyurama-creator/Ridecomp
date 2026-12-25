# Bug & temuan — T31.6 Uji menyeluruh

| # | Temuan | Sumber | Status | Perbaikan |
|---|---|---|---|---|
| 1 | Build release gagal: `PlannerPins` (T31.3) memakai `androidx.core`, yang di `:ui-common` hanya ada di build debug. | Build release | fixed | Gambar pin dibuat dengan `ImageBitmap` dari Compose. Tidak ada dependency baru. |
| 2 | Pengguna baru yang selesai mengunduh peta pertamanya tetap melihat seluruh Indonesia. | Emulator, release | fixed | Peta pindah ke provinsi yang baru diunduh, selama belum ada titik. |
| 3 | Rute dengan titik ketukan rusak: "Ubah rute" terbuka lalu langsung tertutup tanpa keterangan. | Emulator | fixed | Tombolnya disembunyikan, sama seperti rute hasil import. |
| 4 | Menyimpan ulang rute setelah data tanjakan dihapus ikut menghapus ketinggian rute itu, walaupun hanya namanya yang diganti. | Emulator, kode | fixed | Garis yang tidak berubah memakai ketinggian yang sudah tersimpan. |
| 5 | Tema terang tanpa peta dan tanpa internet: latar peta berwarna biru, mirip laut. | Emulator | fixed | Tanpa peta sama sekali, latarnya memakai warna daratan. |
