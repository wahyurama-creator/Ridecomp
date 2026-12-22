# Rencana Fase 27 — Peta lanjutan

Status & checklist: [STATUS.md](STATUS.md) · Indeks: [../../MEMORY.md](../../MEMORY.md)

**Judul di roadmap:** Fase 27 — Peta lanjutan

**Hasil/tujuan:** Reroute otomatis saat off-route (hitung ulang jalur balik pakai graph OSM offline yang sudah ada untuk peta) + heatmap pribadi (overlay semua ride di peta, murni data tersimpan sendiri) + koreksi tanjakan dengan peta ketinggian (DEM) offline per provinsi (D-148).
**Status saat dokumen ini dibuat:** ⬜ Belum mulai (0/?)

**Catatan fase:** Tiga fitur peta lanjutan digabung satu fase karena sama-sama membangun di atas infrastruktur peta offline yang sudah ada (Fase 3, Fase 11). Koreksi tanjakan DEM (D-148) perlu rencana tersendiri untuk sumber data DEM per provinsi (ukuran file offline, lisensi data) — evaluasi dependency/data baru wajib persetujuan pemilik (DEP-02) sebelum diunduh/dipakai.

## Daftar task (draf awal, disempurnakan saat fase dimulai)
- [ ] T27.0 Reroute otomatis: hitung ulang jalur balik ke rute dari posisi off-route memakai graph OSM offline.
- [ ] T27.1 Heatmap pribadi: agregasi track semua ride tersimpan, render overlay di peta (perhatian anggaran performa HP low-end — lihat batasan performa di `../../../CLAUDE.md`).
- [ ] T27.2 Evaluasi sumber data DEM offline per provinsi (ukuran, lisensi, format) → persetujuan pemilik.
- [ ] T27.3 Koreksi perhitungan tanjakan memakai DEM (D-148).

## DoD
(Disempurnakan per sub-fitur saat masing-masing dimulai.)
