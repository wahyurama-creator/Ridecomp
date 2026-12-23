# Rencana Fase 23 — Workout terstruktur

Status & checklist: [STATUS.md](STATUS.md) · Indeks: [../../MEMORY.md](../../MEMORY.md)

**Judul di roadmap:** Fase 23 — Workout terstruktur

**Hasil/tujuan:** Rencana interval langkah demi langkah dalam satu ride (pemanasan → interval → pendinginan), dengan panduan live di layar ride saat rekaman.
**Status saat dokumen ini dibuat:** 🟡 Berjalan (6/7)

**Catatan fase:** Kerangka awal, ditulis sebelum task detail dipecah. Rencana task sebenarnya (per `10-FEATURE-CHECKLIST.md` tahap ①) dibuat saat fase ini dimulai, termasuk desain UI (tahap ①b) untuk panduan step di layar ride.

## Daftar task (draf awal, disempurnakan saat fase dimulai)
- [x] T23.0 Mockup UI: 5 layar di canvas live "RideComp — Alur Desain Aplikasi" baris "8 · Fase 23" (daftar + template, editor, sheet edit step, panduan live di layar ride, hasil vs rencana). Keputusan D-191–D-194. Disetujui pemilik tanpa revisi 2026-12-22.
- [x] T23.1 Model data workout terstruktur (`:core`): daftar step (durasi/jarak, target zona), tanpa dependency baru.
- [x] T23.2a Room: tabel `workouts` (step sebagai JSON berversi, divalidasi saat baca), migrasi v13→v14, `WorkoutRepositoryImpl` (D-196–D-199). Diterima pemilik, merge ke `main` 2026-12-22.
- [x] T23.2b Editor workout di `:feature-training`: daftar + template + kartu saran coach (tombol "Mulai ride" disembunyikan sampai T23.3), editor dengan drag-reorder tanpa library, sheet edit step.
- [x] T23.3a Mesin workout live (`:core`, `:data`, `:platform`): satu step = satu lap, transisi otomatis, peringatan 10 detik, lewati step, pulih setelah crash, migrasi v14→v15 (D-207–D-211).
- [x] T23.3b UI panduan live (mockup 8.4): halaman workout di layar ride, LEWATI STEP, tombol "Mulai ride dengan workout ini", workout terpilih di layar pra-ride.
- [ ] T23.4 Ringkasan hasil workout vs rencana setelah ride selesai.

## DoD
Ride yang direkam dengan workout terstruktur menunjukkan step aktif, sisa waktu/jarak step, dan transisi otomatis ke step berikutnya; ringkasan post-ride membandingkan rencana vs aktual per step.
