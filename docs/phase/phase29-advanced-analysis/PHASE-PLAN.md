# Rencana Fase 29 — Analisis lanjutan

Status & checklist: [STATUS.md](STATUS.md) · Indeks: [../../MEMORY.md](../../MEMORY.md)

**Judul di roadmap:** Fase 29 — Analisis lanjutan

**Hasil/tujuan:** Ghost/virtual partner (lawan ride terbaik sendiri di rute/segmen, live di layar ride) + bandingkan dua ride berdampingan per segmen (beda dari "usaha terbaik" Fase 4 yang membandingkan semua histori sekaligus).
**Status:** ✅ Selesai (5/5), Phase Gate belum. Rencana disetujui pemilik 2026-12-23 ([D-220–D-234](../../reports/decisions/phase29-advanced-analysis.md)).

**Catatan fase:** Dibangun di atas data usaha terbaik & segmen pribadi yang sudah ada (Fase 4, Fase 11) — tanpa dependency baru diharapkan.

**Yang sudah ada:** `LiveSegmentTracker` sudah menampilkan selisih terhadap rekor di segmen pribadi, dengan anggapan laju rekor rata. Ghost di fase ini untuk satu rute penuh.

## Daftar task
- [x] T29.0 Mockup UI: pilih ghost di layar pra-ride, selisih waktu di layar ride, layar bandingkan 2 ride. Canvas baru: [RideComp Fase 29](https://claude.ai/artifact/A5ehsWXQG4uNqYkrZukGHv) (9.1–9.10), karena canvas lama tidak bisa dibuka dari akun yang dipakai agent.
- [x] T29.1a Mesin ghost di `:core` dan ride acuan di Room (v15→v16), pulih setelah crash.
- [x] T29.1b UI ghost di layar pra-ride (hanya bila rute punya riwayat, D-225), layar ride, dan halaman peta (D-224).
- [x] T29.2 Bandingkan dua ride dari detail ride: per km dan segmen pribadi yang sama.
- [x] T29.3 Selisih live di segmen memakai laju rekor yang sebenarnya.

## DoD
Saat ride di rute yang punya histori, pengguna bisa pilih ride acuan sebagai ghost dan melihat lead/lag real-time; terpisah, pengguna bisa pilih 2 ride untuk dibandingkan per segmen di layar analisis.
