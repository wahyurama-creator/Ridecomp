---
Phase: phase39-event-aplikasi
Status: done
Depends on: [T39.10a](../T39.10a-mesin-daerah/REPORT.md), [T39.8a](../T39.8a-template-event/REPORT.md)
Related: D-423 sampai D-425, [bugs](BUGS.md), [panduan](../../../../site/kota-sumber/README.md)
---

# Feature Report — T39.10c: Template dan skrip kota

**Tanggal:** 2027-01-01
**Branch:** `feature/T39.10c-template-kota`
**Status:** Menunggu persetujuan pemilik

## 1. Ringkasan
Pemilik bisa menambah kota sendiri: isi satu file teks, jalankan satu perintah. Kode app tidak berubah.

- **Tanjakan** cukup titik bawah dan puncaknya. Skrip mencari jalannya di OpenStreetMap, menghitung panjang dan naiknya, lalu menyebut nama jalannya supaya bisa dicocokkan.
- **Tempat** cukup titik tengah dan radius. Skrip menolak kalau tidak ada jalan di dalam lingkarannya.
- **Gambar badge boleh kosong.** Ada satu gambar umum untuk tanjakan dan satu untuk tempat, warnanya bisa diganti per tempat. Gambar sendiri berupa SVG.
- **Halaman lihat** menampilkan semua badge seperti di app, sesudah dan sebelum didapat.
- **Semarang** dipindah ke format ini sebagai contoh. Isinya sama persis dengan yang disetujui.

## 2. Perubahan
| File | Keterangan |
|---|---|
| `scripts/kota.py` | `baru`, `buat`, `coba`, `unggah` |
| `scripts/jalan.js` | Mencari jalan dan menghitung naik |
| `site/kota-sumber/TEMPLATE/`, `README.md` | Template, dua gambar umum, panduan gambar, dan panduan |
| `site/kota-sumber/semarang/` | Pengganti `semarang.json` |
| `site/cities/` | Daftar yang siap diunggah, 7,6 KB, sudah ditandatangani |
| `scripts/event.py`, `sign-site.sh`, `check-site.sh` | Tanda tangan, pemeriksaan, dan unggahan dipakai bersama (D-425) |
| `scripts/dem/` | Unduhan petak ketinggian dipakai bersama |
| `SiteCitiesTest` | Pengganti `CitySourcesTest`, memeriksa daftar yang akan diunggah |

## 3. Dependency baru
Tidak ada di app. Di Mac, skrip memakai `node`, yang sudah terpasang.

## 4. Hasil testing
- `./gradlew ktlintCheck detekt lint test koverVerify assembleDebug`: BUILD SUCCESSFUL, 2.068 test, 0 gagal, 2 dilewati.
- `python3 scripts/test_kota.py` 15 test, `node --test scripts/test_jalan.js` 12 test, `python3 scripts/test_event.py` 10 test: semua lulus.
- Perubahan sengaja di kedua skrip: 8 sempat lolos. Testnya ditambah untuk 7 dan sekarang ketahuan. Satu sisanya hanya soal kecepatan, hasilnya sama.

Empat tanjakan Semarang dicari ulang dari titik bawah dan puncaknya saja:

| Tanjakan | Panjang | Naik, disetujui dan dari skrip | Meleset paling jauh |
|---|---|---|---|
| Gombel | 1,10 km | 115 dan 118 m | 0,6 m |
| Sigar Bencah | 1,47 km | 145 dan 147 m | 0,6 m |
| Trangkil | 1,60 km | 136 dan 140 m | 0,6 m |
| Gedong Songo | 1,43 km | 203 dan 202 m | 0,6 m |

Angka naik yang dipakai tetap yang sudah disetujui.

| Kasus | Hasil |
|---|---|
| Kota baru dari nol (Jogja, folder sementara): Bukit Bintang dan Tugu | Jadi dalam 3 detik: 2,29 km, naik 149 m, Jalan Raya Wonosari - Yogyakarta |
| Dijalankan lagi | 0,1 detik, tanpa internet |
| Template kosong | Semua yang belum diisi disebut |
| Titik 57 m dari jalan, bawah dan puncak tertukar, tempat di laut | Ditolak dengan alasannya |
| Internet mati, server peta sibuk | Dijelaskan; jalan yang sudah ketemu tersimpan |
| Pembaca app menolak | Alasannya disebut, folder hasilnya dihapus |
| Unggah ke repo tiruan: coba, jawab tidak, jawab ya, unggah lagi | Hanya "ya" yang mengunggah. Event dan CNAME tidak tersentuh |
| `coba` ke situs asli | Hanya membaca: satu file akan ditambah |
| `event.py` dan paket ketinggian setelah kodenya dibagi | Hasilnya sama seperti sebelumnya |

## 5. Keamanan
- Kunci tetap di `~/.ridecomp/` dan hanya dibaca `sign-site.sh`. Uji penolakan memakai kunci buangan yang sudah dihapus.
- Yang dikirim ke OpenStreetMap hanya titik tempat umum. App tidak menghubunginya.
- `unggah` hanya berhasil untuk admin repo (D-401) dan menunggu ketikan "ya".
- Tidak ada perubahan pada input, izin, komponen, atau penyimpanan app.

## 6. Risiko & batas yang diketahui
- **Daftar kota belum diunggah**, menunggu izin pemilik. Badge daerah baru terlihat pengguna setelah unggahan itu dan setelah rilis app.
- Skrip memilih jalan terpendek. Kalau ada dua jalan ke puncak yang sama, hasilnya perlu dicocokkan dan `lewat` diisi.
- Jalan setapak tidak dipakai, jadi tanjakan khusus MTB belum bisa.
- Unduhan petak ketinggian baru tidak dicoba. Kodenya sama dengan pembuat paket ketinggian, dan petak Jawa Tengah bagian selatan serta Jogja sudah ada.
- SVG hasil ekspor Figma belum dicoba; yang diuji SVG buatan tangan dengan bentuk yang sama.

## 7. Cara menguji
1. `scripts/kota.py buat`, lalu `open build/kota.html`.
2. `scripts/kota.py baru coba`, lalu `scripts/kota.py buat`. Semua yang belum diisi disebut.
3. Hapus folder `site/kota-sumber/coba`.
