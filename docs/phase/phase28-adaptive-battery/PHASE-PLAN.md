# Rencana Fase 28 — Baterai adaptif ride panjang

Status & checklist: [STATUS.md](STATUS.md) · Indeks: [../../MEMORY.md](../../MEMORY.md)

**Judul di roadmap:** Fase 28 — Baterai adaptif ride panjang

**Hasil/tujuan:** Turunkan sample rate GPS otomatis berdasar sisa baterai + estimasi sisa waktu ride, untuk ride sangat panjang/bikepacking — menggantikan toggle mode baterai kritis manual (Fase 1) dengan keputusan adaptif.
**Status saat dokumen ini dibuat:** ⬜ Belum mulai (0/?)

**Catatan fase:** Harus dipastikan tidak mengurangi akurasi track ride wajar (trade-off presisi vs daya tahan baterai jelas ke pengguna, bukan diam-diam). Tidak menggantikan mode baterai kritis manual yang sudah ada (Fase 1) — ini lapisan otomatis tambahan, opt-in.

## Daftar task (draf awal, disempurnakan saat fase dimulai)
- [ ] T28.0 Algoritma penurunan sample rate GPS bertahap berdasar % baterai + laju konsumsi diukur dari ride berjalan.
- [ ] T28.1 Setelan opt-in "mode adaptif ride panjang" + indikator di layar ride saat sample rate diturunkan.
- [ ] T28.2 Uji baterai nyata ride panjang (device fisik) untuk validasi hemat daya vs akurasi track.

## DoD
Ride panjang dengan mode aktif menunjukkan penurunan sample rate GPS bertahap sesuai baterai, pengguna diberi tahu di UI, dan daya tahan baterai terbukti lebih lama dibanding mode normal pada ride serupa.
