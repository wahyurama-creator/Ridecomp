---
Phase: phase39-event-aplikasi
Status: done
Depends on: [T39.5](../T39.5-mesin-event/REPORT.md)
Related: D-408, [panduan](../../../../site/event-sumber/README.md)
---

# Feature Report — T39.8a: Template dan skrip event

**Tanggal:** 2027-01-01
**Branch:** `feature/T39.8a-template-event`
**Status:** Diterima pemilik 2027-01-01

## 1. Ringkasan
Pemilik bisa membuat event sendiri: isi satu file teks, taruh empat gambar, jalankan satu perintah.

- **Template:** `site/event-sumber/TEMPLATE/`, berisi `isi.ini`, tiga gambar panduan tata letak, dan medali kosong.
- **Skrip:** `scripts/event.py` dengan perintah `baru`, `buat`, `coba`, dan `unggah`. Skrip mengubah gambar ke WebP di bawah batas ukuran, mengisi SHA-256, menandatangani, memeriksa dengan pembaca app, lalu mengunggah setelah bertanya.
- **Panduan:** [site/event-sumber/README.md](../../../../site/event-sumber/README.md).

T39.8 dibagi dua. Isi event Ramadan dan Lebaran ada di T39.8b.

## 2. Perubahan
Hanya skrip, template, dan dokumen. Kode app tidak berubah. `sign-events.sh` dan `check-events.sh` dipakai apa adanya.

## 3. Dependency baru
Tidak ada di app. Di Mac, skrip memakai `cwebp` dari `brew install webp`, yang sudah terpasang.

## 4. Hasil testing
- `python3 scripts/test_event.py`: 9 test lulus. Semuanya gagal dulu sebelum kodenya ada.
- Dicoba dari awal sampai akhir dengan event contoh: template kosong menyebut 22 hal yang belum diisi, event 138 hari ditolak pembaca app, dan event yang benar lolos.
- `coba` membaca `gh-pages` dan menunjukkan lima berkas yang akan ditambah. Event contoh dan berkas bertanda tangannya sudah dihapus.

## 5. Keamanan
- Kunci tetap di `~/.ridecomp/` dan hanya dibaca `sign-events.sh`.
- `unggah` hanya berhasil untuk admin repo (D-401) dan menunggu ketikan "ya".

## 6. Risiko & batas yang diketahui
- Langkah unggah sesungguhnya belum dijalankan. Pemakaian pertamanya di T39.8b, atas izin pemilik.
- Panduan `story` dan `kotak` mengikuti mockup T39.1. Kartunya baru dibuat di T39.6b, jadi panduannya dicocokkan lagi di sana.
- Batas panjang teks tertulis di skrip dan di app. Kalau berbeda, pembaca app yang menentukan.

## 7. Cara menguji
1. `scripts/event.py baru coba-2027`
2. `scripts/event.py buat`. Semua yang belum diisi disebut.
3. Hapus folder `site/event-sumber/coba-2027`.
