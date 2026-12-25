# Uji data ketinggian (T27.3)

Skrip Node tanpa library untuk mengulang angka di [EVALUATION.md](../../docs/phase/phase27-advanced-maps/T27.3-koreksi-tanjakan/EVALUATION.md).
Jalankan dari folder kosong di luar repo yang berisi folder `data/`:

- `data/S08_00_E110.tif` dan `data/S09_00_E110.tif`: petak Copernicus GLO-30 dari
  `https://copernicus-dem-30m.s3.amazonaws.com/Copernicus_DSM_COG_10_S08_00_E110_00_DEM/Copernicus_DSM_COG_10_S08_00_E110_00_DEM.tif`
  (petak S09 dengan pola yang sama).
- `data/roads.json`: Overpass, `[out:json];way["highway"]["name"~"^Jalan (Parangtritis|Kaliurang)"](-8.03,110.25,-7.58,110.45);out geom;`
- `data/ew.json`: Overpass, `[out:json];way["highway"~"^(trunk|primary|secondary)$"]["name"~"^Jalan (Jenderal Sudirman|Jendral Sudirman|Urip Sumoharjo|Laksda Adisucipto|Raya Solo.*|Solo.*|Pangeran Diponegoro|Kyai Mojo)$"](-7.80,110.34,-7.76,110.45);out geom;`

`size.js` mengukur ukuran paket, `roads.js` jalan menanjak, `bridges.js` jembatan dan GPS yang meleset.

`ride.js` membandingkan tanjakan satu ride (FIT) dengan data ketinggian: `node ride.js ride.fit [km awal] [km akhir]`. Petaknya bernama `data/S07.tif`,
`data/S08.tif`, dst. (bujur 110). File ride tidak di-commit.

## Membuat paket ketinggian
Dari folder kosong di luar repo yang berisi folder `data/`:

```sh
node <repo>/scripts/dem/pack.js di-yogyakarta jawa-tengah   # hasil: packs/<id>.rcel
```

Batas provinsinya dari `scripts/maps/provinces.json`. Petak diunduh otomatis ke `data/` dan dipakai lagi; bila unduhan gagal, jalankan ulang.
Ukuran: DI Yogyakarta 1,04 MB, Jawa Tengah 8,75 MB. Hasilnya tidak di-commit. Formatnya dijelaskan di `ElevationPack.kt`.

Sebelum `data/` dihapus dan sebelum diunggah:

```sh
node <repo>/scripts/dem/check.js                    # setiap titik paket dicocokkan dengan data mentah, petak dengan server
node <repo>/scripts/dem/index.js elevation-2026-12  # daftar untuk app: app/src/main/assets/elevation/regions.json
```

File rilis bernama `elevation-<id>.rcel`, di rilis GitHub yang tidak ditandai "latest". Semua 38 provinsi 611 MB; data mentahnya 8,4 GB.
Nama kota dan kabupaten untuk pencarian ada di `places.json`.
