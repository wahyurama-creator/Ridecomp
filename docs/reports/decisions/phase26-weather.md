# Keputusan — Fase 26 Cuaca

Indeks: [../DECISIONS.md](../DECISIONS.md) · Rencana: [../../phase/phase26-weather/PHASE-PLAN.md](../../phase/phase26-weather/PHASE-PLAN.md)

| # | Tanggal | Task | Keputusan | Alternatif | Alasan | Oleh |
|---|---|---|---|---|---|---|
| D-244 | 2026-12-24 | T26.0 | Penyedia cuaca: Open-Meteo. Mati secara bawaan. Yang dikirim hanya lokasi dibulatkan 0,01° (±1 km). | BMKG, MET Norway | Tanpa akun, kunci, dan library baru. Syaratnya app tetap tanpa iklan dan langganan. | pemilik |
| D-245 | 2026-12-24 | T26.1 | Ramalan diambil di layar pra-ride saat GPS siap, paling sering sekali per jam per lokasi. Selama ride tidak ada permintaan jaringan. | Diperbarui berkala selama ride | Hemat baterai, dan ride sering tanpa sinyal. | agent |
| D-246 | 2026-12-24 | T26.1 | "Mungkin hujan" berarti peluang ≥ 50% dan ≥ 0,3 mm dalam satu jam. | Peluang saja | Peluang tinggi untuk gerimis 0,1 mm tidak perlu diperingatkan. | agent |
| D-248 | 2026-12-24 | T26.2 | Ramalan boleh diperbarui selama ride, mengganti bagian itu dari D-245. Paling cepat 1 jam setelah pengambilan terakhir, dan hanya bila hasilnya masih berguna. Tanpa GPS tambahan, timer, atau wakelock: diperiksa memakai lokasi yang sudah direkam. Gagal = dicoba lagi paling cepat 15 menit kemudian. Berhenti bila baterai HP ≤ 20%, saat ride dijeda, dan setelah peringatan hujan tampil. | Hanya ramalan tempat start; setiap pindah 10 km | Long ride meninggalkan daerah ramalan. Pemilik meminta pembaruan dibatasi: tidak boros baterai, tidak cepat panas, tanpa memory leak. | pemilik (boleh saat ride, dibatasi); agent (angka) |
| D-249 | 2026-12-24 | T26.2 | Satu peringatan hujan per ride, untuk hujan dalam 60 menit yang sisanya ≥ 10 menit. Hanya muncul saat bersepeda. | Peringatan untuk setiap hujan baru | Satu banner cukup untuk memutuskan berteduh atau pulang, dan permintaan ramalan bisa berhenti setelahnya. | agent |
