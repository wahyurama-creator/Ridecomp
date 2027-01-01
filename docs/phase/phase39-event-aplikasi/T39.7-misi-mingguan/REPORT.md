---
Phase: phase39-event-aplikasi
Status: done
Depends on: [T39.4](../T39.4-setelah-ride/REPORT.md)
Related: D-426, D-427, D-428, D-429, D-430, D-431, [BUGS](BUGS.md)
---

# Feature Report — T39.7: Misi mingguan

**Tanggal:** 2027-01-01
**Branch:** `feature/T39.7-misi-mingguan`
**Status:** Menunggu persetujuan pemilik

## 1. Ringkasan
Setiap Senin ada tiga misi yang jenisnya berbeda. Pengguna memilih satu, dan pilihannya berlaku sampai hari Minggu.

- **Jenis:** total km seminggu, satu ride sejauh X km, jumlah ride, total tanjakan, dan Ride Subuh.
- **Target:** sekitar 10 % di atas kebiasaan delapan minggu terakhir. Pengguna baru mendapat 15 km seminggu, satu ride 10 km, atau 2 ride.
- **Tempatnya:** halaman Badge di bawah kartu streak, dan lembar streak yang dibuka dari api di Beranda.
- **Setelah ride:** ride yang menyelesaikan misi mendapat layar "Misi selesai". Misi ke-1, 5, 10, 25, dan 50 mendapat medali.
- **Misi yang gagal** hilang hari Senin, tanpa hukuman dan tanpa notifikasi.

![Hasil](hasil.png)

Mockup yang disetujui: [12-misi](../mockup/12-misi.png).

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `MissionConfig`, `Missions.kt` | Batas target, pilihan minggu ini, dan kemajuan misi |
| | `BadgeBook` | Memilih misi, dan memeriksa selesai atau belum saat badge dihitung setelah ride disimpan |
| | `GetRideRewardsUseCase`, `MarkRewardsShownUseCase`, `PickMissionUseCase` | Layar setelah ride dan pilihan pengguna. `MarkRewardsShownUseCase` menggantikan `MarkStreakShownUseCase` |
| | `BadgeRules`, `EventProgress` | Hitungan total km, ride terjauh, dan jumlah ride dipakai bersama event dan misi |
| Data (`:data`) | `MissionMapper`, `BadgeRepositoryImpl` | Satu kunci setelan baru, `badges.missions`. Skema tetap v22 |
| `:ui-common` | `MedalArt`, `RadioCard`, `ic_distance`, `ic_sunrise`, `ic_mission_done` | Medali misi, ikon di depan pilihan |
| | `SheetShell` | Lembar yang dibuka dari lembar lain sekarang berwarna sama ([BUGS](BUGS.md) nomor 1) |
| Presentation (`:feature-history`) | `MissionCard`, `StreakSheet`, `BadgesScreen`, `RewardsScreen` | Kartu, lembar pilihan, dan layar setelah ride |

## 3. Dependency baru
Tidak ada.

## 4. Resource & siklus hidup
Tidak ada GPS, internet, alarm, service, atau izin baru. Misi dihitung di dua saat: ketika badge dihitung setelah ride disimpan, dan ketika halaman yang menampilkannya terbuka. Selama merekam tidak ada yang dihitung.

## 5. Checklist kode
- Dependency rule, penamaan, string dua bahasa, preview, `collectAsStateWithLifecycle`, waktu dari `Clock`: ya.
- Tidak ada `!!`, magic number, catch kosong, atau `RULE-EXCEPTION` baru. Komentar `RULE-EXCEPTION` di `BadgesViewModel` (D-388) diperbarui karena sekarang ada satu aksi di sana.

## 6. Hasil testing
- `./gradlew ktlintCheck detekt lint test koverVerify assembleDebug`: BUILD SUCCESSFUL, 2.098 test, 0 gagal, 2 dilewati.
- `BadgeRepositoryTest` di emulator Android 17: 11 lulus, satu di antaranya baru.
- 25 kerusakan yang sengaja dibuat di kode: 23 ketahuan test. Dua lolos: satu testnya diperketat dan sekarang ketahuan, satu lagi syarat yang ternyata tidak perlu, jadi dihapus.

Uji emulator dengan ride simulasi dan jam HP yang digeser:

| Kasus | Hasil |
|---|---|
| Pilih misi yang sudah tercapai sejak Senin | Langsung "Misi selesai", tanpa layar tambahan |
| Misi pertama selesai setelah ride 2,3 km | Medali "Misi pertama", "33,7 km" dari target 33 km, lalu kartu "Badge 5 misi, 4 misi lagi" |
| Misi kedua selesai | Layar bendera "Misi selesai", tanpa medali |
| Misi ke-10 selesai | Medali perak "10 misi", dan kartu sharenya benar |
| Ride pertama minggu itu sekaligus menyelesaikan misi | Layar streak, lalu layar misi |
| Hari Minggu | "Hari terakhir" |
| Senin berikutnya | Misi lama hilang, tiga pilihan baru |
| Tema gelap dan terang, layar mendatar, 320 dp dengan teks 200 %, bahasa Inggris | Terbaca, tombol tetap terjangkau |

Tidak ada crash di log.

## 7. Keamanan
- **Input luar (1):** file cadangan bisa berisi nilai misi yang rusak. Nilainya diperiksa sebelum dipakai, dan jumlah misi yang selesai tetap terbaca. Ada test.
- Poin lain: tidak ada komponen, izin, jaringan, file, SQL mentah, rahasia, atau dependency baru. Yang disimpan hanya jenis misi, angka, dan nomor ride, tanpa lokasi.
- Android Lint Security: 0 temuan.

## 8. Penyimpangan dari spesifikasi
Tidak ada.

## 9. Risiko & batas yang diketahui
- Ride impor ikut dihitung, sama seperti badge lain.
- Ride Subuh hanya dikenali kalau ride punya posisi GPS dan jaraknya minimal 5 km.
- App yang terbuka melewati Minggu tengah malam masih menampilkan misi lama sampai halamannya dibuka lagi.
- Ride yang dihapus tidak membatalkan misi yang sudah selesai (D-430), jadi misi bisa "dicurangi" dengan ride yang lalu dihapus.
- Misi ikut cadangan karena cadangan menyalin seluruh database. Ini dibaca di kode dan belum dicoba dengan pulihkan sungguhan. Uji pulihkan ada di T39.9.

## 10. Cara menguji
1. Ketuk api di Beranda, lalu **Pilih misi minggu ini**.
2. Pilih satu, ketuk **Pilih misi**. Kartunya berubah jadi kemajuan, atau langsung selesai kalau targetnya sudah tercapai.
3. Buka Riwayat → Badge. Kartu yang sama ada di bawah streak, dan rak **Misi selesai** ada di bawah badge bulanan.
4. Simpan ride yang memenuhi target. Layar misi muncul setelah badge selesai dihitung.
