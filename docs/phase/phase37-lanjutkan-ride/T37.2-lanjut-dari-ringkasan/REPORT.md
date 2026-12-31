---
Phase: phase37-lanjutkan-ride
Status: in-progress
Depends on: T37.1 (mockup)
Related: T37.3 (lanjutkan ride tersimpan)
---

# Feature Report — T37.2: Lanjutkan ride dari ringkasan

**Tanggal:** 2026-12-31
**Branch:** `feature/T37.2-lanjut-dari-ringkasan`
**Status:** Menunggu review pemilik

## 1. Ringkasan
Halaman ringkasan punya tombol **Lanjutkan ride** di antara Simpan ride dan Buang ride. Sekali tekan, tanpa dialog, ride merekam lagi. Jarak, waktu bergerak, lap, langkah workout, dan nama yang sudah diketik tetap ada. Waktu dan perpindahan di antara selesai dan lanjut tidak dihitung.

![Ringkasan, ringkasan di 320 dp huruf 130%, ride setelah dilanjutkan, detail setelah disimpan](hasil.png)

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `RecordingSession.storeFinished` | Menulis sisa data ride yang sudah selesai. Menolak kalau ride belum selesai atau data gagal ditulis |
| Domain (`:core`) | `ContinueFinishedRideUseCase`, `RecordingConfig.CONTINUE_TIMEOUT_MS` | Pulihkan, lalu `RESUME` (D-346). Batas tunggu 10 detik |
| Platform (`:platform`) | `RecordingService.resumeRide` | Ride di ringkasan boleh dipulihkan dan baru diganti setelah berhasil dibaca. Ride lain yang sedang berjalan tetap tidak disentuh. Gagal membaca database dicatat di log, tidak membuat crash |
| Presentation (`:feature-ride`) | `SummaryScreen`, `SummaryViewModel`, `SummaryUseCases` | Tombol, pesan gagal, dan pindah ke layar ride setelah rekaman jalan |
| App (`:app`) | `RideCompNavHost`, `UseCaseModule` | Navigasi dan DI |

## 3. Dependency baru
Tidak ada. Skema database tidak berubah.

## 4. Resource & siklus hidup
| Resource | Diakuisisi | Dilepas | Diverifikasi dengan |
|---|---|---|---|
| GPS | Lagi saat lanjut (`startPipeline`) | Saat SELESAI dan simpan | `dumpsys location`: aktif setelah lanjut, `OFF` setelah simpan |
| Foreground service | Tetap hidup selama ringkasan (perilaku lama) | Saat simpan atau buang | `dumpsys activity services`: foreground setelah lanjut, kosong setelah simpan |
| Wakelock | Lagi saat lanjut | Saat SELESAI dan simpan | `dumpsys power`: `RideComp:recording` ada saat merekam, tidak ada setelah simpan |

## 5. Checklist kode
Tanpa `!!`, magic number, atau teks di luar `strings.xml` (Indonesia dan Inggris). Tidak ada jalur pemulihan kedua. State machine tidak berubah.

## 6. Hasil testing
- 10 unit test baru. Sembilan gagal dulu sebelum kodenya ditulis. Satu lagi, ride yang masih merekam tidak boleh dilepas, sudah lulus sejak kerangka kosong.
- `./gradlew ktlintCheck detekt lint test koverVerify`: BUILD SUCCESSFUL.
- Emulator Android 17, build release, GPS simulasi:

| Kasus di rencana | Hasil |
|---|---|
| 1. Lanjut dari tempat lain | Setelah 1 menit dan 2 km, ride lanjut dari 0,34 km dan 1:07, tanpa lompatan. Unit test: 10 menit dan 4,8 km |
| 2. Lanjut di tengah lap | Unit test: tetap 2 lap. Emulator: Lap 2 berisi bagian sebelum dan sesudah lanjut |
| 3. Lanjut saat workout | Unit test `WorkoutRideTest` yang sudah ada. Tidak dicoba di emulator |
| 4. App dimatikan paksa setelah lanjut | Kartu pemulihan muncul, 0,62 km jadi 0,61 km (3 detik hilang) |
| 12. GPS dan sensor setelah lanjut | GPS menyala, lalu mati setelah simpan. Sensor BLE tidak dicoba |

- Juga dicoba: lanjut dua kali, tombol Kembali tepat setelah lanjut, Buang, 320 dp huruf 130%, posisi mendatar. Tidak ada crash atau ANR di logcat.
- Code review: 4 temuan. Dua diperbaiki ([BUGS.md](BUGS.md) 2 dan 3). Dua ditolak: tombol Buang memang sudah nonaktif saat menunggu, dan dua perintah ke service selalu diproses berurutan. Memulihkan langsung sebagai RECORDING akan mengembalikan masalah timer FIT (D-346).
- Timer di file FIT dicek dengan unit test yang membaca file hasil ekspor: mulai, jeda, selesai, mulai lagi, selesai.
- Sesudah perbaikan review, kasus 1, 4, 12, lanjut dua kali, simpan, dan Buang diulang di emulator dengan build release baru. Semuanya lulus. Tema terang dan bahasa Inggris juga dilihat.
- Belum dicek: pesan gagal di layar, database yang gagal dibaca di service (hanya diperiksa dari kode), LeakCanary dan StrictMode (build debug), sensor BLE, HP fisik.

## 7. Keamanan
Tidak ada izin, komponen ter-export, input luar, jaringan, atau SQL baru. Pesan gagal bersifat umum, tanpa detail error. Poin lain di §D tidak berlaku.

## 8. Penyimpangan dari spesifikasi
Ride dipulihkan sebagai PAUSED, bukan RECORDING seperti rencana awal (D-346).

## 9. Risiko & bug yang diketahui
Lihat [BUGS.md](BUGS.md).

## 10. Cara menguji
1. Rekam ride pendek, PAUSE, lalu Selesai.
2. Ganti nama, tekan **Lanjutkan ride**. Layar ride terbuka dan merekam dari angka tadi.
3. Selesai lagi, simpan, lalu cek nama dan total di detail ride.
