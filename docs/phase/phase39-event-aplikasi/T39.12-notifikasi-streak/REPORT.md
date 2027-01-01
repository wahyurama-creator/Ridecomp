---
Phase: phase39-event-aplikasi
Status: in-progress
Depends on: [T39.4](../T39.4-setelah-ride/REPORT.md)
Related: D-165, D-377, D-389, D-390, D-395, D-396, D-397, [BUGS](BUGS.md)
---

# Feature Report — T39.12: Notifikasi pengingat streak

**Tanggal:** 2027-01-01
**Branch:** `feature/T39.12-notifikasi-streak`
**Status:** Menunggu review pemilik

## 1. Ringkasan
Sabtu sekitar jam 16.00 HP mengingatkan kalau minggu itu belum ada ride dan streak sudah 2 minggu atau lebih.

- **Jatah libur bulan itu sudah terpakai:** "Streak 11 minggu hampir hilang", dengan penjelasan bahwa streak mulai dari nol kalau sampai hari Minggu tetap kosong.
- **Jatah libur masih ada:** "Minggu ini belum ada ride", streak masih aman, dan satu ride akhir pekan ini menambahnya.
- **Sakelar "Ingatkan hari Sabtu"** di lembar streak, awalnya menyala. Tampil mati kalau notifikasi RideComp diblokir di HP. Menyalakannya meminta izin, atau membuka setelan notifikasi kalau Android tidak mau bertanya lagi.
- **Hilang sendiri** begitu app dibuka lagi, ride disimpan, atau hari Minggu malam.
- **Setelah HP di-restart** alarmnya terpasang lagi tanpa app dibuka. Pengingat latihan ikut terpasang lagi.

![Hasil](hasil.png)

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `GetWeekStreakUseCase` | Streak dari semua ride tersimpan, juga yang belum dianalisis |
| | `RearmStreakReminderUseCase` | Memasang satu alarm untuk Sabtu pertama yang minggunya bisa kosong, atau mencabutnya |
| | `HandleStreakAlarmUseCase`, `SetStreakReminderUseCase`, `ObserveStreakReminderUseCase` | Alarm berbunyi: pasang yang berikutnya dan tentukan isi notifikasi. Lalu sakelarnya |
| | `ProcessSavedRidesUseCase` | Memasang ulang alarm setelah ride disimpan atau dihapus |
| Data (`:data`) | `BadgeRepositoryImpl` | Satu kunci setelan baru, `badges.reminder_enabled`. Skema tetap v21 |
| `:platform` | `AlarmManagerStreakReminderScheduler`, `StreakReminderNotifier` | Alarm hemat baterai dan channel notifikasi sendiri |
| | `openAppIntent` | Dipakai bersama tiga notifikasi, sebelumnya disalin |
| `:app` | `StreakReminderReceiver`, `BootReceiver`, `doWork` | Alarm berbunyi, HP selesai restart. `TrainingReminderReceiver` memakai `doWork` yang sama |
| Presentation (`:feature-history`) | `StreakReminderRow`, `StreakReminderViewModel` | Sakelar dan izin notifikasi |

## 3. Dependency baru
Tidak ada.

## 4. Resource & siklus hidup
Satu alarm `setAndAllowWhileIdle`, paling banyak satu kali seminggu. Tidak ada alarm kalau sakelar mati atau streak di bawah 2 minggu. Minggu yang sudah ada ride dilewati, jadi HP tidak dibangunkan. Tercatat di [09-RELIABILITY-RULES](../../../core/09-RELIABILITY-RULES.md) §1 dan BAT-05.

Diukur di build release di emulator: 0,05 detik CPU setelah restart, 0,08 detik saat alarm berbunyi dengan app tertutup, tanpa service yang tertinggal. Angka di HP low-end akan lebih besar dan belum diukur.

## 5. Checklist kode
- Dependency rule, penamaan, string dua bahasa, preview, `collectAsStateWithLifecycle`, waktu dari `Clock`: ya.
- Tidak ada `!!`, magic number, catch kosong, atau `RULE-EXCEPTION` baru di kode.

## 6. Hasil testing
- `./gradlew ktlintCheck detekt lint test koverVerify assembleDebug`: BUILD SUCCESSFUL, 1.912 test, 0 gagal, 2 dilewati. Sebelum task ini 1.898.
- Code review: 8 temuan, dicek satu per satu ke kode. Tiga diperbaiki, lima tidak diubah dengan alasan ([BUGS](BUGS.md) R1 sampai R8).
- `BadgeRepositoryTest` di emulator Android 17: 8 lulus, satu di antaranya baru.
- Sembilan perubahan sengaja di kode `:core` masing-masing membuat test yang tepat gagal.

