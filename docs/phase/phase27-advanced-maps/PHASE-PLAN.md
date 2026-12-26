# Rencana Fase 27 — Peta lanjutan

Status & checklist: [STATUS.md](STATUS.md) · Indeks: [../../MEMORY.md](../../MEMORY.md)

**Judul di roadmap:** Fase 27 — Peta lanjutan

**Hasil/tujuan:** Reroute otomatis saat off-route (hitung ulang jalur balik pakai graph OSM offline yang sudah ada untuk peta) + heatmap pribadi (overlay semua ride di peta, murni data tersimpan sendiri) + koreksi tanjakan dengan peta ketinggian (DEM) offline per provinsi (D-148).
**Status saat dokumen ini dibuat:** ⬜ Belum mulai (0/?)

**Catatan fase:** Tiga fitur peta lanjutan digabung satu fase karena sama-sama membangun di atas infrastruktur peta offline yang sudah ada (Fase 3, Fase 11). Koreksi tanjakan DEM (D-148) perlu rencana tersendiri untuk sumber data DEM per provinsi (ukuran file offline, lisensi data) — evaluasi dependency/data baru wajib persetujuan pemilik (DEP-02) sebelum diunduh/dipakai.

## Daftar task (draf awal, disempurnakan saat fase dimulai)
- [x] T27.0 Reroute otomatis: hitung ulang jalur balik ke rute dari posisi off-route memakai data jalan di paket peta offline (D-261). Uji awal layak ([EVALUATION](T27.0-jalur-balik/EVALUATION.md)).
- [x] T27.1 Peta semua ride (heatmap pribadi). Cara kerja:
  - Dibuka dari Riwayat, kartu "Peta semua ride". Memakai layar peta detail yang sudah ada (zoom, 2D/3D, offline).
  - Setiap ride jadi satu garis setengah transparan. Jalan yang sering dilewati tampak lebih pekat; tidak perlu
    menghitung kepadatan.
  - Database merata-ratakan posisi per 5 detik, lalu titik yang tidak mengubah bentuk garis dibuang (toleransi 8 m).
  - Dibaca satu ride per kali, terbaru dulu, tampil bertahap. Paling banyak 60.000 titik; di atas itu ride terlama
    tidak ditampilkan dan jumlahnya disebutkan.
  - Peta dibuka di sekitar ride terbaru (radius 30 km), bukan seluruh dunia.
  - Tidak ada tabel, dependency, izin, atau pengiriman data baru.
- [x] T27.2 Evaluasi sumber data DEM offline per provinsi (ukuran, lisensi, format) → persetujuan pemilik.
- [x] T27.3 Koreksi perhitungan tanjakan memakai DEM (D-148, D-252). Dibagi tiga:
  - [x] T27.3a Paket ketinggian per provinsi (skrip) dan mesin hitung di `:core`. Tanpa perubahan di app.
  - [x] T27.3b Unduh dan hapus paket di layar Peta offline, dengan teks sumber Copernicus. Mockup dulu. Unggah paket ke GitHub harus disetujui pemilik.
  - [x] T27.3c Hitung ulang setelah ride disimpan dan tombol untuk ride lama; Room v17 menyimpan angka asli. Mockup dulu.
- [x] T27.5 Redesain halaman detail ride (permintaan pemilik 2026-12-24). Setelah T27.3c, sebelum T27.4. Mockup dulu.
  - Angka di bawah grafik memakai gaya C1 ([mockup](https://claude.ai/artifact/Lv4n4z9Ce9jfMNmuZb4dX1)): angka utama besar, lalu garis atau batang.
  - Tiap kategori (elevasi, kecepatan, detak jantung, power, cadence) punya bentuk grafik sendiri sesuai fungsinya, tidak semuanya grafik area.
- [x] T27.4 Peta offline untuk 38 provinsi (permintaan pemilik 2026-12-24); sekarang baru DI Yogyakarta (T11.13). Setelah T27.3. Ukur dulu ukuran tiap provinsi, lalu pemilik memutuskan rencana; daftar peta memakai pencarian dan baris "lihat lebih banyak" seperti T27.3b, tidak menampilkan semua provinsi langsung (permintaan pemilik). Unggah harus disetujui pemilik.
- [x] T27.6 Jalan kecil dan bangunan di peta lebih jelas (permintaan pemilik 2026-12-24). Setelah T27.4. Gaya sudah disetujui: [PLAN](T27.6-peta-lebih-jelas/PLAN.md).
- [ ] T27.7 Nama daerah dan tempat di peta (masukan pengguna 2026-12-25). Setelah T27.6. [Rancangan](T27.7-nama-tempat-peta/DESIGN.md).

## DoD
(Disempurnakan per sub-fitur saat masing-masing dimulai.)
