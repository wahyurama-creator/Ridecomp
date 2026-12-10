---
Phase: phase16-training-coach
Status: in-progress
Depends on: T16.3 (GenerateDailyPlanUseCase/DailyPlan), T16.6 (layar Latihan)
Related: D-165, BAT-05 (09-RELIABILITY-RULES §3)
---

# Feature Report — T16.8: Pengingat harian

**Tanggal:** 2026-12-10
**Branch:** `feature/T16.8-pengingat-harian`
**Status:** Menunggu uji perangkat fisik pemilik (belum di-merge)

## 1. Ringkasan
Toggle opt-in (mati secara default) + pemilih jam di layar Latihan. Saat dinyalakan, app menjadwalkan satu alarm lokal (`AlarmManager`) yang muncul sekali sehari pada jam tersebut, menampilkan notifikasi berisi ringkasan rencana hari itu (hari istirahat / durasi gowes) untuk profil aktivitas aktif. Tidak ada server/push — murni lokal, konsisten prinsip semua-lokal (sama seperti Fase 15).

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `model/TrainingReminderSettings.kt`, `repository/SettingsRepositories.kt` (+3 method), `source/PlatformSources.kt` (+`TrainingReminderScheduler`), `usecase/TrainingReminderUseCases.kt` (`ObserveTrainingReminderUseCase`, `SetTrainingReminderUseCase`, `RearmTrainingReminderUseCase`, `GetTrainingReminderContentUseCase`) | Toggle+jam disimpan di tabel `settings` (key-value existing, bukan tabel baru — tidak ada migrasi DB) |
| Data (`:data`) | `mapper/SettingsMappers.kt` (+3 key, +mapper), `repository/SettingsRepositoryImpls.kt` | Reuse `SettingsDao` existing |
| Platform (`:platform`) | `reminder/AlarmManagerTrainingReminderScheduler.kt`, `reminder/TrainingReminderNotifier.kt` | Channel notifikasi baru `training_reminder` (terpisah dari `ride_recording` yang silent) |
| App (`:app`) | `reminder/TrainingReminderReceiver.kt` (`BroadcastReceiver` + `KoinComponent`, pola sama dengan `RideCompWidget`), `di/PlatformModule.kt`, `di/UseCaseModule.kt`, `RideCompApplication.kt` (re-arm saat start), `AndroidManifest.xml` (`<receiver>` + action `com.ridecomp.action.TRAINING_REMINDER`) | `:platform` tidak punya Koin (ARCH-02), jadi receiver tinggal di `:app`; dihubungkan lewat action string, bukan referensi kelas langsung |
| Presentation (`:feature-training`) | `viewmodel/TrainingViewModel.kt` (+`TrainingUiEvent.SetReminder`, state `reminder`), `di/TrainingFeatureModule.kt`, `ui/TrainingUi.kt` (`ReminderCard` + `ReminderTimePickerDialog`), `res/values*/strings.xml` | Kartu baru di layar Latihan, setelah kartu goal/review, sebelum `PlanCard` |

## 3. Dependency baru
Tidak ada. `AlarmManager`/`NotificationManager` adalah API platform Android, bukan dependency Gradle.

## 4. Resource & siklus hidup
| Resource | Diakuisisi | Dilepas | Diverifikasi dengan |
|---|---|---|---|
| Alarm pengingat (`AlarmManager.setAndAllowWhileIdle`) | Toggle di-ON (atau app start/reboot bila masih ON, `RearmTrainingReminderUseCase`) | Toggle di-OFF; alarm lama dibatalkan sebelum reschedule saat jam diganti | `AlarmManager.cancel()`; verifikasi manual `adb shell dumpsys alarm` — belum dijalankan, lihat §6 |

Ditambahkan ke tabel §1 `09-RELIABILITY-RULES.md` (baris "Alarm pengingat latihan harian").

## 5. Checklist kode
- Arsitektur: domain di `:core` murni (tanpa `android.*`), implementasi `AlarmManager`/notifikasi di `:platform`, DI di `:app` — selesai.
- Penamaan: `TrainingReminderSettings`, `...UseCase`, `...Scheduler`, `...Notifier`, `...Receiver` sesuai konvensi — selesai.
- Tidak ada `!!`, tidak ada magic number tanpa konstanta (jam/menit divalidasi via `require` dengan konstanta `MAX_HOUR`/`MAX_MINUTE`) — selesai.
- Tidak ada `GlobalScope`/`runBlocking`; dispatcher diinjeksi (`DispatcherProvider`) — selesai.
- `when` exhaustive untuk `TrainingUiEvent` sealed interface — selesai.
- Komponen manifest baru (`<receiver>`) `exported=false` — selesai (lihat §7 poin 2).

