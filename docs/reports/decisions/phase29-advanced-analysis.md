# Keputusan — Fase 29 (Analisis lanjutan)

→ [`docs/phase/phase29-advanced-analysis/`](../../phase/phase29-advanced-analysis/)

Kembali ke indeks: [`../DECISIONS.md`](../DECISIONS.md).

| # | Tanggal | Task | Keputusan | Alternatif | Alasan | Oleh |
|---|---|---|---|---|---|---|
| D-220 | 2026-12-23 | Fase 29 | Ghost hanya dari ride yang direkam dengan rute tersimpan yang sama; default yang tercepat, bisa diganti (1A). | Ride mana saja | Mencocokkan rekaman GPS mentah lebih rawan salah. Rekomendasi agent, disetujui pemilik. | pemilik |
| D-221 | 2026-12-23 | Fase 29 | Waktu berhenti tidak dihitung, untuk ride ini maupun ghost (2A). | Waktu total | Sama dengan hasil workout (D-217). | pemilik |
| D-222 | 2026-12-23 | Fase 29 | Perbandingan dua ride dibagi per km, ditambah segmen pribadi yang dilewati keduanya (3A). | Segmen pribadi saja | Tetap berguna tanpa segmen. | pemilik |
| D-223 | 2026-12-23 | Fase 29 | T29.3 dikerjakan di fase ini, paling akhir: selisih live di segmen memakai laju rekor yang sebenarnya, bukan rata-rata (4A). | Dilewati | Selisih sekarang bisa menyesatkan di segmen yang menanjak. | pemilik |
