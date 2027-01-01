---
Phase: phase39-event-aplikasi
Status: done
Depends on: [T39.3](../T39.3-halaman-badge/REPORT.md)
Related: D-379, D-432, D-433, D-434, [BUGS](BUGS.md)
---

# Feature Report — T39.11: Streak di widget

**Tanggal:** 2027-01-01
**Branch:** `feature/T39.11-streak-widget`
**Status:** Menunggu persetujuan pemilik

## 1. Ringkasan
Widget di layar utama HP sekarang menampilkan streak mingguan.

| Keadaan | Isi widget |
|---|---|
| Tanpa rencana latihan, minggu ini sudah ride | Api oranye, "12 minggu", "Streak aman", dan hari yang sudah ride |
| Tanpa rencana, Senin sampai Jumat belum ride | Api abu-abu, "12 minggu", "Belum ada ride" |
| Tanpa rencana, Sabtu atau Minggu belum ride | "Jaga 12 minggu", sisa hari, dan tombol Mulai |
| Ada rencana latihan | Isinya tetap, streak jadi angka kecil di pojok kanan atas |
| Merekam, dijeda, belum disimpan, atau streak 0 | Tidak berubah |

Kartu "Siap gowes?" dengan garis ride terakhir hanya muncul kalau streak 0.

![Hasil](hasil.png)

Mockup yang disetujui: [09-widget-streak](../mockup/09-widget-streak.png) dan [13-widget-keadaan-lain](../mockup/13-widget-keadaan-lain.png).

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `WidgetStreak`, `WidgetState.Streak`, `LoadWidgetSummaryUseCase` | Streak dibaca dari daftar ride yang sama dengan isi widget lain |
| | `streakDates` di `StreakReminderUseCases.kt` | Aturan ride yang dihitung dipakai bersama Beranda dan widget |
| `:app` | `WidgetCards`, `WidgetArt`, `WidgetRenderer`, `RideCompWidget` | Kartu streak, gambar api, dan angka di pojok |
| | `widget_corner.xml`, `widget_card.xml`, `widget_square.xml`, `widget_tiles.xml` | Pojok kanan atas dipakai bersama tiga tata letak |

## 3. Dependency baru
Tidak ada.

## 4. Resource & siklus hidup
Tidak ada alarm, GPS, internet, service, izin, atau perubahan database. Widget diperbarui di saat yang sama seperti sebelumnya: tiap 30 menit oleh sistem, saat app ditutup, dan paling sering semenit sekali selama merekam. Selama merekam streak tidak dihitung dan yang dibaca tetap ride minggu ini saja.

Waktu baca untuk satu pembaruan di luar ride, build debug di emulator, nilai tengah dari 20 kali:

| Jumlah ride | Hanya minggu ini (cara lama) | Semua ride (sekarang) |
|---|---|---|
| 64 | 5 ms | 10 ms |
| 500 | 6 ms | 14 ms |

Tepat setelah app dibuka angkanya lebih besar (63 ms dengan 500 ride) karena app sedang memuat hal lain.

## 5. Checklist kode
- Dependency rule, penamaan, string dua bahasa, waktu dari `Clock`: ya.
- Tidak ada `!!`, magic number, catch kosong, atau `RULE-EXCEPTION` baru.

## 6. Hasil testing
- `./gradlew ktlintCheck detekt lint test koverVerify assembleDebug`: BUILD SUCCESSFUL, 2.102 test, 0 gagal, 2 dilewati. Empat test baru.
- 12 kerusakan yang sengaja dibuat di kode: 11 ketahuan test. Satu lolos, testnya ditambah, dan sekarang ketahuan.

Uji di launcher Pixel, emulator Android 17, dengan jam HP yang digeser:

| Kasus | Hasil |
|---|---|
| Jumat sudah ride, Rabu, Sabtu, Minggu, dan Senin belum ride | Sesuai tabel di atas. Sabtu "sisa 2 hari", Minggu "sisa 1 hari" |
| Streak putus setelah beberapa minggu kosong | Kartu "Siap gowes?" kembali |
| Rencana: belum mulai, sebagian, tercapai, istirahat, tuntas | Isinya tetap, angka di pojok. Apinya abu-abu kalau minggu ini belum ride |
| Ketuk kartu hari Sabtu, rekam 1,7 km, jeda, selesai, simpan | Streak hilang selama ride, lalu 12 minggu menjadi 13 minggu |
| Lebar 4×2, 3×2, dan kotak 2×2 | Terbaca |
| HP 320 dp dan 360 dp dengan teks 130 %, bahasa Indonesia dan Inggris | Terbaca setelah perbaikan di [BUGS](BUGS.md) |
| Teks untuk pembaca layar | "12 minggu beruntun, Belum ada ride minggu ini" di angka pojok |

Tidak ada crash di log.

## 7. Keamanan
Tidak ada input luar, komponen, izin, jaringan, file, SQL, rahasia, atau dependency baru. Widget menampilkan jumlah minggu dan hari ride, tanpa lokasi. Android Lint Security: 0 temuan.

## 8. Penyimpangan dari mockup
- Ukuran pipih hari Sabtu dan Minggu menulis "Sisa 2 hari", di mockup "Belum ride, sisa 2 hari". Kalimat panjangnya terpotong tepat di jumlah harinya (D-434).
- Tombol Mulai di ukuran kotak selebar kartu dan tanpa ikon, sama seperti tombol lain di ukuran itu sejak T33.6.

## 9. Risiko & batas yang diketahui
- Pergantian hari bisa telat sampai 30 menit, atau lebih lama kalau HP menahan pembaruan untuk hemat baterai. Jadwal 30 menit milik sistem tidak ditunggu di emulator.
- Titik hari di kartu rencana latihan menghitung semua ride, sedangkan streak hanya ride dari 1 km atau 10 menit. Setelah ride yang sangat pendek, harinya bisa oranye sementara api di pojok masih abu-abu.
- Belum diuji di Android 8 sampai 11, karena image emulatornya sudah dihapus. Tata letaknya hanya memakai tampilan yang didukung widget sejak Android pertama.

## 10. Cara menguji
1. Pasang widget RideComp di layar utama, tanpa rencana latihan. Streak tampil kalau ada ride minggu ini atau minggu lalu.
2. Pilih rencana latihan di app, lalu kembali ke layar utama. Isinya jadi latihan hari ini, dengan angka streak di pojok.
3. Mulai ride. Angka streak hilang sampai ride disimpan.
