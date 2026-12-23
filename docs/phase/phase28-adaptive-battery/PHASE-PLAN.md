# Rencana Fase 28 — Baterai adaptif ride panjang

Status & checklist: [STATUS.md](STATUS.md) · Indeks: [../../MEMORY.md](../../MEMORY.md)

**Judul di roadmap:** Fase 28 — Baterai adaptif ride panjang

**Hasil/tujuan:** Turunkan sample rate GPS otomatis berdasar sisa baterai + estimasi sisa waktu ride, untuk ride sangat panjang/bikepacking — menggantikan toggle mode baterai kritis manual (Fase 1) dengan keputusan adaptif.
**Status:** 🟡 Berjalan. Rencana ditetapkan agent atas delegasi pemilik 2026-12-24 ([D-235–D-240](../../reports/decisions/phase28-adaptive-battery.md)).

**Catatan fase:** Harus dipastikan tidak mengurangi akurasi track ride wajar (trade-off presisi vs daya tahan baterai jelas ke pengguna, bukan diam-diam). Tidak menggantikan mode baterai kritis manual yang sudah ada (Fase 1) — ini lapisan otomatis tambahan, opt-in.

## Cara kerja
Pengendara memilih perkiraan lama ride (6, 10, 16, atau 24 jam) di Setelan. App mengukur laju baterai turun selama ride
itu. Bila baterai diperkirakan tidak cukup sampai selesai (dengan sisa 10%), jeda GPS naik satu tingkat: 1 → 3 → 5 detik (paling lama 3
detik saat mengikuti rute).
Bila cukup lagi atau HP diisi, jedanya kembali rapat. Setiap perubahan tampil di layar ride dan dicatat sebagai event.

## Daftar task
- [x] T28.0 Mesin: ukur laju baterai, tentukan jeda GPS, sesuaikan ambang yang bergantung pada fix tiap detik.
- [ ] T28.1 Setelan "Ride panjang" (default mati) + pemberitahuan dan indikator jeda GPS di layar ride.
- [ ] T28.2 Uji baterai nyata ride panjang (device fisik) untuk validasi hemat daya vs akurasi track.

## DoD
Ride panjang dengan mode aktif menunjukkan penurunan sample rate GPS bertahap sesuai baterai, pengguna diberi tahu di UI, dan daya tahan baterai terbukti lebih lama dibanding mode normal pada ride serupa.
