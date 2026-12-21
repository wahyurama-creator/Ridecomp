---
phase: 22
nama: "Setelah ride (ride jadi rute, garasi sepeda, rekap tahunan, tantangan lokal)"
status: belum mulai
dibuat: 2026-12-21
---

# Fase 22 — Setelah ride

## 1. Latar belakang
Dipilih pemilik 2026-12-21 dari bank ide berusaha kecil (D-182). Referensi: Strava (Routes from activity, Gear, Year in Sport, Challenges), Garmin Connect (Courses, Badges), ProBikeGarage (servis komponen).

## 2. Batasan
- Tanpa dependency baru, tanpa server; semua data lokal.
- Migrasi DB v11 → v12 (T22.2) wajib `Migration` eksplisit + test migrasi; dilarang `fallbackToDestructiveMigration`.
- Rekap & tantangan memakai komponen yang sudah ada (`StatGrid`, `Badge`, share card).

## 3. Task
- [ ] **T22.0** — Update mockup di `docs/design/RideComp.figcraft` (halaman baru "Fase 22", file tunggal desain, D-183) untuk semua layar baru fase ini: aksi "Jadikan rute", layar garasi sepeda & komponen, rekap tahunan + share card, tantangan & badge. Dikerjakan sebelum implementasi; task lain mengacu ke mockup ini.
- [ ] **T22.1** — Simpan ride jadi rute: aksi "Jadikan rute" di detail Riwayat, track disederhanakan lalu disimpan sebagai rute (muncul di tab Rute). Referensi: Strava, Garmin Courses.
- [ ] **T22.2** — Garasi sepeda + pengingat servis: daftar komponen per sepeda (rantai, ban, kampas rem, dll.) dengan batas km; km dijumlah dari ride; notifikasi lokal saat lewat batas; tombol "sudah diganti" reset. Migrasi DB v12. Referensi: Strava Gear, ProBikeGarage.
- [ ] **T22.3** — Rekap tahunan "Year in Ride": total jarak/waktu/elevasi, bulan terbaik, ride terpanjang, PR; bisa dibagikan lewat share card. Referensi: Strava Year in Sport.
- [ ] **T22.4** — Tantangan & badge lokal: target bulanan (jarak, elevasi, jumlah ride) dengan progress dan badge saat tercapai. Referensi: Strava Challenges, Garmin Badges.

## 4. Acceptance
Rute hasil T22.1 bisa dinavigasi; migrasi v11→v12 lulus test tanpa kehilangan data; pengingat servis muncul tepat sekali per ambang; rekap & badge benar untuk data uji; `ktlintCheck detekt lint test koverVerify` lulus; uji di perangkat.
