---
Phase: phase10-beta-release
Status: done
Depends on: T1.11, T2.12
Related: D-451, [BUGS](BUGS.md)
---

# Feature Report — T10.30: Kunci layar saat ride

**Tanggal:** 2027-01-02
**Branch:** `feature/T10.30-kunci-layar`
**Status:** Menunggu persetujuan pemilik

## 1. Ringkasan
Keluhan pengguna: layar ride tergeser sendiri dan pindah halaman. Sekarang ada gembok di ujung kanan baris status. Sekali ketuk, layar terkunci. Tombol PAUSE dan LAP berganti jadi "Tahan 1 detik untuk buka".

| Saat terkunci | |
|---|---|
| Geser halaman, peta, PAUSE, LAP, tombol di pengingat, tombol kembali | tidak bereaksi |
| Tombol volume, kalau dinyalakan di setelan | tetap jalan: lap dan jeda |
| Hitungan insiden, "SAYA AMAN", dan SOS | tetap bisa disentuh |
| Layar redup | tetap menyala lagi kalau disentuh |

Kalau ride dijeda saat terkunci, LANJUTKAN, SELESAI, dan BUANG ikut terkunci. Kuncinya lepas sendiri saat layar ride ditutup.

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| `:ui-common` | `RideStatusStrip` | Tempat untuk satu tombol di kanan. Tingginya 48 dp, dari 40 |
| | `holdToConfirm` | Memberi tahu kapan jari menahan |
| `:feature-ride` | `RideLock.kt` (baru) | Gembok, bar buka kunci, dan penahan sentuhan |
| | `RideScreen` | Status terkunci, dan bagian mana yang ditahan |
| Uji | `RideLockTest` (baru) | Uji sentuh pertama untuk layar ride |

Waktu menahannya diukur sendiri, tidak dari animasi. Jadi satu ketukan tidak membuka kunci di HP yang animasinya dimatikan.

Espresso untuk uji di `:feature-ride` dinaikkan ke 3.7.0, versi yang sudah dipakai `:app`. Versi 3.5.0 dari Compose tidak bisa jalan di Android 17. Aplikasinya sendiri tidak mendapat library baru.

## 3. Hasil testing
- `RideLockTest`, 8 uji di emulator Android 17: lulus. Tujuh terlihat gagal dulu.
- Di aplikasi, di emulator: geser dan peta tidak bergerak saat terkunci (0 % piksel peta berubah), tombol kembali tidak keluar, menahan membuka kunci. Dicek juga di layar 320 dp dan saat ride dijeda.
- `ktlintCheck detekt lint test koverVerify`: lulus. 2.135 test, 0 gagal, 2 dilewati.
- **Belum diuji:** di HP sungguhan, saat hujan, dan dengan sarung tangan.

- Code review: dua temuan diperbaiki (R1, R2), lihat [BUGS](BUGS.md).

## 4. Batas
- SOS dan buka kunci sekarang batal kalau jari keluar dari tombolnya. Sebelumnya itu malah memicunya, di SOS sejak 0.9.0.
- Kalau baris status disembunyikan, ketuk dua kali dulu untuk memunculkan gemboknya.
- Gembok tingginya 48 dp, aturan UI-07 meminta 56 dp. Ini mengikuti mockup yang disetujui supaya angkanya tidak menyusut lebih banyak.
- Geser dari tepi bawah untuk keluar ke layar utama HP tetap jalan. Itu milik Android dan tidak bisa ditahan aplikasi. Ride tetap terekam.
- Baris status 8 dp lebih tinggi, jadi kotak angka sedikit lebih pendek.
