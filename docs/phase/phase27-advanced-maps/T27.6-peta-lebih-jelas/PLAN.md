---
Phase: phase27-advanced-maps
Status: in-progress
Depends on: T27.4
Related: D-64, D-90, D-259
---

# Rencana — T27.6: Jalan kecil dan bangunan di peta lebih jelas

Permintaan pemilik 2026-12-24, gaya "usulan" di gambar sudah disetujui.

![Sekarang dan usulan, tema gelap dan terang](perbandingan.png)

Data peta © OpenStreetMap contributors, OpenMapTiles, OpenFreeMap. Lokasi contoh: pusat kota Yogyakarta, zoom 15.

## Masalah
Data gang dan bangunan ada di peta, tetapi warnanya hampir sama dengan latar dan jalan kecil selalu 2 px di semua zoom.

## Perubahan
| Bagian | Gelap | Terang |
|---|---|---|
| Tanah | tetap `#0E0E10` | `#ECECEC` |
| Bangunan / garis tepi | `#26262E` / `#3A3A45` | `#D3CFC8` / `#B5B0A8` |
| Jalan kecil / garis tepi | `#6A6A76` / tanpa | `#FFFFFF` / `#A8A8A8` |
| Jalan besar / garis tepi | `#A0A0AC` / tanpa | `#FFD98A` / `#C79A3A` |

- Lebar mengikuti zoom (13 / 16 / 18): jalan kecil 1 / 5 / 12 px, jalan besar 2,5 / 9 / 20 px.
- Berlaku untuk peta online dan offline di semua layar peta, lewat `OfflineMapStyle` dan `MapColors`.
- Paket peta tidak perlu diunduh ulang.

## Yang harus dicek
- [x] Rute, garis ride, jejak semua ride, dan garis warna kecepatan tetap menonjol, terutama di atas jalan kuning.
- [x] Bangunan 3D di peta detail tetap terbaca.
- [ ] Gambar peta di Riwayat dan kartu bagikan.
- [ ] Kelancaran di HP lemah: garis tepi menambah lapisan gambar. Emulator lancar, HP fisik belum.
- [x] Zoom jauh (5–12) tidak penuh garis.
