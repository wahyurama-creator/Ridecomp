# File tempat per provinsi (T27.7)

Skrip `build-places` menggabungkan tempat bernama dari **OpenStreetMap** (Geofabrik) dan **Overture Maps** menjadi satu file PMTiles per
provinsi: titik saja, zoom 14, satu layer `places`, atribut `name`, `kind`, `rank` (0 bengkel sepeda sampai 5 lainnya), yang paling penting ditulis duluan di tiap kotak.
Skrip dijalankan di Mac pemilik dan bukan bagian dari aplikasi. Aturan kategori dan tempat dobel ada di `places.py`, alasannya di
[DESIGN.md](../../docs/phase/phase27-advanced-maps/T27.7-nama-tempat-peta/DESIGN.md).

## Sekali di awal

```sh
python3 -m venv ~/RideComp-places/venv
~/RideComp-places/venv/bin/pip install duckdb==1.4.5
brew install pmtiles        # CLI resmi Protomaps (BSD-3)
gh auth status              # untuk mengunggah ke GitHub Release
```

## Membuat file

```sh
# 1. Buat file. Hasil: ~/RideComp-places/places-<id>.pmtiles + manifest.json (SHA-256, ukuran)
~/RideComp-places/venv/bin/python scripts/places/build-places build                       # semua provinsi
~/RideComp-places/venv/bin/python scripts/places/build-places build --only dki-jakarta    # satu/beberapa provinsi
~/RideComp-places/venv/bin/python scripts/places/build-places build --overture 2026-12-16.0

# 2. Unggah ke GitHub Release publik (diminta konfirmasi "yes")
#    Catatan rilis berisi sumber, lisensi, dan teks yang wajib ikut (dari halaman Lisensi aplikasi)
scripts/places/build-places upload --release places-2026-12

# 3. Tulis indeks yang ikut APK → app/src/main/assets/places/regions.json, lalu commit
scripts/places/build-places index --release places-2026-12
```

- Data mentah disimpan di `~/RideComp-places/raw` (OpenStreetMap 1,7 GB, dicocokkan dengan MD5; ekstensi DuckDB lewat HTTPS) dan dipakai lagi. Hapus folder `raw`
  untuk mengambil data terbaru, atau hanya `raw/osm-<tanggal>.duckdb` setelah mengubah cara membaca OpenStreetMap. Tanggal data OpenStreetMap dibaca dari
  filenya, ditampilkan saat `build`, dan dicatat di `manifest.json`. Overture hanya menyimpan beberapa rilis terakhir; daftarnya di https://docs.overturemaps.org/release-calendar/.
- `places-<id>-duplicates.txt` berisi 50 pasangan dobel acak: nama yang dipakai, nama yang dibuang, jenis, dan jarak. Baca setelah
  mengubah aturan di `places.py`.
- `index` hanya menulis provinsi yang ada di `manifest.json`.
- File besar tidak masuk git. Setelah selesai, hapus `~/RideComp-places` dan copot `pmtiles` dengan
  `HOMEBREW_NO_AUTOREMOVE=1 brew uninstall pmtiles`.
- Atribusi: **© OpenStreetMap contributors, Overture Maps Foundation**. Lisensi: ODbL 1.0 (OpenStreetMap), CDLA-Permissive-2.0,
  Apache-2.0, dan CC0 (Overture).

## Uji pertama (2026-12-26)
Overture 2026-12-16.0, unduhan OpenStreetMap di hari yang sama. DKI Jakarta: 129.400 tempat, **2,66 MB**. Papua: 4.826 tempat, **0,17 MB**.

## Test

```sh
python3 -m unittest scripts/places/test_places.py
```

Test pembacaan OpenStreetMap dilewati bila DuckDB tidak ada; jalankan dengan Python dari venv untuk semuanya.
