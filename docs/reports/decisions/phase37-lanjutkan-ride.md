# Keputusan Fase 37 — Lanjutkan ride

| ID | Tanggal | Task | Keputusan | Alternatif | Alasan | Oleh |
|---|---|---|---|---|---|---|
| D-342 | 2026-12-31 | T37.1 | Ride yang sudah terkirim ke Strava tetap boleh dilanjutkan. Pengguna menghapus aktivitas lama di Strava sendiri, lalu mengirim ulang | Tidak boleh kalau sudah terkirim | Dengan upload otomatis, larangan itu membuat fitur ini hampir tidak pernah tersedia | pemilik |
| D-343 | 2026-12-31 | T37.1 | Hanya ride yang direkam di RideComp yang bisa dilanjutkan, paling lama 12 jam setelah disimpan | Termasuk ride hasil impor; batas waktu lain | Sekarang semua ride memang dibuat oleh perekam, jadi tidak perlu kolom baru. Kalau nanti ada impor ride, ride itu harus ditandai dan tidak ikut | pemilik |
| D-344 | 2026-12-31 | T37.1 | Di ringkasan, Lanjutkan ride ditaruh di bawah Simpan ride, lalu Buang (bertumpuk) | Lanjutkan dan Buang sejajar | Pilihan pemilik setelah melihat mockup. Tombol lebih lebar dan jauh dari Buang | pemilik |
| D-345 | 2026-12-31 | T37.1 | Kartu Strava setelah ride disimpan lagi membandingkan angka di Strava dengan angka di RideComp | Dua langkah tanpa angka | Pilihan pemilik setelah melihat mockup. Langsung terlihat kenapa harus dikirim ulang | pemilik |
| D-346 | 2026-12-31 | T37.2 | Ride dari ringkasan dipulihkan sebagai PAUSED lalu menjalankan RESUME, bukan langsung RECORDING | Pulihkan sebagai RECORDING (rencana awal) | SELESAI mencatat STOP dan pemulihan hanya mencatat GAP, jadi timer di file FIT tetap berhenti untuk sisa ride | agent, rencana disetujui pemilik |
