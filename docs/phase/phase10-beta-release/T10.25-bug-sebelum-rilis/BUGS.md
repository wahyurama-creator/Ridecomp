# Bugs — T10.25

Semua dari code review.

| # | Temuan | Penilaian | Status |
|---|---|---|---|
| R1 | Nama rute yang diganti selagi tanjakan dihitung bisa tertimpa nama lama | Benar | fixed: rute dibaca ulang sebelum ditulis, ada test |
| R2 | Daftar peta offline di halaman rute menunggu hitungan tanjakan selesai | Benar | fixed: berjalan terpisah |
| R3 | Peta tanpa rute dan tanpa GPS pindah ke Indonesia, tidak lagi ke tampilan bawaan | Disengaja. Tampilan bawaannya Samudra Atlantik | wontfix |
| R4 | Garis rute yang diisi ulang bisa berbeda dari yang lama | Titiknya diambil dari rute tersimpan, tidak dicari ulang. Ada test yang membandingkannya | wontfix |
| R5 | Tanpa data tanjakan, hitungan diulang setiap halaman dibuka | Tanpa data, pembacaannya langsung berhenti | wontfix |
| R6 | Tanpa menu bawah, halaman peta mungkin tidak punya jalan kembali | Ketiganya punya tombol kembali di atas, dilihat di emulator | wontfix |
