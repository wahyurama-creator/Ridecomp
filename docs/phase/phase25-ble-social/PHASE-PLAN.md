# Rencana Fase 25 — BLE sosial

Status & checklist: [STATUS.md](STATUS.md) · Indeks: [../../MEMORY.md](../../MEMORY.md)

**Judul di roadmap:** Fase 25 — BLE sosial

**Hasil/tujuan:** Mode grup/ride bareng via BLE lokal (share posisi/kecepatan antar HP RideComp terdekat tanpa internet) + radar belakang BLE (deteksi kendaraan dari belakang via sensor radar BLE pihak ketiga, pola sama sensor HR/power yang sudah ada).
**Status saat dokumen ini dibuat:** ⬜ Belum mulai (0/?)

**Catatan fase:** Dua fitur digabung karena sama-sama berbasis BLE proximity/broadcast, meski use case beda (sosial vs keselamatan). Riset awal wajib: kapabilitas BLE broadcast/advertising Android untuk mode grup (bukan GATT biasa — perlu evaluasi apakah perlu dependency baru), dan protokol radar belakang yang umum dipakai (mis. Garmin Varia menggunakan profil BLE custom — cek dukungan device yang realistis untuk harga HP low-end pengguna).

## Daftar task (draf awal, disempurnakan saat fase dimulai)
- [ ] T25.0 Riset BLE advertising/broadcast Android (API level minimum, battery impact) untuk mode grup; riset protokol radar belakang BLE yang ada di pasar.
- [ ] T25.1 Mode grup: broadcast posisi/kecepatan sendiri + terima dari HP RideComp lain terdekat, tampil di layar ride.
- [ ] T25.2 Radar belakang: scan & pairing sensor radar BLE, alert kendaraan mendekat di layar ride.
- [ ] T25.3 Pengaturan di Setelan (aktif/nonaktif per fitur, pairing sensor radar).

## DoD
(Disempurnakan setelah T25.0 — DoD bergantung hasil riset kelayakan teknis BLE broadcast & ketersediaan sensor radar.)
