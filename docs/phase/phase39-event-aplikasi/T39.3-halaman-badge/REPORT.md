---
Phase: phase39-event-aplikasi
Status: done
Depends on: [T39.2](../T39.2-mesin-badge/REPORT.md)
Related: D-377, D-378, D-385, D-386, D-387, D-388, D-389, [BUGS](BUGS.md)
---

# Feature Report — T39.3: Halaman Badge dan Paspor

**Tanggal:** 2027-01-01
**Branch:** `feature/T39.3-halaman-badge`
**Status:** Diterima pemilik 2027-01-01

## 1. Ringkasan
Badge dan streak sekarang terlihat di app.

- **Beranda:** api dan angka streak di kanan atas. Menyala kalau minggu ini sudah ada ride, abu-abu kalau belum, dan hilang kalau streak 0. Ketuk untuk membuka lembar streak.
- **Riwayat:** satu baris "Badge" dengan tiga medali terbaru di kartu Bulan ini.
- **Halaman Badge:** jumlah badge, stempel, dan streak, tiga badge terbaru, kartu streak, kartu Paspor, lalu semua badge per kelompok. Tiap medali bisa diketuk: syarat, tanggal dan ride yang memberinya, dan jarak ke badge berikutnya.
- **Halaman Paspor:** posisi di peta Indonesia, jarak ke kota berikutnya, dan 63 stempel.
- **Hapus ride:** lembar konfirmasi menyebut badge yang ikut hilang.

![Hasil](hasil.png)

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `BadgeOverview`, `BadgeSlot`, `BadgeShelf`, `ObserveBadgesUseCase` | Isi halaman dari ride dan badge tersimpan, ikut berubah saat datanya berubah |
| | `PassportProgress`, `markedWeeks` | Posisi di rute Paspor, dan tanda tujuh minggu terakhir |
| | `BadgeBook.lostWith` | Badge yang hilang kalau sebuah ride dihapus |
| Data (`:data`) | `BadgeDao`, `BadgeRepositoryImpl` | Dua query yang dipantau. Skema tetap v21 |
| Presentation (`:feature-history`) | `BadgesScreen`, `BadgeDetailSheet`, `PassportScreen`, `StreakSheet`, `BadgesViewModel` | Layar baru |
| | `HistoryScreen`, `ActivityDetailScreen` | Baris Badge, dan lembar hapus |
| Presentation (`:feature-ride`) | `HomeScreen` | Tempat untuk angka streak. Isinya dipasang dari `:app`, jadi modul fitur tetap tidak saling bergantung |
| `:ui-common` | `Medal`, `Stamp`, `MedalArt`, `MedalColors` | Medali dan stempel digambar dengan kode. Font Outfit pindah ke sini dari `:feature-training` |
| | `RideCompBottomSheet` | Pilihan tombol tutup yang tetap di bawah saat isinya digulir |

## 3. Dependency baru
Tidak ada.

## 4. Resource & siklus hidup
Tidak ada GPS, BLE, wakelock, atau service baru. Pemantauan database berhenti 5 detik setelah layar ditinggalkan.

## 5. Checklist kode
- Dependency rule, penamaan, token ukuran dan warna, string dua bahasa, preview, `collectAsStateWithLifecycle`: ya.
- Tidak ada `!!`, magic number, catch kosong, atau scope baru.
- `BadgesViewModel` adalah `ViewModel` biasa, ditandai `RULE-EXCEPTION`. Lihat bagian 8.

## 6. Hasil testing
- `./gradlew ktlintCheck detekt lint test koverVerify assembleDebug`: BUILD SUCCESSFUL, 1.870 test, 0 gagal, 2 dilewati. Sebelum task ini 1.837.
- Code review: 11 temuan, 7 diperbaiki dan 4 tidak diubah. Tiga masalah lain ditemukan saat membaca ulang dan diperbaiki ([BUGS](BUGS.md) R1 sampai R12).
- Test perangkat `:data` di emulator Android 17: 58 lulus, termasuk satu test baru. Satu test lama sempat gagal dan diperbaiki ([BUGS](BUGS.md) nomor 1).
- Test perangkat `:ui-common` dan `:feature-training`: 5 dari 14 gagal di Android 17 karena Espresso, di test yang tidak disentuh task ini ([BUGS](BUGS.md) nomor 2).

