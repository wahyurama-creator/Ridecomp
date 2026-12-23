# Rencana Fase 24 — Integrasi intervals.icu

Status & checklist: [STATUS.md](STATUS.md) · Indeks: [../../MEMORY.md](../../MEMORY.md)

**Judul di roadmap:** Fase 24 — Integrasi intervals.icu

**Hasil/tujuan:** Upload otomatis FIT ride ke intervals.icu bila pengguna menghubungkan akun, memakai OAuth2 resmi — pola reusable dari Fase 5 (Strava).
**Status:** ❌ Dibatalkan pemilik 2026-12-23 ([D-219](../../reports/decisions/phase24-intervals-icu.md)). Rencana di bawah hanya arsip.

**Catatan fase:** Komoot dicoret dari scope (tidak ada API resmi, hanya endpoint internal tak terdokumentasi — lihat keputusan diskusi 2026-12-22, dicatat di `reports/DECISIONS.md` saat fase dimulai). Endpoint & scope OAuth intervals.icu dikonfirmasi ulang terhadap dokumentasi resmi (`intervals.icu/features/open-api/`, Swagger di `intervals.icu/api/v1/docs/swagger-ui/`) sebelum implementasi, karena API masih berevolusi.

## Daftar task (disempurnakan di T24.0; arsip, dibatalkan)
- [x] T24.0 Riset API: OAuth, upload, ketentuan. [Report](T24.0-riset-api/REPORT.md)
- [ ] T24.1a Mockup UI: layar intervals.icu (belum terhubung, terhubung, gagal), baris upload di detail ride, baris di Setelan.
- [ ] T24.1b Hubungkan akun: OAuth + PKCE + `state`, redirect dicocokkan persis, token di Keystore.
- [ ] T24.2 Upload FIT + antrian retry + duplikat + `Retry-After` (Room v15→v16, tabel baru). Tanpa polling.
- [ ] T24.3 Putuskan akun + cabut token; pembaruan `PRIVACY.md` dan threat model.

## Pilihan (tidak diputuskan, fase dibatalkan)
1. **Cara login.** 1A (disarankan): *public client* + PKCE langsung dari HP, tanpa server. 1B: lewat server token seperti Strava; lebih banyak yang harus dirawat tanpa manfaat yang jelas.
2. **Data upload.** 2A (disarankan): tabel baru `intervals_uploads`, kode Strava yang sudah teruji tidak diubah; bagian HTTP dan enkripsi yang sama dijadikan helper bersama. 2B: satu tabel umum untuk semua layanan; lebih rapi, tetapi data upload Strava harus dimigrasi.
3. **Upload otomatis.** 3A (disarankan): mati secara default seperti Strava, dengan catatan soal kemungkinan aktivitas ganda bila Strava juga tersambung ke intervals.icu. 3B: langsung menyala setelah akun terhubung.

## Yang harus dilakukan pemilik (bila dibuka lagi)
Daftarkan app di `https://intervals.icu/oauth/apply`, tandai sebagai *public client*, aktifkan "Require PKCE", dan daftarkan redirect `ridecomp://localhost/intervals-auth`. OAuth baru bisa diuji setelah app disetujui.

## DoD
Ride tersimpan otomatis ter-upload ke intervals.icu (bila terhubung); mode offline mengantrikan upload; disconnect mencabut akses token.
