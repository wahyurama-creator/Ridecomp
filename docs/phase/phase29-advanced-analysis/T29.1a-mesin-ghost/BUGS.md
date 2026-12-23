# Bugs — T29.1a: Mesin ghost

1. **[fixed]** Setelah app mati lalu pulih, pengendara tampak lebih cepat: jarak selama app mati terhitung, waktunya tidak.
   Diperbaiki: selisih terakhir dipertahankan (D-227) + test.
2. **[fixed]** App mati sebelum akhir rute dan pulih sesudahnya: status tertahan di `RACING`. Diperbaiki + test.
3. **[wontfix]** Paling banyak 5 detik rekaman terakhir hilang saat app mati (interval simpan), jadi selisih sesudahnya bisa
   meleset sekitar 1–2 detik.
4. **[wontfix]** Ride lama yang pernah terputus lebih dari 5 detik (app mati atau HP macet) menjadi ghost yang sedikit lebih
   cepat, karena waktu putusnya tidak tercatat.
