# Keputusan — Fase 21 (Bantuan saat ride) & Fase 22 (Setelah ride)

→ [`docs/phase/phase21-ride-assist/`](../../phase/phase21-ride-assist/) · [`docs/phase/phase22-post-ride/`](../../phase/phase22-post-ride/)

Kembali ke indeks: [`../DECISIONS.md`](../DECISIONS.md).

| # | Tanggal | Task | Keputusan | Alternatif | Alasan | Oleh |
|---|---|---|---|---|---|---|
| D-182 | 2026-12-21 | Fase: phase21-ride-assist, phase22-post-ride | Delapan ide berusaha kecil dari bank ide dibagi per kategori: Fase 21 (saat ride: alert makan/minum, ETA & sunset, pengingat lampu, tile Quick Settings) dan Fase 22 (setelah ride: ride jadi rute, garasi sepeda, rekap tahunan, tantangan lokal). Ide yang sudah ada di kode (incident, back-to-start, live segment, CTL/ATL, FTP, widget, dll.) dikeluarkan. | Satu fase besar; DEM offline (D-148) lebih dulu | Pemilik minta fitur tanpa usaha besar, task dibagi per kategori; semua tanpa dependency/server baru. | pemilik |
| D-183 | 2026-12-21 | Fase: phase21-ride-assist, phase22-post-ride (T21.0, T22.0) | Desain disatukan di satu file `docs/design/RideComp.figcraft`: `RideComp.figcraft` lama (kosong) dihapus, `RideComp-Fase18-Mockups.figcraft` di-rename jadi `RideComp.figcraft` tanpa perubahan isi. Update desain berikutnya langsung ke file ini, satu halaman per fase. | File mockup terpisah per fase | Permintaan pemilik; satu sumber desain. | pemilik |
