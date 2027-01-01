---
Phase: phase39-event-aplikasi
Status: done
Depends on: [T39.3](../T39.3-halaman-badge/REPORT.md), [T39.4](../T39.4-setelah-ride/REPORT.md), [T39.6b](../T39.6b-kartu-event/REPORT.md), [T39.7](../T39.7-misi-mingguan/REPORT.md), [T39.10c](../T39.10c-template-kota/REPORT.md), [T39.11](../T39.11-streak-widget/REPORT.md), [T39.12](../T39.12-notifikasi-streak/REPORT.md), [T39.8b](../T39.8b-ramadan-lebaran/REPORT.md)
Related: D-389, D-436, D-437, [BUGS](BUGS.md)
---

# Feature Report — T39.9: Uji menyeluruh, perbaikan kecil, dan panduan

**Tanggal:** 2027-01-01
**Branch:** `feature/T39.9-uji-menyeluruh`
**Status:** Menunggu persetujuan pemilik

## 1. Ringkasan
Fase 39 lulus uji di build release. Update dari 0.14.0 dengan 500 ride lama tidak menghilangkan data, dan 60 badge siap 7 detik setelah app dibuka. Tiga temuan lama diperbaiki, dan panduan "Badge & streak" ditambahkan.

## 2. Perubahan
| Bagian | Perubahan |
|---|---|
| Baca database saat merekam | Hitungan ride dan posisi ride terakhir dibaca sekali saat ride mulai, lalu lagi setelah ride selesai. Dulu diulang tiap 5 detik (`RideController.followedAtRest`, `ObserveSavedRidesUseCase`, D-437) |
| Tanggal lengkap | "Selasa, 9 Maret 2027", tanpa nol di depan. Berlaku di kartu share, detail badge, dan pemilih tanggal (`fullDate` di `:ui-common`) |
| Pengingat harian di Latihan | Meminta izin notifikasi saat dinyalakan. Selama notifikasi diblokir, sakelarnya mati (`rememberNotificationAccess`, dipakai bersama sakelar streak, D-436) |
| Panduan | Topik **Badge & streak**, dua bahasa: streak dan minggu liburnya, misi, badge daerah, paspor, dan event |
| Draf kebijakan privasi | `docs/releases/PRIVACY.md` menyebut daftar kota dan izin mulai saat HP dinyalakan. **Situs belum diubah** |

Dependency: tidak ada yang baru di APK. `:ui-common` sekarang memakai `activity-compose` 1.13.0, library yang sudah dipakai tujuh modul lain (D-436).

Query selama 59 detik merekam, sebelum dan sesudah:

| | Sebelum | Sesudah |
|---|---|---|
| Hitung ride tersimpan | 44 | **0** |
| Posisi ride terakhir | 22 | **0** |
| Ride terakhir di Beranda, satu baris | 11 | 11 |
| Badge, misi, event, daerah | 0 | 0 |
| Semua, termasuk menulis rekaman | 347 | 268 |

Baris ride terakhir dibiarkan: kalau dijeda, ride yang dihapus selama merekam tetap tampil di Beranda.

## 3. Hasil testing
- `./gradlew ktlintCheck detekt lint test koverVerify :app:assembleDebug`: BUILD SUCCESSFUL, 2.107 test, 0 gagal, 2 dilewati. Sebelum task ini 2.102. `:app:assembleRelease` juga berhasil.
- Lima test baru di JVM dan satu di emulator (`FullDateTest`). Lima dari enam terlihat gagal dulu sebelum kodenya ditulis; yang keenam menjaga perilaku lama.
- Code review: 7 temuan, dicek satu per satu ke kode. Tidak ada yang perlu perubahan kode, alasannya di [BUGS](BUGS.md) R1 sampai R7.

Uji emulator Android 17. Kasus 1 sampai 6 memakai build release.

