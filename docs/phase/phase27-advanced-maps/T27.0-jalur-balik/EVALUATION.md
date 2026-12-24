---
Phase: phase27-advanced-maps
Status: in-progress
Depends on: T27.4
Related: D-46, D-261
---

# Uji awal — T27.0: jalur balik ke rute dari paket peta offline

**Tanggal:** 2026-12-24 · Uji di Mac, tanpa perubahan di app.

## Pertanyaan
Rencana awal menyebut "graph OSM offline yang sudah ada", padahal app hanya punya petak peta (PMTiles zoom 14). Apakah jaringan jalan bisa
disusun dari petak itu tanpa paket baru?

## Isi petak
Lapisan `roads` memuat semua kelas jalan sampai gang dan jalan setapak, ditambah `oneway`, `access`, `is_bridge`, dan `is_tunnel`.
Tidak ada data simpul, jadi sambungan antarjalan harus dihitung dari bentuk garisnya.

## Cara uji
Jaringan dari paket peta dibandingkan dengan data asli OpenStreetMap (Overpass): 500 pasang titik acak per daerah, jarak lurus 0,2–3 km.
Tol, tangga, dan jalan pribadi dikecualikan. Arah satu arah dipatuhi.

Aturan sambungan: garis yang berpotongan di tingkat yang sama tersambung; ujung garis menempel ke garis lain dalam 3 m, titik tengah dalam 1,2 m;
jembatan dan terowongan hanya tersambung di ujungnya.

## Hasil
| Daerah | Sama (±2%) | Selisih 2–10% | Lebih jauh >10% | Lebih pendek >10% | Tidak ketemu |
|---|---|---|---|---|---|
| Gunungkidul (desa) | 494 | 0 | 2 | 0 | 4 |
| Kota Yogyakarta | 459 | 19 | 13 | 1 | 8 |
| Jakarta pusat (jalan layang, dua lajur) | 389 | 66 | 26 | 10 | 9 |

- "Lebih pendek >10%" berarti jaringan menyambungkan jalan yang aslinya tidak tersambung: 2% di Jakarta, hampir nol di tempat lain.
- "Tidak ketemu" termasuk titik uji yang jalannya tidak ada di petak.
- Menyambung lebih longgar (4 m di semua titik) membuat Jakarta 6% salah sambung karena dua lajur sejajar ikut tersambung.
- Waktu di Mac dengan Python: 24–48 petak dibaca dan disambung dalam 4–7 detik. App hanya butuh sekitar 9 petak di sekitar pesepeda;
  kecepatan di HP belum diukur.

## Kesimpulan
Layak. Jalur balik tetap harus disebut saran: di kota besar sekitar 1 dari 50 bisa melewati sambungan yang salah.
Data jalan © OpenStreetMap contributors.
