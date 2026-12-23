---
Phase: phase24-intervals-icu
Status: done
Depends on: -
Related: ../../phase05-strava/T5.0-T5.4-strava/REPORT.md
---

# Feature Report — T24.0: Riset API intervals.icu

**Tanggal:** 2026-12-23
**Branch:** `feature/T24.0-riset-intervals-icu`
**Status:** Selesai; fase dibatalkan pemilik 2026-12-23 (D-219)

## 1. Ringkasan
Dokumentasi resmi intervals.icu dibaca dan dibandingkan dengan pola Strava (Fase 5). Hanya dokumen; tidak ada kode, dan belum ada satu pun panggilan API dengan akun sungguhan.

## 2. Temuan dan perbedaan dengan Strava
| Hal | Strava (Fase 5) | intervals.icu | Akibat untuk RideComp |
|---|---|---|---|
| Client secret | Wajib, disimpan di server token (D-82) | *Public client* + PKCE (S256) boleh menukar code tanpa secret | Server token tidak diperlukan |
| Otorisasi | `/oauth/mobile/authorize` | `https://intervals.icu/oauth/authorize` | Dibuka di browser dengan `ACTION_VIEW`, sama seperti Strava |
| Tukar code | Lewat server token | `POST https://intervals.icu/api/oauth/token`, code berlaku 2 menit | Langsung dari HP, dengan `code_verifier` |
| Redirect | Host `localhost` selalu boleh | URI persis harus didaftarkan | Daftarkan `ridecomp://localhost/intervals-auth`. Apakah skema khusus diterima baru terbukti saat pendaftaran |
| Token | Access 6 jam + refresh token | Contoh respons hanya berisi access token, tanpa refresh token dan masa berlaku | Tidak ada alur refresh. 401 berarti akun perlu dihubungkan ulang |
| Scope | `activity:write` | `ACTIVITY:WRITE` (termasuk hak baca) | Minta satu scope ini saja, dan periksa scope di respons token |
| Upload | `POST /uploads`, lalu polling | `POST /api/v1/athlete/0/activities`, multipart `file`; `name` dan `external_id` di query | Polling tidak diperlukan |
| Duplikat | Pesan error berisi id lama | Hash file: 201 = ada aktivitas baru, 200 = semua duplikat | 200 dianggap berhasil |
| Id aktivitas | Angka | Teks | Kolom id bertipe `TEXT` |
| Putuskan akun | Lewat server token | `DELETE /api/v1/disconnect-app` dengan Bearer | Langsung dari HP |
| Batas laju | Didokumentasikan | Angkanya tidak ditemukan; ketentuan mewajibkan patuh 429 dan `Retry-After` | Antrian berhenti pada 429 dan menunggu `Retry-After` |

FIT dari `ExportFitUseCase` tidak memuat waktu ekspor (`time_created` = awal ride, nomor seri dari UUID). Mengirim ulang ride yang tidak berubah seharusnya menghasilkan file yang sama, sehingga dikenali sebagai duplikat. Ini kesimpulan dari membaca kode; test-nya masuk T24.2.

## 3. Syarat dari ketentuan API (berlaku 31 Desember 2026)
- App untuk banyak pengguna wajib memakai OAuth, bukan API key pribadi pengguna.
- Harus ada pemberitahuan privasi dan kontak: `docs/releases/PRIVACY.md` perlu ditambah bagian intervals.icu.
- Nama dan logo boleh dipakai untuk menunjukkan integrasi, tanpa memberi kesan didukung resmi.
- Pendaftaran app harus disetujui dulu. Selama "Pending", alur OAuth tidak bisa dijalankan.

## 4. Risiko
- **Aktivitas ganda:** duplikat dikenali dari hash file. Bila ride yang sama juga masuk ke intervals.icu lewat Strava, ride itu mungkin muncul dua kali. Perlu diuji dengan akun sungguhan.
- **Persetujuan app:** lamanya tidak diketahui. T24.1 dan T24.2 bisa ditulis dan diuji dengan server tiruan, tetapi uji nyata menunggu persetujuan.

## 5. Dependency, resource, keamanan
Tidak ada dependency baru. Untuk implementasi: domain baru `intervals.icu` (HTTPS), satu intent-filter redirect baru, dan token di Keystore yang dikecualikan dari backup.

## 6. Pilihan yang belum diputuskan
Pendaftaran app gagal dengan "invalid URL". Pemeriksaan di halaman formulir menerima `ridecomp://localhost/intervals-auth`; penolakan oleh server belum dipastikan. Pilihan lain ada di [PHASE-PLAN §Pilihan](../PHASE-PLAN.md).

## 7. Sumber
- [OAuth intervals.icu](https://forum.intervals.icu/t/intervals-icu-oauth-support/2759) (diperbarui 2026-12-17)
- [Spesifikasi OpenAPI](https://intervals.icu/api/v1/docs)
- [Panduan integrasi](https://forum.intervals.icu/t/intervals-icu-api-integration-cookbook/80090)
- [Ketentuan API](https://www.intervals.icu/api-terms/)
