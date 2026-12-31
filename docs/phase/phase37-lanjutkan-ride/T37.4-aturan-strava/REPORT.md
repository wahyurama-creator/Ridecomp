---
Phase: phase37-lanjutkan-ride
Status: menunggu diterima pemilik
Depends on: T37.3 (lanjutkan ride yang sudah disimpan), phase05-strava (upload)
Related: T37.5 (uji menyeluruh dan panduan)
---

# Feature Report — T37.4: Aturan Strava

**Tanggal:** 2026-12-31
**Branch:** `feature/T37.4-aturan-strava`
**Status:** Menunggu diterima pemilik

## 1. Ringkasan
Ride yang sudah terkirim atau antre ke Strava sekarang bisa dilanjutkan (D-342). Kalau ride sudah di Strava, konfirmasinya menyebut dua langkah yang harus dilakukan setelah simpan. Setelah disimpan lagi, detail ride menampilkan kartu **Strava masih versi lama** dengan jarak dan waktu di Strava dibandingkan dengan di RideComp (D-345), **View on Strava**, dan **Upload lagi**.

![Konfirmasi, kartu, aktivitas lama belum dihapus, sedang diproses Strava, tema terang 320 dp huruf 130 %](hasil.png)

| Keadaan | Yang terjadi |
|---|---|
| Sudah di Strava | Tidak dikirim ulang sendiri, menunggu Upload lagi |
| Masih antre | Ditahan selama ride berjalan, versi lengkapnya terkirim setelah disimpan (D-352) |
| Sedang dikirim saat ride dilanjutkan | Yang terkirim tercatat sebagai versi lama, kartunya muncul |
| Upload lagi, yang lama belum dihapus | Kalau Strava menjawab duplikat, kartu tetap ada dengan pesan merah. Kalau Strava menerimanya, ada dua aktivitas (BUGS #5) |
| Upload lagi berhasil | Kartu hilang, View on Strava membuka aktivitas baru |
| Versi baru sedang dikirim | Titik tiga hilang sementara |

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `StravaUpload.sent`, `SentRide`, `isOutdated` | Jarak dan waktu bergerak versi yang ada di Strava. Berbeda dari ride sekarang berarti versi lama (D-353) |
| Domain (`:core`) | `ProcessStravaUploadsUseCase` | Melewati ride yang belum selesai, mencatat versi yang terkirim, dan mengenali duplikat dari aktivitas yang sama |
| Domain (`:core`) | `QueueStravaUploadUseCase` | Boleh mengirim ulang kalau Strava masih versi lama |
| Domain (`:core`) | `ObserveCanContinueRideUseCase` | `shortcut:` dari T37.3 dihapus. Hanya menolak selama versi baru sedang dikirim |
| Data (`:data`) | skema v19, `MIGRATION_18_19`, `StravaUploadMapper` | Dua kolom di `strava_uploads`, diisi untuk ride yang sudah terkirim |
| Presentation | `ActivityDetailUiState`, `ActivityDetailScreen`, `StravaOutdatedCard` | Konfirmasi dua langkah dan kartu baru. Baris Strava di daftar ekspor disembunyikan selama kartu tampil |
| Platform (`:platform`) | `StravaJson` | Aktivitas yang sudah dihapus di Strava mengakhiri kiriman, tidak macet di "diproses" (BUGS #6) |
| App (`:app`) | `UseCaseModule` | DI |

## 3. Dependency baru
Tidak ada. Izin Strava tetap `activity:write`.

## 4. Resource & siklus hidup
Tidak ada resource baru. Antrean Strava tetap hanya jalan selama app terbuka (BAT-05).

## 5. Checklist kode
Tanpa `!!`, magic number, atau teks di luar `strings.xml` (Indonesia dan Inggris). Migrasi eksplisit dengan test (DATA-02). Satu `shortcut:` di `ProcessStravaUploadsUseCase`, lihat BUGS #1.

## 6. Hasil testing
- 10 unit test dan 1 test migrasi database baru, 2 test lama diubah. Sebelas di antaranya gagal dulu sebelum kodenya ditulis. Test SQL migrasi dan test migrasi database ditulis bersama kodenya.
- `./gradlew ktlintCheck detekt lint test koverVerify :app:assembleRelease`: BUILD SUCCESSFUL, 1.653 test, 0 gagal.
- Test database di emulator (seluruh `:data`): 51 test, 0 gagal.
- Emulator Android 17. Build release untuk update database dan alur tanpa Strava, build debug dengan data Strava tiruan dalam mode pesawat untuk sisanya. Tidak ada yang dikirim ke Strava sungguhan.

| Kasus | Hasil |
|---|---|
| Update dari versi sebelumnya (skema 18 ke 19) | Ride tetap ada dengan angka yang sama: 0,17 km, 0:31 |
| Tanpa akun Strava | Konfirmasi biasa, tidak ada kartu |
| Sudah di Strava | Konfirmasi dua langkah. Setelah lanjut dan simpan, kartu: 0,39 km 1:09 di Strava, 0,76 km 2:18 di RideComp |
| View on Strava | Membuka `strava.com/activities/900`, dan 901 setelah versi baru tercatat |
| Upload lagi tanpa internet | "Menunggu internet; dikirim otomatis", angka lama tetap tersimpan, bertahan setelah app dimatikan paksa |
| Aktivitas lama belum dihapus | Pesan merah, Upload lagi aktif |
| Kiriman ditolak, sedang diproses | Pesan merah; tombol mati selama diproses |
| Akun Strava tidak terhubung | "Hubungkan akun Strava dulu", tombol membuka setelan Strava |
| Upload otomatis, masih antre, lalu dilanjutkan | Tetap antre selama merekam dan setelah disimpan, tidak ada kartu |
| 320 dp huruf 130 %, tema terang, Inggris, mendatar | Tidak ada teks terpotong. Mendatar harus digulir |

- Tidak ada crash, ANR, pelanggaran StrictMode, atau kebocoran di LeakCanary.
- Hanya lewat unit test: hasil kiriman yang berhasil, duplikat, aktivitas yang sudah dihapus, dan ride yang dilanjutkan saat filenya sedang dikirim. Perbaikan BUGS #6 dibuat setelah uji emulator.
- **Belum dicek: Strava sungguhan.** [Dokumentasi upload Strava](https://developers.strava.com/docs/uploads/) menyebut duplikat ditolak, tetapi tidak menjelaskan cara mengenalinya, atau apakah kiriman ulang diterima setelah aktivitas lama dihapus. Pengguna di [forum Strava](https://communityhub.strava.com/developers-api-7/how-does-strava-filter-duplicate-activities-uploaded-from-the-same-account-11994) memberi jawaban yang berbeda-beda. Perlu dicoba sekali dengan akun pemilik sebelum rilis.

## 7. Keamanan
Tidak ada izin, komponen ter-export, atau alamat jaringan baru. View on Strava memakai alamat tetap ditambah nomor aktivitas. Tidak ada token di log. Data akun tiruan hanya ada di emulator dan tidak masuk repo.

## 8. Penyimpangan dari spesifikasi
- Rencana awal: kiriman yang antre dibatalkan. Diganti jadi ditahan (D-352), disetujui pemilik bersama rencana.
- Langkah di konfirmasi memakai `StepList` yang sudah ada, jadi tampil di dalam kotak. Di mockup tanpa kotak.

## 9. Risiko & bug yang diketahui
Lihat [BUGS.md](BUGS.md).

## 10. Cara menguji
1. Kirim ride pendek ke Strava. Di detail ride tekan titik tiga, **Lanjutkan ride ini**, lalu **Lanjutkan**.
2. Rekam sebentar dan simpan. Buka detail ride: kartunya membandingkan angka lama dan baru.
3. Tekan **Upload lagi** tanpa menghapus yang lama. Kalau Strava mengenali duplikat, muncul pesan merah.
4. Tekan **View on Strava**, hapus aktivitasnya di Strava, lalu **Upload lagi**. Kartunya hilang.
