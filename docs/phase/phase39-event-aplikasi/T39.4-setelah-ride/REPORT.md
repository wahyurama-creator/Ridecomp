---
Phase: phase39-event-aplikasi
Status: in-progress
Depends on: [T39.3](../T39.3-halaman-badge/REPORT.md)
Related: D-377, D-378, D-387, D-388, D-389, D-391, D-392, D-393, D-394, [BUGS](BUGS.md)
---

# Feature Report — T39.4: Setelah ride

**Tanggal:** 2027-01-01
**Branch:** `feature/T39.4-setelah-ride`
**Status:** Menunggu review pemilik

## 1. Ringkasan
Setelah ride disimpan, app menunjukkan apa yang didapat.

- **Layar streak:** muncul sekali tiap minggu, setelah ride pertama yang dihitung.
- **Buka medali:** medali tertutup, ketuk, HP bergetar, medali berputar dan terbuka. Sampai tiga badge dibuka satu per satu, lebih dari itu sekaligus. "Nanti saja" menyimpannya di halaman Badge.
- **Sedikit lagi:** satu target terdekat yang sudah tercapai 70 % atau lebih, di dua layar itu dan di detail ride terbaru.
- **Sekali setelah update:** "Kamu sudah punya 29 badge", dihitung dari ride lama.
- **Kartu share badge dan stempel:** Story dan Kotak. Dibuka dari medali yang baru terbuka, detail badge, atau stempel di halaman Paspor.
- **Hapus ride:** lembarnya juga menyebut streak yang turun, misalnya "Streak turun dari 12 ke 11 minggu."

![Hasil](hasil.png)

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `GetRideRewardsUseCase`, `OpenBadgesUseCase`, `MarkStreakShownUseCase` | Apa yang ditunjukkan setelah ride, dan tandanya |
| | `ObserveBadgeSummaryDueUseCase`, `MarkBadgeSummaryShownUseCase` | Ringkasan sekali setelah update, tidak pernah saat ride berjalan |
| | `BadgeOverview.almostThere`, `unopened` | Target terdekat dan badge yang belum dibuka |
| Data (`:data`) | `BadgeDao`, `BadgeRepositoryImpl` | Memakai kolom `opened_at` yang sudah ada dan dua kunci setelan. Skema tetap v21 |
| Presentation (`:feature-history`) | `RewardsScreen`, `BadgeSummaryScreen`, `BadgeShareSheet`, `BadgeShareCard`, `AlmostThereCard` | Layar baru |
| | `BadgesScreen`, `PassportScreen`, `ActivityDetailScreen` | Kartu "belum dibuka", share, dan "Sedikit lagi" |
| | `CardPng`, `CardCapture` | Pembuat gambar, sekarang dipakai bersama Year in Ride |
| `:ui-common` | `RideCompBottomSheet`, `MedalArts.Closed`, `OutfitFont` | Tombol aksi di lembar, medali tertutup, font bersama |
| `:app` | `RideCompNavHost` | Dua rute baru, layar penuh tanpa menu bawah |

## 3. Dependency baru
Tidak ada.

## 4. Resource & siklus hidup
Tidak ada GPS, BLE, wakelock, alarm, atau service baru. Gambar kartu dibuat hanya saat Bagikan diketuk. Animasi medali jalan sekali, 0,68 detik, dan tidak jalan kalau animasi HP dimatikan.

## 5. Checklist kode
- Dependency rule, penamaan, token, string dua bahasa, preview, `collectAsStateWithLifecycle`: ya.
- Tidak ada `!!`, magic number, catch kosong, atau scope baru.
- `BadgeSummaryViewModel` adalah `ViewModel` biasa dengan alasan yang sama seperti D-388, ditandai `RULE-EXCEPTION`.

