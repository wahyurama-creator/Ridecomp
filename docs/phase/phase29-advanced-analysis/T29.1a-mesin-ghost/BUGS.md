# Bugs — T29.1a: Mesin ghost

1. **[fixed]** Setelah app mati lalu pulih, pengendara tampak lebih cepat: jarak selama app mati terhitung, waktunya tidak.
   Diperbaiki: selisih terakhir dipertahankan (D-227) + test.
2. **[fixed]** App mati sebelum akhir rute dan pulih sesudahnya: status tertahan di `RACING`. Diperbaiki + test.
3. **[wontfix]** Paling banyak 5 detik rekaman terakhir hilang saat app mati (interval simpan), jadi selisih sesudahnya bisa
   meleset sekitar 1–2 detik.
4. **[wontfix]** Ride lama yang pernah terputus lebih dari 5 detik (app mati atau HP macet) menjadi ghost yang sedikit lebih
   cepat, karena waktu putusnya tidak tercatat.

## `/code-review medium` ronde 1 (atas commit `6a6d131`)

5. **[fixed]** Rute loop: tiba di titik mulai lewat ujung rute langsung mengakhiri balapan. Diperbaiki + test.
6. **[fixed]** Rute loop: ride yang tiba lewat ujung rute menjadi ghost yang hanya berisi ratusan meter terakhir. Diperbaiki:
   lintasan terpanjang yang dipakai + test.
7. **[fixed]** Setelah pulih, mundur sedikit menghapus waktu yang sudah berjalan. Diperbaiki + test.
8. **[fixed]** Setelah pulih di luar rute, waktu sampai kembali ke rute tidak dihitung. Diperbaiki + test.
9. **[fixed]** Ride yang meninggalkan rute bisa menjadi ghost bila jaraknya cukup. Diperbaiki: yang dihitung bagian rute yang
   dilewati (D-228) + test.
10. **[fixed]** "Tercepat" ikut menghitung perjalanan ke titik mulai. Diperbaiki (D-228) + test.
11. **[fixed]** Memakai bagian akhir rute untuk menuju titik mulai membuat selisih melenceng jauh. Diperbaiki + test (bersama
    no. 5).
