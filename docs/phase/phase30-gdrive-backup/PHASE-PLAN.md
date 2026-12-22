# Rencana Fase 30 — Backup otomatis Google Drive

Status & checklist: [STATUS.md](STATUS.md) · Indeks: [../../MEMORY.md](../../MEMORY.md)

**Judul di roadmap:** Fase 30 — Backup otomatis Google Drive

**Hasil/tujuan:** Backup terenkripsi (pola sama Fase 2) otomatis terjadwal ke Google Drive pengguna sendiri — pelengkap backup ke file manual yang sudah ada.
**Status saat dokumen ini dibuat:** ⬜ Belum mulai (0/?)

**Catatan fase:** Dependency baru (Google Drive API / Credential Manager untuk sign-in) wajib evaluasi SUP-07 + persetujuan pemilik (DEP-02). File tetap dienkripsi sebelum diunggah (pola sama backup lokal Fase 2) — Google Drive hanya jadi lokasi penyimpanan, bukan penerima data mentah.

## Daftar task (draf awal, disempurnakan saat fase dimulai)
- [ ] T30.0 Evaluasi dependency Google Drive API/Sign-In (tabel SUP-07) → persetujuan pemilik.
- [ ] T30.1 Hubungkan akun Google Drive pengguna (OAuth/Credential Manager).
- [ ] T30.2 Jadwalkan backup terenkripsi otomatis ke folder app-specific Drive pengguna (pola enkripsi sama Fase 2).
- [ ] T30.3 Restore dari backup Google Drive.

## DoD
Backup terenkripsi berjalan otomatis terjadwal ke Google Drive pengguna sendiri; restore dari backup tersebut berhasil memulihkan data ride.
