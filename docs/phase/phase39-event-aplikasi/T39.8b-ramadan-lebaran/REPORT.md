---
Phase: phase39-event-aplikasi
Status: done
Depends on: [T39.6b](../T39.6b-kartu-event/REPORT.md), [T39.8a](../T39.8a-template-event/REPORT.md)
Related: D-435, [BUGS](BUGS.md), [panduan](../../../../site/event-sumber/README.md)
---

# Feature Report — T39.8b: Isi event Ramadan dan Lebaran

**Tanggal:** 2027-01-01
**Branch:** `feature/T39.8b-ramadan-lebaran`
**Status:** Diterima pemilik 2027-01-01

## 1. Ringkasan
Dua event pertama siap diunggah, dalam bahasa Indonesia dan Inggris.

| | Ramadan | Lebaran |
|---|---|---|
| Id | `ramadan-2027` | `lebaran-2027` |
| Tanggal | 8 Februari sampai 9 Maret 2027 | 9 sampai 16 Maret 2027 |
| Tantangan | 5 ride | 1 ride |
| Badge | 5 ride Ramadan / 5 Ramadan rides | Gowes Lebaran / Eid ride |
| Judul kartu | Gowes Ramadan / Ramadan ride | Selamat Idulfitri / Happy Eid al-Fitr |
| Tagar | #RideCompRamadan | #RideCompLebaran |

![Hasil di app](hasil.png)

**Belum diunggah.** Mengunggah butuh izin pemilik sendiri, sekitar dua minggu sebelum 8 Februari.

## 2. Perubahan
- `site/event-sumber/ramadan-2027/` dan `site/event-sumber/lebaran-2027/`: `isi.ini` dan empat gambar.
- `site/events/`: hasil `scripts/event.py buat`, bertanda tangan. Gambarnya 176 KB untuk dua event.
- Kode app tidak berubah.

Latar mengikuti area polos di panduan template, jadi temuan nomor 1 di [T39.6b](../T39.6b-kartu-event/BUGS.md) selesai.

## 3. Tanggal
Muhammadiyah menetapkan 1 Ramadan pada 8 Februari dan Idulfitri pada 9 Maret 2027. Pemerintah baru memutuskan di sidang isbat; perkiraannya Idulfitri 10 Maret. Tanggal event mencakup keduanya (D-435).

**Yang harus dilakukan sesudah sidang isbat:** kalau tanggalnya lain, ubah `mulai` dan `selesai` di `isi.ini`, lalu `scripts/event.py unggah`. Tidak perlu rilis.

## 4. Dependency baru
Tidak ada.

## 5. Hasil testing
- `ktlintCheck detekt lint test koverVerify`: lulus, 2.102 test, 0 gagal, 2 dilewati. Kode app tidak berubah, jadi sebagian besar hasil dipakai ulang dari T39.11; test modul `:platform`, yang membaca `site/events`, dijalankan ulang
- `python3 scripts/test_event.py`: 10 test lulus. Pembaca app menerima kedua event.
- Emulator, jam digeser, memakai berkas bertanda tangan yang sama dengan yang akan diunggah:

| Keadaan | Hasil |
|---|---|
| 7 Februari | Tidak ada kartu event |
| 8 Februari 04.30 | "Ramadan: 0 dari 5 ride", 29 hari lagi. Lembar penjelasan benar |
| 20 Februari, 4 ride | "4 dari 5 ride". Kartu "selesai" terkunci, "1 ride lagi" |
| 9 Maret, 4 ride | "Hari terakhir". Satu ride 1,67 km yang direkam di app membuka kedua badge |
| 9 Maret, Ramadan sudah selesai | Beranda menampilkan Lebaran |
| 10 Maret, sesudah ride | Kartu Beranda hilang, kartu "Gowes Lebaran" terbuka |
| 17 Maret | Kartu Beranda hilang, kartu share masih bisa dibuat |

- Kartu share disimpan dari app dan dilihat satu per satu: rute dan "selesai" dalam dua ukuran dan dua bahasa, serta desain angka dalam dua ukuran (bahasa Indonesia).
- Lembar Lebaran dalam mode terang dan gelap, bahasa Inggris, dan layar 360 dp dengan teks 130 %, tegak dan mendatar.
- Tidak ada crash.

## 6. Keamanan
- Daftar ditandatangani dengan kunci di `~/.ridecomp/`. Kuncinya tidak dibaca selain oleh `scripts/sign-site.sh` dan tidak masuk repo.
- Event tidak memuat data pengguna.

## 7. Risiko & batas yang diketahui
- **Hanya versi app setelah 0.14.0 yang menampilkan event.** Tanpa rilis sebelum 8 Februari, tidak ada yang melihatnya.
- Unduhan dari situs belum dicoba dengan event ini, karena belum diunggah. Berkasnya ditaruh langsung di simpanan app. Jalur unduhnya diuji di T39.5.
- Satu temuan terbuka di [BUGS](BUGS.md): tanggal "09 Maret".
- Kalimat penjelasan Lebaran diganti sesudah uji emulator, atas persetujuan pemilik. Panjangnya hampir sama, dan pembaca app menerimanya. `hasil.png` masih memuat kalimat lama.

## 8. Cara menguji
1. `scripts/event.py buat` untuk membuat dan memeriksa ulang.
2. `scripts/event.py coba` untuk melihat yang akan berubah di situs. Tidak ada yang diunggah.
