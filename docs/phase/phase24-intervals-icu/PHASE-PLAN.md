# Rencana Fase 24 — Integrasi intervals.icu

Status & checklist: [STATUS.md](STATUS.md) · Indeks: [../../MEMORY.md](../../MEMORY.md)

**Judul di roadmap:** Fase 24 — Integrasi intervals.icu

**Hasil/tujuan:** Upload otomatis FIT ride ke intervals.icu bila pengguna menghubungkan akun, memakai OAuth2 resmi — pola reusable dari Fase 5 (Strava).
**Status saat dokumen ini dibuat:** ⬜ Belum mulai (0/?)

**Catatan fase:** Komoot dicoret dari scope (tidak ada API resmi, hanya endpoint internal tak terdokumentasi — lihat keputusan diskusi 2026-12-22, dicatat di `reports/DECISIONS.md` saat fase dimulai). Endpoint & scope OAuth intervals.icu dikonfirmasi ulang terhadap dokumentasi resmi (`intervals.icu/features/open-api/`, Swagger di `intervals.icu/api/v1/docs/swagger-ui/`) sebelum implementasi, karena API masih berevolusi.

## Daftar task (draf awal, disempurnakan saat fase dimulai)
- [ ] T24.0 Baca dokumentasi API intervals.icu terbaru (scope OAuth, endpoint upload, rate limit); bandingkan dengan `04-INTEGRATIONS.md`.
- [ ] T24.1 Layar setup: hubungkan akun intervals.icu (OAuth2 Custom Tabs, pola sama T5.1/T5.2).
- [ ] T24.2 Upload FIT + polling status + antrian retry + penanganan duplikat (pola sama T5.3).
- [ ] T24.3 Disconnect + revoke token.

## DoD
Ride tersimpan otomatis ter-upload ke intervals.icu (bila terhubung); mode offline mengantrikan upload; disconnect mencabut akses token.
