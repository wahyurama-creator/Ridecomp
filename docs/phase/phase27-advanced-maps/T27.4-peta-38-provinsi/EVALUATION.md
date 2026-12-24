---
Phase: phase27-advanced-maps
Status: menunggu keputusan pemilik
Depends on: T27.3b (daftar provinsi dengan pencarian)
Related: T11.12, T11.13, D-112, D-113, D-129
---

# Evaluasi — T27.4: Ukuran peta offline 38 provinsi

**Tanggal:** 2026-12-24

## 1. Hasil
Semua provinsi bisa dibuat sebagai satu file. Yang terbesar Jawa Timur, 114 MB; batas pecah file 300 MB (T11.13) tidak tersentuh.
Totalnya 1,3 GB pada zoom 14 (detail yang dipakai sekarang) atau 0,65 GB pada zoom 13. App hanya mengunduh provinsi yang dipilih.

## 2. Cara mengukur
`pmtiles extract --dry-run` 1.31.2 terhadap build Protomaps `20261224` dengan batas kotak dari `scripts/maps/provinces.json`.
Tidak ada petak peta yang disimpan. Pembanding: DI Yogyakarta terukur 21 MB, sama dengan paket rilis yang ada (21,3 MB).
Kotak provinsi bertetangga saling menindih, jadi totalnya lebih besar dari peta Indonesia utuh.

## 3. Ukuran (MB)
| Provinsi | Zoom 14 | Zoom 13 |
|---|---|---|
| Jawa Timur | 114 | 56 |
| Jawa Tengah | 106 | 49 |
| Jawa Barat | 101 | 44 |
| Riau | 87 | 42 |
| Kalimantan Barat | 55 | 27 |
| Sumatera Utara | 54 | 26 |
| Kepulauan Riau | 53 | 27 |
| Lampung | 47 | 21 |
| Kalimantan Tengah | 44 | 22 |
| Sulawesi Selatan | 44 | 21 |
| Sumatera Selatan | 43 | 21 |
| Sulawesi Tengah | 42 | 21 |
| Aceh | 40 | 18 |
| Kalimantan Timur | 40 | 20 |
| Nusa Tenggara Timur | 39 | 21 |
| Banten | 33 | 16 |
| Sumatera Barat | 32 | 16 |
| Jambi | 24 | 12 |
| DKI Jakarta | 23 | 10 |
| Maluku | 22 | 12 |
| Maluku Utara | 22 | 12 |
| DI Yogyakarta | 21 | 9.9 |
| Kalimantan Selatan | 21 | 10 |
| Papua | 21 | 12 |
| Kalimantan Utara | 20 | 11 |
| Bengkulu | 16 | 8.2 |
| Bali | 16 | 8.4 |
| Nusa Tenggara Barat | 16 | 8.7 |
| Sulawesi Barat | 16 | 7.3 |
| Sulawesi Utara | 15 | 7.9 |
| Sulawesi Tenggara | 14 | 7.5 |
| Kepulauan Bangka Belitung | 13 | 6.9 |
| Papua Barat | 13 | 7.6 |
| Papua Barat Daya | 12 | 6.7 |
| Papua Tengah | 12 | 6.8 |
| Papua Pegunungan | 12 | 6.3 |
| Papua Selatan | 12 | 6.8 |
| Gorontalo | 5.9 | 3.2 |
