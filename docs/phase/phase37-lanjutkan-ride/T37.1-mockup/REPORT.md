---
Phase: phase37-lanjutkan-ride
Status: done
Depends on: -
Related: T37.2 (lanjutkan dari ringkasan), T37.3 (lanjutkan ride tersimpan), T37.4 (Strava)
---

# Feature Report — T37.1: Mockup lanjutkan ride

**Tanggal:** 2026-12-31
**Branch:** `feature/T37.1-mockup`
**Status:** Disetujui pemilik 2026-12-31

## 1. Ringkasan
12 layar di [canvas Fase 37](https://claude.ai/artifact/GSm1MNP3FiXQEaFHB8zfra). Hanya desain dan dokumen, tidak ada kode aplikasi.

## 2. Layar
| Gambar | Isi | Dipilih |
|---|---|---|
| [01](../mockup/01-ringkasan.png) | Ringkasan: sekarang, A sejajar, B bertumpuk | B (D-344) |
| [02](../mockup/02-detail-ride.png) | Detail ride: menu titik tiga dan konfirmasi | satu versi |
| [03](../mockup/03-strava.png) | Strava: konfirmasi, lalu kartu A perbandingan dan B dua langkah | A (D-345) |
| [04](../mockup/04-ride-dibuka-lagi.png) | Ride yang dibuka lagi: jeda, ringkasan, kartu Beranda | satu versi |

## 3. Masukan pemilik
- Kartu kuning kurang bagus. Diganti dengan kartu abu gelap dan tombol utama oranye, seperti kartu lain di app. Kartu Beranda memakai gaya "Ride terakhir" dan berlaku juga untuk ride biasa yang belum disimpan.
- "View on Strava" membuka halaman aktivitas itu di strava.com. Tautannya sudah ada di app.

## 4. Pengujian
Layar dirender di browser lokal dan diperiksa secara visual. Tampilan canvas di claude.ai tidak diperiksa. Tidak ada build atau test, karena kode tidak berubah.
