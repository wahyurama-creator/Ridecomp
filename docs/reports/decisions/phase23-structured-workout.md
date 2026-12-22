# Keputusan — Fase 23 (Workout terstruktur)

→ [`docs/phase/phase23-structured-workout/`](../../phase/phase23-structured-workout/)

Kembali ke indeks: [`../DECISIONS.md`](../DECISIONS.md).

| # | Tanggal | Task | Keputusan | Alternatif | Alasan | Oleh |
|---|---|---|---|---|---|---|
| D-191 | 2026-12-22 | T23.0 | Target step bebas: tanpa target, HR, power, kecepatan, atau cadence (rentang min–max, chip zona cepat). Target power hanya dari power meter; tanpa power meter indikator target disembunyikan, step tetap jalan. | Hanya HR; HR atau power | Pilihan pemilik (1C). | pemilik |
| D-192 | 2026-12-22 | T23.0 | Step berakhir berdasarkan waktu atau jarak (pilih per step). Mendukung blok "Ulangi N×". | Waktu saja | Pilihan pemilik (2B). | pemilik |
| D-193 | 2026-12-22 | T23.0 | Hari "interval" dari coach harian (Fase 16) menyarankan template workout di daftar workout. 3 template bawaan: 4×4 menit Z4 HR, Sweet spot 3×10 menit, Cadence drill 6×1 menit. | Workout manual saja | Pilihan pemilik (3B, 4 ya). | pemilik |
| D-194 | 2026-12-22 | T23.0 | Mockup 5 layar di canvas "RideComp — Alur Desain Aplikasi" baris "8 · Fase 23" (8.1–8.5), tema gelap saja. Saat workout aktif tombol LAP di layar ride diganti LEWATI STEP; status "di bawah target" pakai biru `#6EA8FF` (beda terang & hue dari oranye/hijau). Disetujui pemilik tanpa revisi. | Tetap LAP; merah untuk di bawah target | Biru/oranye lebih mudah dibedakan dari merah/hijau. | agent, disetujui pemilik |
| D-195 | 2026-12-22 | T23.1 | Model domain dulu, Room dipindah ke task berikutnya (opsi A). | Model + Room sekaligus | Pilihan pemilik; task kecil mudah di-review. | pemilik |
| D-196 | 2026-12-22 | T23.2 | T23.2 dipecah: T23.2a (Room `workouts` v14, migrasi 13→14, JSON step `org.json` + validasi, repository) dan T23.2b (UI daftar/editor/sheet). Urutan step diubah dengan drag (tahan & geser) seperti mockup, tanpa library baru. Tombol "Mulai ride dengan workout ini" disembunyikan sampai T23.3. | Satu task; panah naik/turun; tombol tampil tapi mati | Pilihan pemilik (1A, 2A, 3B); migrasi DB di-review terpisah. | pemilik |
| D-197 | 2026-12-22 | T23.2a | Step workout disimpan sebagai JSON berversi (`v:1`) di satu kolom `items_json`, bukan tabel `workout_steps`. Baris rusak/tidak valid dilewati saat baca (tidak pernah setengah jalan). `@Suppress("TooManyFunctions")` di `RideCompDatabase` (accessor DAO ke-20, kebutuhan Room) dan `@Suppress("ReturnCount")` di parser JSON (pola SEC-IN-03 yang sudah ada). | Tabel step ternormalisasi | Blok ulangi bersarang lebih sederhana di JSON; satu migrasi kecil. | agent, pola dari rencana yang disetujui |