| Kasus | Hasil |
|---|---|
| 1. 500 ride (865.500 titik GPS) di 0.14.0 publik, lalu update | Semua baris ride, titik, sepeda, rencana latihan, dan profil sama persis. Yang berubah hanya 345 dari 4.662 angka rekor, karena memang dihitung ulang (D-365). Skema 18 ke 22, pemeriksaan database lulus |
| 2. Pertama dibuka setelah update | "Kamu sudah punya 60 badge" dalam 7 detik, 5,4 detik CPU. Setelah itu app diam |
| 3. Backup 0.14.0 dipulihkan di versi baru, app dimatikan paksa empat kali saat menghitung | 165 badge dan stempel, tidak ada yang ganda |
| 4. Ride 9 Maret di build release, event asli dengan tanda tangan asli | Kartu Ramadan muncul 8 Februari pukul 00.01 dan belum ada 7 Februari 23.55. Ride itu membuka dua badge event. Ride kedua menyelesaikan misi dan tidak menampilkan layar streak lagi |
| 5. Backup, hapus app, pasang lagi, pulihkan | Badge event dengan gambarnya, misi, streak 166 minggu, dan 32 stempel kembali, walaupun file eventnya sudah tidak ada |
| 6. Gulir halaman Badge dengan 500 ride | 3 sampai 5 % frame tersendat, yang paling lambat 22 sampai 31 ms. Halaman Riwayat 13 sampai 14 % |
| 7. Pengingat harian: ditolak, diizinkan, diblokir | Mati, menyala, lalu membuka setelan HP |
| 8. Panduan, layar 320 dp dengan huruf 130 %, bahasa Inggris | Terbaca sampai akhir |

Beban dengan 500 ride, build release:

| | Hasil |
|---|---|
| Buka app dari nol | 0,18 sampai 0,35 detik, 0,5 sampai 0,7 detik CPU |
| Buka halaman ride, termasuk "Sedikit lagi" dan peta | 0,8 detik CPU |
| Buka halaman Badge | 0,5 detik CPU |
| Diam di Beranda 20 detik | 0,02 detik CPU |
| Di latar 30 detik | 0. Tidak ada wakelock atau foreground service |

Kasus 4 memakai build release dengan satu perubahan sementara: manifest-nya dibuat bisa dibuka alat uji, karena event belum diunggah. R8 tetap aktif. Perubahan itu tidak pernah di-commit.

Tidak ada crash di log yang diperiksa.

## 4. Kasus di rencana fase
"Emulator" berarti dicoba di task ini, kecuali disebut lain.

| # | Kasus | Bukti |
|---|---|---|
| 1 | Update dengan ratusan ride lama | Emulator kasus 1 dan 2 |
| 2 | App ditutup saat menghitung | Emulator kasus 3, `BadgeUseCasesTest` |
| 3 | Satu ride memenuhi beberapa badge | Emulator kasus 4 |
| 4 | Ride dilanjutkan setelah disimpan | `BadgeUseCasesTest` |
| 5 | Ride dihapus | `BadgeUseCasesTest`, `EventBadgesTest`, `MissionUseCasesTest`. Emulator di T39.4 |
| 6 | Pulihkan backup di HP baru | Emulator kasus 3 dan 5 |
| 7, 8 | Minggu kosong di pergantian bulan, melewati Tahun Baru | `WeekStreakTest` |
| 9 | Tanpa GPS atau tanpa matahari terbit | `BadgeRulesTest` |
| 10 | Misi dipilih hari Rabu | `MissionUseCasesTest` |
| 11 | Sehari sebelum, hari pertama, terakhir, sehari setelah | Emulator kasus 4 dan T39.8b, `EventUseCasesTest` |
| 12 | Event lewat Tahun Baru | `EventUseCasesTest` |
| 13 | HP offline setelah event terunduh | `EventUseCasesTest`. Semua uji event di emulator juga berjalan dari file di HP |
| 14 | File rusak, terlalu besar, hash salah | `EventUseCasesTest`, `EventsJsonTest` |
| 15 | Dua event bersamaan | Emulator kasus 4, T39.6b, `EventUseCasesTest` |
| 16 | Event dibatalkan dari server | `EventUseCasesTest`, `EventBadgesTest` |
| 17, 18 | Editor terbuka saat event berakhir, Gayaku dari kartu event | Emulator di T39.6b |
| 19 | Ride mulai sebelum tengah malam | `EventUseCasesTest`, `EventProgressTest` |
| 20 | Event dimatikan, atau sedang merekam | `EventUseCasesTest`, `CityUseCasesTest` |
| 21 | Jenis tantangan belum dikenal | `EventsJsonTest` |
| 22 | Dua ride dalam satu minggu | Emulator kasus 4 |
| 23 | Sabtu tanpa ride, streak 0 | `RideNudgeUseCasesTest` |
| 24 | Ride pertama terlalu pendek | `RideNudgeUseCasesTest`, `BadgeRulesTest` |
| 25 | Tanjakan dituruni atau dari tengah | `SpotMatcherTest` |
| 26 | Daftar kota bertambah | `CityUseCasesTest` |