Uji emulator dengan jam HP yang digeser dan ride simulasi:

| Kasus | Hasil |
|---|---|
| Sabtu 16.00, jatah libur sudah terpakai | "Streak 11 minggu hampir hilang", alarm berikutnya Sabtu depan |
| Sama, jatah libur masih ada, proses app mati | "Minggu ini belum ada ride", bulan dan angkanya cocok dengan lembar streak |
| Streak putus | Tidak ada notifikasi baru, alarm dicabut |
| Alarm berbunyi saat merekam | Tidak ada notifikasi, rekaman jalan terus, alarm mundur satu jam |
| Ride itu dibuang | Notifikasi datang di alarm yang mundur, lalu alarm berikutnya Sabtu depan |
| HP menahan alarm sampai Senin | Tidak ada notifikasi, alarm berikutnya Sabtu minggu itu |
| App di-update, tidak dibuka | Alarm tetap terpasang |
| Notifikasi tampil, lalu ride disimpan | Notifikasi hilang, streak 11 menjadi 12 sesuai tulisannya |
| Restart HP, app tidak dibuka | Alarm streak dan alarm latihan terpasang lagi dalam sekitar setengah menit |
| Sakelar dimatikan, lalu dinyalakan | Alarm hilang, lalu kembali |
| Izin notifikasi ditolak sekali, dua kali, lalu diketuk lagi | Dialog, dialog, lalu setelan notifikasi HP. Kembali dari sana sakelarnya menyala |
| Build release dari nol: satu ride, lalu ride kedua seminggu kemudian | Setelah ride pertama tidak ada alarm, setelah yang kedua ada |
| Tema terang, layar mendatar, 320 dp dengan teks 200 %, bahasa Inggris | Sakelar terbaca dan terjangkau |
| Notifikasi hilang Minggu tengah malam | Hanya dicek jadwalnya di Android (Sabtu 19.05 memberi sisa 28 jam 55 menit), tidak ditunggu |

Tidak ada crash di log yang diperiksa. APK release arm64 17,35 MB.

## 7. Keamanan
- **Komponen baru (2):** `StreakReminderReceiver` dan `BootReceiver`, keduanya `exported=false`. `BootReceiver` memeriksa nama siarannya.
- **PendingIntent (5):** `FLAG_IMMUTABLE`, hanya ke paket sendiri.
- **Izin baru (9):** `RECEIVE_BOOT_COMPLETED`, disetujui pemilik (D-395). Diberikan saat instal, tanpa dialog.
- Poin lain: tidak ada input luar, file, jaringan, SQL mentah, rahasia, atau dependency baru. Notifikasi berisi jumlah minggu dan nama bulan, tanpa lokasi.
- Android Lint Security: 0 temuan.

## 8. Penyimpangan dari spesifikasi
- BAT-05 mendapat pengecualian kedua (D-395).
- Teks sakelar menjadi "Sekitar jam 16.00", di mockup "Jam 16.00" (D-396).

## 9. Risiko & batas yang diketahui
- Notifikasi bisa datang antara 16.00 dan 17.00. Android menggabungkan alarm supaya HP tidak sering bangun.
- HP yang mati sepanjang jam itu melewatkan pengingat minggu itu.
- HP dengan penghemat baterai agresif bisa menahan siaran restart atau alarm. Emulator tidak bisa menunjukkan ini.
- Pindah zona waktu baru diikuti setelah app dibuka. Dari WIB ke WITA, pengingatnya datang sekitar jam 17.00 waktu setempat.
- Alarm pertama baru terpasang setelah app versi baru dibuka sekali.
- Ride yang belum disimpan, misalnya setelah app tertutup paksa, belum dihitung sebagai ride minggu ini.
- Sakelar "Pengingat harian" di Latihan belum meminta izin notifikasi. Perilaku lama, dicatat di [BUGS](BUGS.md) nomor 5.

## 10. Cara menguji
1. Ketuk api di Beranda. Di bawah "Terpanjang" ada sakelar **Ingatkan hari Sabtu**.
2. Kalau minggu ini belum ada ride dan streak 2 minggu atau lebih, geser jam HP ke Sabtu 15.59, lalu tunggu sampai 17.00.
3. Ketuk notifikasinya. App terbuka.
4. Restart HP, jangan buka app, lalu ulangi langkah 2.
