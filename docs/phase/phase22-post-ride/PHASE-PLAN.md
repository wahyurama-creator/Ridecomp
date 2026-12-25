---
phase: 22
nama: "Setelah ride (ride jadi rute, garasi sepeda, rekap tahunan, tantangan lokal)"
status: selesai (5/5)
dibuat: 2026-12-21
---

# Fase 22 — Setelah ride

## 1. Latar belakang
Dipilih pemilik 2026-12-21 dari bank ide berusaha kecil (D-182). Referensi: Strava (Routes from activity, Gear, Year in Sport, Challenges), Garmin Connect (Courses, Badges), ProBikeGarage (servis komponen).

## 2. Batasan
- Tanpa dependency baru, tanpa server; semua data lokal.
- Migrasi DB wajib `Migration` eksplisit + test migrasi; dilarang `fallbackToDestructiveMigration`.
  v11→v12 sudah dipakai T22.1 (`routes.source_ride_id`, D-189); T22.2 memakai migrasi berikutnya (v12→v13).
- Rekap & tantangan memakai komponen yang sudah ada (`StatGrid`, `Badge`, share card).

## 3. Task
- [x] **T22.0** — Mockup 4 layar (aksi "Jadikan rute", garasi sepeda & komponen, rekap tahunan + share card, tantangan & badge) dibuat di canvas live claude.ai "RideComp — Alur Desain Aplikasi" (halaman "7 · Fase 22 — Setelah ride"), lanjutan pola D-184 (D-188). File lokal `docs/design/RideComp.figcraft` tetap tidak diperbarui. Disetujui pemilik tanpa revisi 2026-12-22.
- [x] **T22.1** — Simpan ride jadi rute: aksi "Jadikan rute" di detail Riwayat, track disederhanakan lalu disimpan sebagai rute (muncul di tab Rute). Migrasi DB **v11→v12** (`routes.source_ride_id`, D-189); tap ulang pada ride yang sama mengganti rute lama (bukan duplikat). Diuji di perangkat fisik (RMX3830), diterima pemilik 2026-12-22.
- [x] **T22.2** — Garasi sepeda + pengingat servis: daftar komponen per sepeda (rantai, ban, kampas rem, dll.) dengan batas km; km dijumlah dari ride; notifikasi lokal saat lewat batas; tombol "sudah diganti" reset. Migrasi DB v12→v13. Referensi: Strava Gear, ProBikeGarage. Diterima pemilik 2026-12-22.
- [x] **T22.3** — Rekap tahunan "Year in Ride": total jarak/waktu/elevasi, bulan terbaik (jarak terjauh), ride terpanjang, jumlah PR tahun itu; rentang tahun kalender (zona lokal); bisa dibagikan sebagai PNG lewat share sheet Android (dibangun sendiri di `:feature-history`, tanpa bergantung ke `:feature-training`, ARCH-02). Tanpa migrasi DB (query baca saja). Diterima pemilik 2026-12-22.
- [x] **T22.4** — Tantangan & badge lokal: target bulanan tetap (jarak 100 km, tanjakan 1000 m, 8 ride)
  dengan progress bar dan badge "Tercapai", dihitung dari total bulan berjalan yang sudah ada (tanpa migrasi
  DB, tanpa tabel baru, tanpa histori badge bulan lalu — keputusan efisiensi 2026-12-22). Referensi: Strava
  Challenges, Garmin Badges. Diuji di perangkat fisik (RMX3830), diterima pemilik 2026-12-22.
- [x] **T22.5** — Redesign halaman Year in Ride (di luar breakdown awal, 2026-12-24)

## 4. Acceptance
Rute hasil T22.1 bisa dinavigasi; migrasi v11→v12 lulus test tanpa kehilangan data; pengingat servis muncul tepat sekali per ambang; rekap & badge benar untuk data uji; `ktlintCheck detekt lint test koverVerify` lulus; uji di perangkat.
