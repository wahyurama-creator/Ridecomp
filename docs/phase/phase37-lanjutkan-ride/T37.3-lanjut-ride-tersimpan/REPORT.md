---
Phase: phase37-lanjutkan-ride
Status: menunggu diterima pemilik
Depends on: T37.2 (lanjutkan dari ringkasan)
Related: T37.4 (aturan Strava)
---

# Feature Report — T37.3: Lanjutkan ride yang sudah disimpan

**Tanggal:** 2026-12-31
**Branch:** `feature/T37.3-lanjut-ride-tersimpan`
**Status:** Menunggu diterima pemilik

## 1. Ringkasan
Detail ride punya titik tiga berisi **Lanjutkan ride ini**, dengan satu konfirmasi. Tombolnya hanya ada untuk ride terakhir, paling lama 12 jam setelah disimpan, dan saat tidak ada ride lain yang berjalan atau belum disimpan. Ride lama yang dibuka lagi tidak bisa dibuang. Kartu kuning di Beranda diganti dengan kartu bergaya "Ride terakhir", juga untuk ride biasa, dan tombol Lanjutkan di sana langsung merekam. Dua crash lama karena izin lokasi ikut diperbaiki ([BUGS.md](BUGS.md) #8 dan #9).

![Menu, konfirmasi, jeda, ringkasan, Beranda untuk ride yang dibuka lagi, Beranda untuk ride biasa](hasil.png)

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `ObserveCanContinueRideUseCase`, `ContinueSavedRideUseCase` | Syarat tombol, lalu buka lagi dan lanjutkan. Syarat dan izin lokasi dicek saat ditekan |
| Domain (`:core`) | `Activity.isReopened`, `LiveRide.isReopened` | Ride belum selesai yang punya `ended_at` |
| Domain (`:core`) | `RideRecorder`, `HandleRecoveredRideUseCase` | Menolak Buang untuk ride yang dibuka lagi. Lanjutkan dari Beranda langsung menjalankan `RESUME` (D-351) |
| Domain (`:core`) | `ObserveGpsStatusUseCase` | Ride tanpa GPS juga memerlukan izin lokasi (D-350) |
| Domain (`:core`) | `ExportFitUseCase` | File FIT darurat (baterai ≤ 5 %) memakai akhir yang baru, bukan `ended_at` lama |
| Domain (`:core`) | `ContinueFinishedRideUseCase` | Menunggu rekaman jalan dipindah ke sini, dipakai ringkasan dan detail ride |
| Data (`:data`) | `ActivityAnalysisRepository.reopen` | Status `paused`, tanjakan GPS, analisis diulang, file FIT lama dihapus |
| Data (`:data`) | `ActivityDao` | Hasil analisis dan ekspor hanya ditulis ke ride yang sudah disimpan |
| Platform (`:platform`) | `RecordingService` | Berhenti tanpa crash kalau sistem menolak service lokasi |
| Presentation | `PreRideViewModel` | Indoor tanpa izin lokasi tidak bisa mulai |
| Presentation | `ActivityDetailViewModel`, `HomeViewModel` | Pindah ke Beranda kalau rekaman gagal jalan. Hapus dan Upload tidak bekerja selama ride dibuka lagi. Tanpa izin lokasi, tombol di kartu Beranda mati |
| Presentation | `ActivityDetailScreen`, `RideScreen`, `SummaryScreen`, `HomeScreen` | Menu, konfirmasi, pesan gagal, Buang disembunyikan, kartu Beranda |
| UI bersama (`:ui-common`) | `BigButtonStyle` | `RAISED` baru. `WARN` dan `WARN_OUTLINE` dihapus karena tidak terpakai lagi |
| App (`:app`) | `RideCompNavHost`, `UseCaseModule`, `DataModule` | Navigasi dan DI |

## 3. Dependency baru
Tidak ada. Skema database tidak berubah.

## 4. Resource & siklus hidup
Tidak ada resource baru. Setelah lanjut, `dumpsys` menunjukkan GPS, foreground service, dan wakelock aktif. Setelah simpan, ketiganya mati.

## 5. Checklist kode
Tanpa `!!`, magic number, atau teks di luar `strings.xml` (Indonesia dan Inggris). Jalur pemulihan tetap satu. Ada satu `shortcut:` di `ObserveCanContinueRideUseCase`: ride yang terkirim atau antre ke Strava ditolak sampai T37.4.

## 6. Hasil testing
- 21 unit test dan 1 test database baru. Tujuh belas unit test gagal dulu sebelum kodenya ditulis, begitu juga dua test lama yang diubah untuk D-351. Empat test ViewModel dan test database ditulis bersama kodenya.
- `./gradlew ktlintCheck detekt lint test koverVerify :app:assembleRelease`: BUILD SUCCESSFUL, diulang setelah perbaikan dari code review dan setelah tiga perbaikan terakhir (1.643 test, 0 gagal).
- Di emulator: `RideCompDatabaseTest` dan `RideCompMigrationTest`, 26 test, 0 gagal.
- Emulator Android 17, build release, GPS simulasi:

| Kasus di rencana | Hasil |
|---|---|
| 1. Lanjut dari tempat lain | Lanjut dari 0,31 km tanpa lompatan. Di peta, perpindahan selama berhenti tergambar putus-putus dan tidak masuk jarak |
| 4. App dimatikan paksa setelah lanjut | Kartu Beranda muncul: 0,35 km dan 1:16, sama seperti sebelum dimatikan (ride sedang dijeda) |
| 5. Buang tidak ada di mana pun | Tidak ada di jeda, ringkasan, dan Beranda. `:core` juga menolak (unit test) |
| 6. Dibuka lagi, langsung disimpan | Jarak 0,46 km dan tanjakan 0 m tetap. Waktu bergerak 1:36 jadi 1:41, rata-rata 17,3 jadi 16,5, waktu total 6:01 jadi 7:56 (D-348) |
| 7. Rekor tidak dobel | Tiga rekor, masing-masing sekali. Segmen dan beban latihan: analisis diulang dari nol (unit test dan test database) |
| 8. Lebih dari 12 jam, bukan ride terakhir | Menu hilang pada 13 jam, ada pada 11 jam. Hilang juga setelah ada ride baru |
| 9. Jam HP dimundurkan | Menu hilang, tidak crash |
| 11. Backup saat ride dibuka lagi | Backup menyalin seluruh database, jadi ride ikut. Dicek dari kode, tidak dicoba |
| 12. GPS dan sensor | Lihat §4. Sensor BLE tidak dicoba |
| Tanpa izin lokasi (tambahan) | Sebelum diperbaiki: crash. Sesudah: pesan di detail ride dan ride tetap tersimpan; di Beranda Lanjutkan dan Simpan mati, Buang ride biasa tetap jalan. Setelah izin diberikan lewat Setelan HP, tombolnya aktif tanpa membuka ulang app |

- Setelah perbaikan dari code review, alur utama diulang di emulator: lanjut dari titik tiga, lanjut dari ringkasan, lalu Lanjutkan dan Simpan dari kartu Beranda. Semua lolos.
- Tiga perbaikan terakhir (BUGS #4, #8, #9) diuji di emulator dengan build release. Tidak ada crash atau ANR di logcat:

| Kasus | Hasil |
|---|---|
| Indoor tanpa izin lokasi | GPS "Belum diizinkan", tombol mulai mati, ditekan pun tidak terjadi apa-apa |
| Indoor dengan izin lokasi | Merekam, dan app tidak meminta GPS sama sekali |
| Izin dicabut saat merekam | Tidak crash, service berhenti. Layar terakhir 0,44 km dan 1:18, di kartu Beranda 0,43 km dan 1:16 (data ditulis tiap 5 detik). Lanjutkan dan Simpan mati sampai izin diberikan lagi |
| Lanjutkan dari Beranda, ride biasa | Langsung merekam dari 0,43 km, disimpan 0,50 km |
| Lanjutkan dari Beranda, ride yang dibuka lagi | Langsung merekam dari 0,54 km, tanpa Buang, disimpan 0,58 km, satu ride di Riwayat |
| Alur biasa | Mulai, jeda, lanjut, lanjut dari ringkasan, simpan. Simpan dan Buang dari kartu Beranda tetap jalan. Setelah simpan tidak ada GPS, service, atau wakelock |

- Kasus 2 (lap) dan 3 (workout) memakai jalur T37.2 dan tidak diulang untuk ride tersimpan. Kasus 10 (antrean Strava) dikerjakan di T37.4; sekarang menunya disembunyikan.
- Juga dicoba: Batal di konfirmasi, lanjut dua kali, Simpan dari kartu Beranda, Buang ride biasa, halaman yang dibiarkan terbuka sampai lewat 12 jam (muncul pesan, ride tidak berubah), 320 dp huruf 130 %, tema terang, Inggris, mendatar. Tidak ada crash atau ANR di logcat.
- Belum dicek: tanjakan dari data medan di emulator (hanya unit test dan test database), pindah ke Beranda saat rekaman gagal jalan (hanya unit test), LeakCanary dan StrictMode (build debug), sensor BLE, HP fisik.

## 7. Keamanan
Tidak ada izin, komponen ter-export, input luar, atau jaringan baru. Query baru memakai parameter Room. Log hanya memuat ID ride. Poin lain di §D tidak berlaku.

## 8. Penyimpangan dari spesifikasi
- Kasus 6 di rencana menyebut "total sama". Yang tetap sama adalah jarak dan tanjakan (D-348).
- Mockup Beranda memperlihatkan kartu latihan di bawah ride yang belum disimpan. Aturan lama dipertahankan: kartu itu disembunyikan sampai ride-nya diputuskan (T36.1).

## 9. Risiko & bug yang diketahui
Lihat [BUGS.md](BUGS.md).

## 10. Cara menguji
1. Rekam ride pendek dan simpan. Di detail ride, tekan titik tiga, **Lanjutkan ride ini**, lalu **Lanjutkan**.
2. PAUSE: tidak ada Buang. Tutup paksa app, buka lagi, dan lihat kartu di Beranda.
3. Simpan. Di Riwayat hanya ada satu ride dengan total yang baru.