Uji emulator, build debug dengan 62 ride buatan kecuali disebut lain:

| Kasus | Hasil |
|---|---|
| Beranda, lembar streak, Riwayat, Badge, detail, Paspor | Sesuai mockup, tema gelap dan terang |
| Satu ride saja, minggu ini belum ride, dan sudah sampai Merauke | Angka dan kalimatnya benar |
| Layar 320 dp, lalu ditambah teks 200 % | Terbaca. Logo, nama badge, dan label hari yang patah sudah diperbaiki |
| Layar 360 × 640 dp | Ride pertama di Riwayat masih terlihat tanpa menggulir (T10.22). Persen baterai tetap ada di teks 130 % |
| Dua id badge rusak di database | App terbuka biasa, id itu tidak dihitung |
| Hapus ride yang menurunkan Desember dari 3 ke 2 tantangan | Lembar menyebut "Desember 2026 (3 dari 3)", dan hanya tingkat itu yang hilang |
| Layar mendatar | Medali tidak lagi membesar |
| Hapus ride ketiga di hari yang sama | Lembar menyebut "Tiga kali sehari", dan hanya badge itu yang hilang |
| Rekam ride 1,56 km dengan GPS simulasi, build release | Streak 1, badge Ride pertama dan Tahun Baru muncul di halaman |
| Rekam 66 detik dengan 62 ride tersimpan, query database dicatat | Query badge 0. Ada 12 penulisan ride selama itu, jadi tanpa D-388 badge dihitung ulang 12 kali |
| Gulir di build release, satu ride | Frame tersendat: Badge 4,9 %, Paspor 6,1 %, pembanding Setelan 4,3 % |
| Buka-tutup semua layar tiga kali | Tidak ada laporan LeakCanary, pelanggaran StrictMode, atau crash. Tidak ada service yang tertinggal |

APK release arm64 17,3 MB, naik 0,1 MB.

## 7. Keamanan
- Poin 1–13: tidak ada input luar, komponen, izin, jaringan, file, PendingIntent, SQL mentah, rahasia, dependency, atau fitur debug baru.
- Data: layar hanya memakai ringkasan ride. Query yang dipantau tidak membaca posisi GPS. Peta Paspor berupa gambar di app, jadi lokasi pengguna tidak dipakai dan tidak dikirim.
- Android Lint Security: 0 temuan.

## 8. Penyimpangan dari spesifikasi
- Lembar hapus ride yang menyebut badge tidak ada di mockup. Disetujui di rencana task (D-387).
- Jarak di badge dan Paspor selalu km dan meter, juga untuk pengguna mil (D-385).
- `BadgesViewModel` tidak memakai `UdfViewModel` (D-388). Dengan itu database terus dibaca di belakang layar ride. Disetujui pemilik 2027-01-01.

`13-UI-SCREENS.md` dan rencana fase diperbarui.

## 9. Risiko & batas yang diketahui
- Kelancaran dengan 500 ride dan di HP low-end belum diukur. Masuk T39.9.
- Di layar 320 dp, lebar sentuh tiap medali sekitar 41 dp, di bawah anjuran 48 dp.
- Uji build release dilakukan sebelum perbaikan code review. Perbaikannya diuji di build debug.
- Lembar hapus menyebut badge yang hilang, tapi belum menyebut streak yang ikut turun.
- Halaman Rekor mematahkan kata di layar 320 dp dengan teks 200 %. Sudah begitu sebelum task ini ([BUGS](BUGS.md) nomor 3).
- Misi, event, dan badge daerah muncul di halaman Badge saat task-nya dikerjakan. Buka medali dan kartu share badge ada di T39.4.

## 10. Cara menguji
1. Buka app yang sudah punya ride. Angka api muncul di kanan atas Beranda kalau streak masih berjalan. Ketuk.
2. Buka Riwayat, ketuk baris **Badge**.
3. Ketuk satu medali berwarna dan satu medali abu-abu.
4. Ketuk kartu **Paspor Nusantara**.
5. Buka satu ride, ketuk **Hapus aktivitas**, baca lembarnya, lalu **Batal**.
