---
phase: 21
nama: "Bantuan saat ride (alert makan/minum, ETA & sunset, pengingat lampu, tile mulai ride)"
status: selesai (5/5)
dibuat: 2026-12-21
---

# Fase 21 — Bantuan saat ride

## 1. Latar belakang
Dipilih pemilik 2026-12-21 dari bank ide berusaha kecil (D-182). Fitur sejenis ada di Garmin Edge (Eat/Drink alerts, sunset & lampu), Wahoo ELEMNT, Hammerhead Karoo (ETA), dan Strava (tile/shortcut mulai rekam).

## 2. Batasan
- Tanpa dependency baru, tanpa server, tanpa jaringan (sunset dihitung offline dari lokasi + tanggal).
- Memakai `VoiceAnnouncer` dan notifikasi rekaman yang sudah ada; update UI ≤ 1 Hz; logika di `:core` (UseCase, `Clock` diinjeksi).
- Semua alert opt-in di Setelan, default mati.
- Tidak ada GPS/wakelock tambahan di luar sesi rekaman.

## 3. Task
- [x] **T21.0** — Update mockup di `docs/design/RideComp.figcraft` (halaman baru "Fase 21", file tunggal desain, D-183) untuk semua layar baru fase ini: data field Sunset/ETA, setelan alert makan/minum & pengingat lampu, tampilan alert di layar ride, tile Quick Settings. Dikerjakan sebelum implementasi; task lain mengacu ke mockup ini. Dibuat di canvas live claude.ai (D-184), direview & disetujui pemilik 2026-12-22.
- [x] **T21.1** — Alert makan/minum: interval waktu dan/atau jarak yang bisa diatur, pengumuman suara + getar, reset saat pause/resume. Referensi: Garmin Eat/Drink alerts.
- [x] **T21.2** — ETA & jam sunset: kalkulator posisi matahari offline di `:core`, data field "Sunset" dan "ETA" (sisa jarak rute ÷ kecepatan rata-rata bergerak; hanya bila rute aktif). Referensi: Karoo, Garmin.
- [x] **T21.3** — Pengingat lampu: alert sekali per ride saat ≤ N menit sebelum sunset atau saat mulai ride setelah sunset. Depends on: T21.2.
- [x] **T21.4** — Tile Quick Settings "Mulai ride": `TileService` yang membuka layar ride lewat aksi yang sudah ada (pemilik pilih buka layar persiapan saja, bukan langsung mulai rekam). Komponen `exported=true` + `BIND_QUICK_SETTINGS_TILE`, RULE-EXCEPTION + entri threat model (D-187). Referensi: Strava.

## 4. Acceptance
Tiap alert bisa dinyalakan/dimatikan, tidak berbunyi berulang di luar interval, tidak crash saat rute/lokasi tidak ada; hitung sunset akurat ±2 menit vs tabel acuan (unit test); tile tampil dan berfungsi di Android 11 dan 15; `ktlintCheck detekt lint test koverVerify` lulus; uji rekaman di perangkat.
