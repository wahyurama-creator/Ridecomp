# Rencana Fase 23 — Workout terstruktur

Status & checklist: [STATUS.md](STATUS.md) · Indeks: [../../MEMORY.md](../../MEMORY.md)

**Judul di roadmap:** Fase 23 — Workout terstruktur

**Hasil/tujuan:** Rencana interval langkah demi langkah dalam satu ride (pemanasan → interval → pendinginan), dengan panduan live di layar ride saat rekaman.
**Status saat dokumen ini dibuat:** ⬜ Belum mulai (0/?)

**Catatan fase:** Kerangka awal, ditulis sebelum task detail dipecah. Rencana task sebenarnya (per `10-FEATURE-CHECKLIST.md` tahap ①) dibuat saat fase ini dimulai, termasuk desain UI (tahap ①b) untuk panduan step di layar ride.

## Daftar task (draf awal, disempurnakan saat fase dimulai)
- [ ] T23.0 Mockup UI: editor workout (langkah2 struktur) + tampilan panduan live di layar ride.
- [ ] T23.1 Model data workout terstruktur (`:core`): daftar step (durasi/jarak, target zona), tanpa dependency baru.
- [ ] T23.2 Editor workout di `:feature-training` (buat/edit/hapus workout tersimpan).
- [ ] T23.3 Eksekusi live saat rekaman ride: deteksi transisi antar step, alert step berikutnya, progress step di layar ride.
- [ ] T23.4 Ringkasan hasil workout vs rencana setelah ride selesai.

## DoD
Ride yang direkam dengan workout terstruktur menunjukkan step aktif, sisa waktu/jarak step, dan transisi otomatis ke step berikutnya; ringkasan post-ride membandingkan rencana vs aktual per step.
