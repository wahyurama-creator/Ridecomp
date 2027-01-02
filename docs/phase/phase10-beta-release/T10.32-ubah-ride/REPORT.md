---
Phase: phase10-beta-release
Status: done
Depends on: T1.13, T27.5
Related: D-452, D-454, [BUGS](BUGS.md)
---

# Feature Report — T10.32: Ubah ride

**Tanggal:** 2027-01-02
**Branch:** `feature/T10.32-ubah-ride`
**Status:** Menunggu persetujuan pemilik

## 1. Ringkasan
Di detail ride sekarang ada tombol pensil. Judul, sepeda, dan catatan bisa diubah. Sepeda dan catatannya tampil di kartu di bawah angka utama.

| Yang diubah | Akibatnya |
|---|---|
| Judul | Berubah di riwayat dan detail. Ride yang sudah ada di Strava tidak ikut berubah |
| Sepeda | Jarak dan umur komponen pindah ke sepeda yang dipilih. Badge sepeda itu dihitung saat itu juga |
| Catatan | Paling panjang 500 huruf. Ikut backup, tidak ikut ke Strava atau file ekspor |

Jarak, waktu, dan kecepatan tidak bisa diubah. Judul kosong tidak bisa disimpan. Keluar dengan perubahan yang belum disimpan ditanya dulu.

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| `:core` | `EditRideUseCase` (baru), `RideEdit` (baru) | Merapikan isian, menyimpan, dan menghitung badge kalau sepedanya ganti |
| | `ActivityRepository.edit` | Menggantikan `rename` |
| `:data` | `activities.note`, `MIGRATION_22_23` | Satu kolom baru, bawaannya kosong |
| | `RoomBackupDatabase` | Backup Drive ikut jalan kalau hanya catatannya yang berubah |
| `:ui-common` | `RideCompTextField`, `TopBarBack` | Isian beberapa baris. Judul di samping tombol paling banyak tiga baris |
| `:feature-history` | `EditRideScreen`, `EditRideViewModel` (baru), `RideNoteCard` | Halaman ubah dan kartunya |
| `:app` | `RideCompNavHost` | Rute baru, tanpa menu bawah supaya isian tidak hilang karena tab terketuk |

Tidak ada library atau izin baru.

## 3. Hasil testing
- `ktlintCheck detekt lint test koverVerify`: lulus. 2.148 test, 0 gagal, 2 dilewati.
- Di emulator Android 17: 21 uji migrasi dan 3 uji backup database lulus.
- Naik versi sungguhan: database versi 18 dari aplikasi 0.13.1 dibuka versi baru, ride lamanya utuh.
- Dicek di aplikasi: ubah judul, sepeda, dan catatan, lalu isi database dibaca langsung. Juga layar 320 dp, papan ketik terbuka, judul kosong, dan keluar tanpa menyimpan.
- Code review: satu temuan diperbaiki (R1), tujuh tidak diubah beserta alasannya, lihat [BUGS](BUGS.md).
- **Belum diuji:** di HP sungguhan, dan dengan ride yang sudah ada di Strava.

## 4. Beda dari mockup
- Baris Sepeda memakai baris pilihan yang sama dengan halaman Setelan: nama sepeda di kanan, tanpa ikon.
- Daftar sepeda hanya berisi nama, tanpa jenis sepeda di baris kedua.
- Di layar pendek, "Simpan" ikut tergulir saat papan ketik terbuka supaya kotak tulisannya tetap terlihat.

## 5. Batas
- Perkiraan power tetap memakai sepeda yang dipakai saat merekam. Ini tertulis di daftar sepeda.
- Isian yang belum disimpan hilang kalau Android mematikan aplikasi di latar belakang.

## 6. Keamanan
Isian dibatasi panjangnya dan disimpan lewat kueri berparameter. Catatan tidak masuk log. Kebijakan privasi menyebut catatan.
