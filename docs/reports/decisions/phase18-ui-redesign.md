# Keputusan — Fase 18 — Redesign UI (Riwayat, Latihan, Rute, Setelan)

→ [`docs/phase/phase18-ui-redesign/`](../../phase/phase18-ui-redesign/)

Kembali ke indeks: [`../DECISIONS.md`](../DECISIONS.md).

| # | Tanggal | Task | Keputusan | Alternatif | Alasan | Oleh |
|---|---|---|---|---|---|---|
| D-175 | 2026-12-11 | Fase: phase18-ui-redesign, Task: T18.2 (lanjutan) | Kartu Rute (`:feature-routes`) dan Riwayat (`:feature-history`) menampilkan peta tile beneran (`MapLibre` via `rememberRouteSnapshot`, bitmap statis off-screen, bukan `MapView` interaktif) per kartu di list, menggantikan `TrackSketch` ringan yang sebelumnya dipasang di Riwayat dan placeholder kosong di Rute. **RULE-EXCEPTION** terhadap `T18.3 PLAN.md §2.1`/komentar kode asli `RoutesScreen.kt` yang eksplisit bilang peta tile per kartu "costly on battery/data — out of scope". | `TrackSketch` (garis ringan tanpa tile, konsisten & aman performa, direkomendasikan agent); `RouteMap` interaktif per kartu (ditolak — terlalu berat, satu instance MapLibre live per baris) | Pemilik ditanya eksplisit (opsi ringan vs berat beserta risikonya) dan **memilih peta tile beneran** meski sudah diberi tahu risiko lag di list yang discroll di HP low-end. `rememberRouteSnapshot` sudah ada sejak Fase 11 (share card) dan didesain membatalkan render saat kartu keluar komposisi, jadi risikonya sebagian dimitigasi, tapi belum diukur dengan profiler (lihat REPORT T18.2 §16.3/§16.4) — keputusan murni milik pemilik, bukan rekomendasi agent. | pemilik |

