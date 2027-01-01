---
Phase: phase10-beta-release
Status: done
Depends on: -
Related: D-389, D-438, D-439, D-440, [BUGS](BUGS.md), [temuan di T39.9](../../phase39-event-aplikasi/T39.9-uji-menyeluruh/BUGS.md)
---

# Feature Report — T10.24: Backup ke file tidak rusak saat halamannya ditinggal

**Tanggal:** 2027-01-02
**Branch:** `feature/T10.24-backup-ditinggal`
**Status:** Menunggu persetujuan pemilik

## 1. Ringkasan
Backup ke file tetap selesai walaupun halamannya ditinggal, dan file yang tidak selesai dihapus. Dengan 500 ride, backup makan 4 sampai 5 detik di emulator, dari 32 sampai 37 detik.

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `CreateBackupUseCase`, `FileBackupStatus` | Satu instance dengan scope sendiri. Halaman hanya mengikuti statusnya. Berhenti saat ride dimulai, sama seperti backup Google Drive |
| Domain (`:core`) | `BackupWriter` | File ditulis per 64 KB, dulu per 512 byte |
| Domain (`:core`) | `BackupWriter.hasSpace` | Ruang kosong dicek sebelum mulai, aturannya dipakai bersama Google Drive (D-440) |
| Domain (`:core`) | `BackupError.BROKEN_FILE_LEFT`, `PHONE_FULL` | Backup gagal dan filenya tidak bisa dihapus, dan HP hampir penuh |
| Data (`:data`) | `RoomBackupDatabase` | `VACUUM` pada salinan berjalan tanpa jurnal |
| Platform (`:platform`) | `AndroidBackupFiles` | Menghapus dokumen yang tidak selesai, dan menghitung ruang yang sungguh kosong |
| Presentation (`:feature-settings`) | `BackupViewModel`, `BackupScreen` | Banner selama backup berjalan. Restore dari Google Drive menunggu backup yang masih jalan |

Aturan hapus: file yang sudah mulai ditulis dihapus kalau gagal. File yang belum disentuh hanya dihapus kalau kosong, jadi backup lama yang dipilih untuk ditimpa tidak hilang saat backup ditolak.

Tanggal "Backup terakhir" hanya dicatat untuk backup yang selesai.

## 3. Kecepatan
Diukur dari file dibuat sampai tulisan terakhir. Build release, emulator Android 17, 504 ride, file 32 MB.

| | Tanpa kata sandi | Dengan kata sandi |
|---|---|---|
| Sebelum | 31,7 dan 33,3 detik | 36,9 detik |
| `VACUUM` tanpa jurnal | 3,9 dan 4,1 detik | 5,8 detik |
| Ditambah tulisan 64 KB | 3,5 dan 3,7 detik | 5,4 detik |

`VACUUM` sendiri turun dari 32 detik ke 0,23 detik, dan tulisannya dari 162 MB ke 76 MB. CPU-nya hampir sama, jadi dulu waktunya habis menunggu penyimpanan. Backup Google Drive dan salinan pengaman sebelum restore memakai kode yang sama.

Jurnal hanya berguna untuk memulihkan file yang prosesnya terputus. Salinan ini dibuang kalau tidak selesai, jadi jurnalnya tidak pernah dipakai (D-439).

## 4. Dependency baru
Tidak ada.

## 5. Resource & siklus hidup
| Resource | Diakuisisi | Dilepas | Diverifikasi dengan |
|---|---|---|---|
| Dokumen yang ditulis | `CreateBackupUseCase.open` | `use { }`, juga saat ride dimulai | `BackupUseCasesTest` |
| Folder kerja | `BackupWriter` | `finally` | `BackupUseCasesTest`, emulator |
| Scope aplikasi | Satu, tanpa pekerjaan kalau tidak ada backup | Bersama proses | Dibaca di `UseCaseModule` |

Tidak ada wakelock, foreground service, atau kerja latar.

## 6. Hasil testing
- `./gradlew ktlintCheck detekt lint test koverVerify :app:assembleDebug`: BUILD SUCCESSFUL, 2.114 test, 0 gagal, 2 dilewati. Sebelum task ini 2.107.
- Tujuh test baru, enam terlihat gagal dulu. Yang ketujuh menguji antarmuka yang baru ada.
- Test perangkat `:data` untuk backup dan restore: 4 lulus. Ditambah pemeriksaan bahwa nomor kontak darurat tidak tersisa di byte mana pun di file.
- Code review: 7 temuan, dicek satu per satu ke kode. Satu diperbaiki, enam tidak diubah dengan alasan ([BUGS](BUGS.md) R1 sampai R7).

Uji emulator Android 17, build release, 504 ride. Tiga kasus pertama memakai database yang ditambah 250 MB pengisi supaya backup cukup lama untuk disela.

| Kasus | Hasil |
|---|---|
| Halaman ditinggal, lalu dibuka lagi | Banner "Sedang diproses…", lalu "Backup dibuat berisi 504 ride." |
| Tombol Home di tengah backup | Selesai. Hasilnya tampil saat app dibuka |
| Ride dimulai di tengah backup | Ride merekam, file dan folder kerja hilang. Setelah ride, halaman menulis "Backup dan restore tidak bisa selama ride. Coba lagi setelah ride selesai." |
| Sisa penyimpanan 120 MB | "Penyimpanan HP hampir penuh. Kosongkan sebagian, lalu coba lagi." Tidak ada file tertinggal, app tetap jalan |
| Sisa penyimpanan 400 MB | Backup selesai |
| Isi file dibandingkan dengan database yang dipakai | 30 tabel sama persis, kecuali catatan waktu backup terakhir |
| Backup dengan kata sandi, data app dihapus, lalu restore | 30 tabel sama persis, 504 ride |

Kasus 1 sampai 3 dicoba sebelum pemeriksaan ruang kosong dan perbaikan dari code review ditambahkan. Bagian yang diuji di situ tidak berubah. Tidak ada crash di app.

## 7. Keamanan
- **Kontak darurat:** `VACUUM` tetap dijalankan, jadi sisa nomor yang sudah dihapus tidak ikut (SEC-BK-01).
- **Kata sandi:** tetap dihapus dari memori setelah dipakai (SEC-BK-02).
- **Hapus file:** hanya alamat yang baru dipilih pengguna di pemilih file Android.
- Tidak ada komponen, izin, jaringan, atau rahasia baru.

## 8. Tampilan
- Selama backup berjalan, tulisan "Sedang diproses… biarkan app tetap terbuka." ada di banner biru di atas. Dulu teks abu-abu di paling bawah, dan tidak terlihat kalau halaman dibuka lagi.
- Pesan saat ride diubah dari "Selesaikan ride yang sedang berjalan dulu.", karena sekarang bisa muncul setelah ridenya selesai.
- Satu pesan baru: "Backup tidak selesai. Hapus filenya sendiri, isinya tidak bisa di-restore." Pesan HP hampir penuh memakai kalimat yang sudah ada di Google Drive.

## 9. Risiko & batas yang diketahui
- App yang ditutup paksa atau dimatikan Android di tengah backup masih bisa meninggalkan file rusak.
- Belum dicoba di HP fisik, dan belum ke lokasi selain folder Download.
- `VACUUM` menyimpan salinan sementara di memori, sebesar databasenya ([BUGS](BUGS.md) nomor 1). Kode lama.

## 10. Cara menguji
**Setelan → Backup & export data → Buat atau buka file backup → Buat backup**, pilih lokasi, lalu langsung tekan kembali. Buka lagi halamannya.
