# Bugs — T23.3b: Panduan workout di layar ride

Semua ditemukan sebelum merge (2026-12-23).

## Uji emulator

1. **[fixed]** Layar 320 dp: rentang target dan step berikutnya terpotong. Diperbaiki: label pendek dan dua baris.
2. **[fixed]** Layar pendek: angka terpotong oleh strip dan kartu "selesai". Diperbaiki: baris data mengalah; strip hanya di layar
   tinggi.
3. **[fixed]** Workout yang terpilih di pra-ride tidak terlihat tanpa menggulir. Diperbaiki: tampil paling atas.
4. **[fixed]** Layar 320×569 dp dengan dua banner: sisa step dan nilai target terpotong. Diperbaiki: baris "Berikutnya" ikut
   mengalah.

## Code review ronde 1 (`/code-review medium`)

5. **[fixed]** Workout yang menunggu pilihan rute bisa menempel ke ride lain. Diperbaiki: disimpan di tab Rute dan hilang saat
   rider meninggalkan tab itu.
6. **[fixed]** Workout hilang bila rider batal lalu memilih rute lain. Diperbaiki bersama #5.
7. **[fixed]** Pilihan workout di pra-ride hilang setelah proses dimatikan sistem. Diperbaiki: `SavedStateHandle` + test.
8. **[fixed]** Target kecepatan tetap tampil "--" di ride indoor tanpa sensor kecepatan. Diperbaiki + test.
9. **[fixed]** LEWATI STEP tidak memberi tanda di halaman data pada layar pendek, dan workout selesai tidak diumumkan di sana.
   Diperbaiki: banner lap, atau "✓ Workout selesai".
10. **[fixed]** Strip menghilang 10 detik terakhir step karena banner memendekkan halaman. Diperbaiki: ditentukan dari tinggi
    layar.
11. **[fixed]** "Sebentar lagi" dan "Berikutnya" menyebut target yang tidak bisa diukur. Diperbaiki.
12. **[fixed]** Angka tanpa nama di urutan halaman dan jumlah baris. Diperbaiki.

## Code review ronde 2

13. **[fixed]** Setelah PAUSE–LANJUTKAN, layar ride kembali ke halaman pertama (halaman workout), juga setelah workout selesai.
    Diperbaiki: halaman terakhir diingat. Terbukti di emulator.
14. **[fixed]** MULAI ditekan sebelum daftar workout terbaca: ride berjalan tanpa workout. Diperbaiki + test.
15. **[fixed]** Workout yang dihapus/diganti di pra-ride muncul lagi saat memilih rute lain. Diperbaiki. Terbukti di emulator.
16. **[fixed]** Strip dengan dua banner bisa memotong angka di layar 680–750 dp. Diperbaiki: strip mulai 760 dp; dicek di
    360×760 dp dengan dua banner.

## Code review ronde 3 (atas perbaikan ronde 2)

17. **[fixed]** Jeda di tengah geseran bisa membuat dua halaman tampil setengah-setengah setelah lanjut (akibat #13).
    Diperbaiki: halaman diluruskan saat layar kembali.
18. **[fixed]** Test #14 tidak menguji daftar yang belum terbaca. Diperbaiki.
19. **[wontfix]** Id workout yang sudah dihapus masih tersimpan di pra-ride. Layar menampilkan "Tanpa workout" dan ride
    berjalan biasa; menghapus id otomatis berisiko membuang workout yang baru saja disimpan.

## Masalah lama yang ikut diperbaiki (permintaan pemilik)

20. **[fixed]** MULAI ditekan terlalu cepat: ride berjalan tanpa rute, tanpa sesi rencana hari ini, atau dengan profil sepeda
    yang salah. Diperbaiki: layar mengirim pilihan rider dan service mencocokkannya dengan data tersimpan
    (`ResolveRideStartUseCase`; rute yang sudah dihapus diabaikan) + test.
21. **[fixed]** Halaman data di layar 320×569 dp memotong angka saat ada banner. Diperbaiki: baris terakhir mengalah selama
    tempatnya kurang (`DataGrid.minRowHeight`) + test.

## Batasan yang diketahui

22. **[open]** Bila bar tetap (target sesi, trainer) atau font sistem besar membuat halaman pendek sepanjang ride, baris terakhir
    ikut tersembunyi sepanjang ride. Sebelumnya baris itu tampil dengan angka terpotong. Rider bisa memindahkan metrik penting
    ke atas di Setelan → Halaman data.