## 6. Hasil testing
- `./gradlew ktlintCheck detekt lint test koverVerify assembleDebug`: BUILD SUCCESSFUL, 1.898 test, 0 gagal, 2 dilewati. Sebelum task ini 1.870.
- Code review: 10 temuan, dicek satu per satu ke kode. Dua benar dan diperbaiki, delapan tidak diubah dengan alasan ([BUGS](BUGS.md) R1 sampai R10).
- Test perangkat `:data` di emulator Android 17: 60 lulus, dua di antaranya baru.
- Lima perubahan sengaja di kode `:core` masing-masing membuat test yang tepat gagal.

Uji emulator dengan ride simulasi:

| Kasus | Hasil |
|---|---|
| Simpan ride pertama minggu ini, 58 ride lama | Detail ride terbuka, lalu layar streak "12 minggu beruntun", lalu medali Tahun Baru |
| Simpan, lalu langsung tekan kembali | Tidak ada layar yang muncul. Halaman Badge menulis "1 badge belum dibuka" |
| Lima badge belum dibuka | Terbuka bersamaan, lalu kembali ke halaman Badge |
| "Nanti saja" | Kembali ke detail ride, badge menunggu |
| Bagikan, Story dan Kotak, medali dan stempel | Kartu sesuai mockup, file PNG masuk ke lembar share Android |
| Ringkasan setelah update, Indonesia dan Inggris | Muncul sekali. Sempat terbuka dua kali, sudah diperbaiki ([BUGS](BUGS.md) nomor 1) |
| Hapus ride | Lembar menyebut "Tahun Baru" dan "Streak turun dari 12 ke 11 minggu." |
| Tema terang, layar mendatar, 320 dp dengan teks 200 %, bahasa Inggris | Semua isi terjangkau, sebagian dengan menggulir |
| Bagikan, tutup lembarnya, lalu buka lagi | Tidak membagikan sendiri, dan tombolnya jalan lagi |
| HP diputar dan ukuran layar diubah saat layar streak terbuka | Layarnya tetap di tempat |
| Animasi HP dimatikan | Medali langsung terbuka |
| Rekam 59 detik dengan 58 ride tersimpan, query dicatat | Query badge 0 |
| Animasi medali di build release, GPU Mac | 1 sampai 4 dari sekitar 40 frame tersendat. Gulir Setelan di emulator yang sama 3 sampai 5 % |

Tidak ada crash atau pelanggaran StrictMode di log yang diperiksa. APK release arm64 17,3 MB, sama dengan T39.3.

## 7. Keamanan
- Poin 1–13: tidak ada input luar, komponen, izin, jaringan, PendingIntent, SQL mentah, rahasia, atau dependency baru.
- Gambar dibagikan lewat FileProvider yang sudah ada dan file di cache. Kartu berisi nama badge, syarat, dan tanggal, tanpa posisi atau rute. Kartu badge sepeda memuat nama sepeda.
- Android Lint Security: 0 temuan.

## 8. Penyimpangan dari spesifikasi
Tidak ada di luar rencana yang disetujui. Keputusan kecil yang diambil saat mengerjakan: D-391 sampai D-394.

## 9. Risiko & batas yang diketahui
- Getaran belum pernah dirasakan di HP. Emulator tidak bergetar.
- Kelancaran di HP low-end dan dengan 500 ride belum diukur. Masuk T39.9.
- Layar streak tidak muncul untuk ride hari Minggu yang baru disimpan setelah tengah malam. Streaknya tetap dihitung.
- Mengetuk satu medali tertutup di halaman Badge membuka semua badge yang belum dibuka, mulai dari yang paling lama.
- Ketuk dua kali sangat cepat bisa melewati satu medali. Medali itu menunggu di halaman Badge.
- Di layar mendatar, baris hari di layar streak perlu digulir.

## 10. Cara menguji
1. Update app yang sudah punya ride, buka Beranda. Ringkasan badge muncul sekali.
2. Rekam ride lebih dari 1 km, lalu simpan. Tunggu beberapa detik di detail ride.
3. Ketuk medalinya, lalu **Bagikan**, pilih Story atau Kotak.
4. Ulangi dengan **Nanti saja**, lalu buka Riwayat → **Badge** → kartu "belum dibuka".
5. Buka ride itu, ketuk **Hapus aktivitas**, baca lembarnya, lalu **Batal**.