## 6. Hasil testing
- Unit test baru: `TrainingReminderUseCasesTest` (3 test: enable→schedule, disable→cancel, rearm hanya bila masih enabled), `MappersTest` (+1: round-trip + default), `TrainingViewModelTest` (+1: event SetReminder).
- `./gradlew ktlintCheck detekt lint test koverVerify assembleDebug`: lulus semua (dijalankan di sesi ini, exit 0).
- `scripts/check-docs-links.sh` & `scripts/check-status-sync.py`: belum dijalankan di laporan ini — akan dijalankan sebelum task ditandai selesai.
- LeakCanary / StrictMode: belum diuji (butuh perangkat fisik/emulator berjalan).
- `dumpsys alarm`: belum dijalankan — perlu diverifikasi: alarm muncul saat toggle ON, hilang saat toggle OFF.
- Uji perangkat fisik: belum dilakukan oleh agent (tidak punya akses perangkat). Perlu pemilik menguji sebelum merge — lihat §10.

**Catatan jujur:** semua verifikasi otomatis (ktlint/detekt/lint/test/kover/assembleDebug) sudah lulus, tetapi verifikasi manual tahap ③ (perangkat fisik, LeakCanary, StrictMode, `dumpsys`) belum dijalankan karena agent tidak memiliki akses ke perangkat Android fisik. Task ini TIDAK ditandai selesai sampai pemilik proyek menguji dan mengonfirmasi.

## 7. Keamanan
Checklist §D (11-SECURITY-RULES.md):
1. Input luar baru? Tidak — tidak ada file/BLE/jaringan baru.
2. Komponen manifest baru? Ya — `<receiver android:name=".reminder.TrainingReminderReceiver" android:exported="false">` dengan `<intent-filter>` beraksi custom (`com.ridecomp.action.TRAINING_REMINDER`); tidak exported, intent dikirim app sendiri via `PendingIntent.getBroadcast` dengan `setPackage()` eksplisit — aman (SEC-PLT-01).
3. Data sensitif baru? Tidak — hanya jenis hari/durasi (tidak sensitif), tidak ada lokasi/HR/token.
4. File dibaca/ditulis? Tidak.
5. PendingIntent? Ya — `PendingIntent.getBroadcast` dan `PendingIntent.getActivity` (buka app) keduanya `FLAG_IMMUTABLE` + eksplisit (package/`Intent(context, ...)`) — sesuai SEC-PLT-02/04.
6. Request jaringan? Tidak.
7. SQL di luar `@Query`? Tidak — reuse `SettingsDao` existing.
8. Rahasia/hardcoded credential? Tidak.
9. Izin baru? Tidak — `POST_NOTIFICATIONS` sudah ada & sudah diminta di onboarding; sengaja tidak menambah `SCHEDULE_EXACT_ALARM` (D-165, pakai `setAndAllowWhileIdle` inexact agar tanpa izin baru).
10. Dependency baru? Tidak.
11. Error membocorkan info? Tidak — kegagalan reminder di-log via `Logger.warn` (generik), tidak ada data pribadi di pesan.
12. Fitur debug aktif di release? Tidak.
13. Menyentuh SMS/kontak/kartu share? Tidak.

Android Lint Security: 0 temuan (bagian dari `./gradlew lint` yang lulus). Secret scan: tidak ada perubahan file yang memicu gitleaks.

## 8. Penyimpangan dari spesifikasi / RULE-EXCEPTION
- **BAT-05** (09-RELIABILITY-RULES §3): `AlarmManager` dipakai untuk pengingat harian opt-in. Didokumentasikan di §1/§3 09-RELIABILITY-RULES.md dan D-165 (bukan sinkronisasi berkala — satu alarm/hari, mati secara default, dijadwalkan ulang sendiri oleh penerimanya, bukan `WorkManager`/`JobScheduler` periodik).
- PHASE-PLAN §7 menyebut opsi `setExactAndAllowWhileIdle`; dipakai `setAndAllowWhileIdle` (inexact) agar tidak perlu izin `SCHEDULE_EXACT_ALARM` baru (D-165, dipilih pemilik lewat opsi yang diajukan).

## 9. Risiko & bug yang diketahui
- Alarm inexact bisa meleset beberapa menit saat HP masuk Doze dalam-dalam — dianggap dapat diterima untuk pengingat (bukan alarm presisi-detik).
- Belum ada uji lapangan reboot HP sungguhan (re-arm saat app start sudah ada, tapi belum diverifikasi di perangkat nyata).
- `GetTrainingReminderContentUseCase` memakai profil aktivitas terakhir dipakai (`observeLastUsedId`), bukan per-profil — konsisten dengan desain reminder sebagai pengaturan global per app (PHASE-PLAN §7 tidak menyebutnya per-profil).

## 10. Cara menguji (untuk pemilik proyek)
1. `./gradlew assembleDebug`, install ke HP.
2. Buka tab Latihan → nyalakan toggle "Pengingat harian" → atur jam ke beberapa menit ke depan.
3. `adb shell dumpsys alarm | grep ridecomp` → pastikan ada alarm terjadwal.
4. Tunggu notifikasi muncul (channel "Pengingat latihan", bukan silent) dengan teks sesuai rencana hari ini.
5. Matikan toggle → `adb shell dumpsys alarm | grep ridecomp` → pastikan alarm hilang.
6. Nyalakan lagi, force-stop app lalu buka lagi (simulasi restart) → pastikan alarm ter-reschedule (tanpa perlu buka layar Latihan).
7. Cek LeakCanary & StrictMode bersih selama proses di atas.
