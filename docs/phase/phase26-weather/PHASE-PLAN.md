# Rencana Fase 26 — Cuaca

Status & checklist: [STATUS.md](STATUS.md) · Indeks: [../../MEMORY.md](../../MEMORY.md)

**Judul di roadmap:** Fase 26 — Cuaca

**Hasil/tujuan:** Weather-aware alert (prakiraan di-cache saat ada koneksi, warning berbasis lokasi tanpa streaming live) + saran penyesuaian rencana latihan Fase 16 (coach) berdasar kondisi cuaca ride terakhir.
**Status saat dokumen ini dibuat:** ⬜ Belum mulai (0/?)

**Catatan fase:** Memerlukan sumber data cuaca eksternal — **dependency/API baru**, wajib evaluasi SUP-07 + persetujuan pemilik (DEP-02) sebelum implementasi (pilih provider: mis. Open-Meteo yang gratis tanpa API key vs OpenWeatherMap). HTTPS saja (SEC-NET-*); data cuaca bukan data pribadi sensitif tapi tetap tidak memuat lokasi presisi di log (DATA-06).

## Daftar task (draf awal, disempurnakan saat fase dimulai)
- [x] T26.0 Evaluasi & pilih provider data cuaca (tabel SUP-07) → persetujuan pemilik.
- [x] T26.1 Cache prakiraan cuaca saat ada koneksi (sebelum ride dimulai), fallback tanpa alert bila tidak ada cache.
- [x] T26.2 Alert cuaca saat ride (mis. hujan diperkirakan, perubahan signifikan) di layar ride, berbagi slot banner dengan alert lain (pola `LightReminderGate` T21.3). Ramalan diperbarui saat ride dengan batas D-248; ukur jumlah permintaan, memori, dan CPU pada ride panjang di emulator.
- [x] T26.3 Saran di Latihan berdasar ramalan hujan (D-251; semula "cuaca ride terakhir", yang tidak disimpan app). Mockup disetujui pemilik 2026-12-24: [Saran cuaca di Latihan](https://claude.ai/artifact/RVbG9ULyG4AkUS7gasiWxs).

## DoD
(Disempurnakan setelah T26.0 — bergantung provider yang dipilih.)