## 5. Keamanan (akhir fase)
| Pemeriksaan | Hasil |
|---|---|
| CVE dengan `scripts/osv-scan.py` | Tidak ada High/Critical. 8 temuan rendah dan sedang di alat build, sama dengan Fase 38, tidak masuk APK |
| CVE dengan `dependencyCheckAggregate` | Tidak dijalankan. Di T41.5 gagal karena server CISA menjawab 403 |
| Lisensi | `generateLicenseReport` berhasil |
| Rahasia di commit | `gitleaks`: 123 commit sejak 0.14.0, tidak ada temuan |
| Manifest release | Izin bertambah satu sejak 0.14.0: `RECEIVE_BOOT_COMPLETED` (T39.12). Dua receiver baru, `exported=false`. Komponen ter-export tetap 4 |
| Ukuran APK arm64 | 17,48 MB, dari 16,99 MB di 0.14.0 |
| Threat model | Baris event, daftar kota, dan pengingat sudah ada sejak tasknya masing-masing. Tidak ada yang baru |
| MobSF | **Belum dijalankan.** Alatnya tidak terpasang. Wajib sebelum rilis |

Review manual untuk perubahan task ini: tidak ada komponen, izin, input luar, jaringan, SQL, atau rahasia baru.

## 6. Risiko & batas yang diketahui
- **HP fisik dan HP low-end belum dicoba.** Angka di atas dari emulator di Mac, yang lebih cepat dari HP murah.
- Mengunduh event dan daftar kota dari situs belum pernah dicoba, karena keduanya belum diunggah.
- **Backup ke file yang ditinggal sebelum selesai** menyisakan file kosong atau terpotong ([BUGS](BUGS.md) nomor 1). Dengan 500 ride, menulisnya sekitar 35 detik di emulator. Kode lama, belum diperbaiki.
- 500 ride itu buatan, 15 sampai 150 menit, dan semuanya di sekitar Semarang.
- Temuan lama yang masih terbuka: T39.3 nomor 2 dan 3, T39.7 nomor 4.

## 7. Sebelum rilis
1. Atas perintah pemilik: unggah event (sekitar 25 Januari) dan daftar kota, lalu cocokkan tanggalnya sesudah sidang isbat.
2. Perbarui halaman privasi di situs dari `docs/releases/PRIVACY.md`.
3. MobSF, cek versi dependency, dan satu kiriman ulang ke Strava.
4. Catatan rilis menyebut: rekor dihitung ulang, tanjakan ride baru sekitar 12 % lebih tinggi, izin mulai saat HP dinyalakan, dan pengecekan event serta kota ke `ridecomp.ai.id`.

Event Ramadan mulai 8 Februari dan hanya tampil di versi sesudah 0.14.0.

## 8. Cara menguji
1. **Setelan**, lalu **Bantuan & panduan**, lalu **Badge & streak**.
2. Blokir notifikasi RideComp di setelan HP, lalu nyalakan **Latihan → Pengingat harian**.
