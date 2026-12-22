# Bugs — T23.3b: Panduan workout di layar ride

Semua ditemukan sebelum merge (2026-12-23).

## Uji emulator

1. **[fixed]** Layar 320 dp: rentang target dan step berikutnya terpotong. Diperbaiki: label pendek dan dua baris.
2. **[fixed]** Layar pendek: angka terpotong oleh strip dan kartu "selesai". Diperbaiki: baris data mengalah; strip hanya di layar
   tinggi.
3. **[fixed]** Workout yang terpilih di pra-ride tidak terlihat tanpa menggulir. Diperbaiki: tampil paling atas.
4. **[fixed]** Layar 320×569 dp dengan dua banner: sisa step dan nilai target terpotong. Diperbaiki: baris "Berikutnya" ikut
   mengalah.

## Code review (`/code-review medium`)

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

## Batasan yang diketahui

13. **[open]** Halaman data biasa (8 kolom) di layar 320×569 dp memotong nilainya saat ada banner. Terjadi juga tanpa workout,
    jadi bukan dari task ini; perlu task tersendiri.
