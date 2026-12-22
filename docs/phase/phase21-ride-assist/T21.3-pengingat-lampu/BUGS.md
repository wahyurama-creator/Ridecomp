# Bugs — T21.3: Pengingat lampu

## BUG-1: Setelan pengingat lampu tidak tersimpan
- **Status:** fixed
- **Ditemukan:** code review (`/code-review medium`), sebelum merge.
- **Deskripsi:** `SettingsMappers.kt` (`:data`) tidak punya key untuk `isLightReminderEnabled`/
  `lightReminderMinutesBefore`. Setelan baru di UI tidak pernah ditulis ke DB maupun dibaca kembali —
  toggle akan kembali ke "mati" setiap kali state di-reload dari DB.
- **Perbaikan:** tambah `SettingsKeys.LIGHT_REMINDER_ENABLED`/`LIGHT_REMINDER_MINUTES_BEFORE`, baca di
  `toRideSettings()` dengan default, tulis di `toEntities()`. Test round-trip baru di `MappersTest`.
- **Verifikasi:** unit test lulus.

## BUG-2: `LightReminder` memakai tanggal UTC, bukan tanggal lokal di bujur tsb
- **Status:** fixed
- **Ditemukan:** code review (`/code-review medium`), sebelum merge.
- **Deskripsi:** `SunCalculator.sunsetUtc` mengharapkan tanggal kalender lokal di bujur itu (lihat
  KDoc-nya); `LightReminder` memberi tanggal UTC. Dekat tengah malam UTC keduanya beda satu hari —
  mis. rider di UTC-8 jam 17:00 lokal (01:00 UTC keesokan harinya) akan mencari sunset besok (~24 jam
  lagi) dan diam sepanjang sore; rider di UTC+7 jam 06:30 lokal (tanggal UTC kemarin) bisa dapat alert
  di siang hari karena sunset "kemarin" sudah lewat.
- **Perbaikan:** tanggal dihitung dari offset berbasis bujur (`lonDeg / 15` jam), sama seperti
  pendekatan "lokal" internal `SunCalculator` sendiri, bukan `ZoneOffset.UTC` langsung.
- **Verifikasi:** unit test lulus (kasus dekat batas tanggal tidak diuji eksplisit dengan rig device
  timezone — cukup oleh pembacaan kode & test unit yang ada).

## BUG-3: Reminder lampu bisa muncul lagi sesaat setelah pengingat minum/makan di-"Sudah"-kan
- **Status:** fixed
- **Ditemukan:** code review (`/code-review medium`), sebelum merge.
- **Deskripsi:** `RideReminders.onTick` dulu selalu mengevaluasi `light.onTick` di baris yang sama,
  lalu memilih banner mana yang tampil (`tick.active ?: light.active`). Kalau reminder lampu sudah
  "ditampilkan" (secara internal) saat reminder minum/makan sedang aktif di banner yang sama, lalu
  pengguna menekan "Sudah" untuk reminder minum, tick berikutnya reminder lampu langsung muncul lagi
  (state internalnya tidak ikut dibersihkan).
- **Perbaikan:** `onTick` sekarang berhenti meng-update/menampilkan reminder lampu selama reminder
  minum/makan sedang aktif di banner (mutual exclusion); baru dievaluasi lagi setelah banner minum/
  makan kosong.
- **Verifikasi:** unit test lulus (kasus ini belum punya test eksplisit — cakupan ada di
  `LightReminderRecorderTest`/`RideRecorderTest` untuk kasus reminder lampu sendirian).

## BUG-4: Reminder lampu bisa hilang permanen kalau keburu "diambil alih" reminder minum/makan
- **Status:** fixed
- **Ditemukan:** code review (`/code-review medium`), ronde ke-3, sebelum merge.
- **Deskripsi:** Perbaikan BUG-3 (mutual exclusion) membuat `light.dismiss()` dipanggil begitu reminder
  minum/makan jadi aktif — tapi ini menghapus state "sudah pernah due" (`hasFired` tetap `true`,
  terlanjur ter-set) tanpa pengguna pernah benar-benar melihat bannernya. Event `REMINDER_LIGHT` sudah
  telanjur tercatat sebagai "terkirim" padahal banner langsung ketiban reminder lain dan tak pernah
  tampil ke pengguna — alert hilang begitu saja, tidak pernah muncul lagi sepanjang ride.
- **Perbaikan:** `LightReminderGate` sekarang punya state "pending" terpisah dari "sedang tampil
  (`shownAtMs`)". `yieldSlot()` (dulu `dismiss()`) hanya menyembunyikan banner, bukan membatalkan
  alert — begitu reminder minum/makan selesai, alert lampu yang tertunda tampil lagi (tanpa event baru,
  tanpa getar/suara baru), baru dianggap selesai kalau pengguna menekan "Sudah" atau auto-dismiss 10 d
  benar-benar berjalan **saat sedang tampil**.
- **Verifikasi:** unit test baru `RideRemindersTest` ("a light alert pre-empted before it was seen
  reappears once the slot frees up, without a new event") lulus.

## BUG-5: Ride dini hari sebelum subuh tidak pernah dapat alert, meski masih gelap
- **Status:** fixed
- **Ditemukan:** code review (`/code-review medium`), ronde ke-3, sebelum merge.
- **Deskripsi:** `LightReminder` hanya membandingkan terhadap sunset **hari itu**. Ride yang dimulai
  dini hari (mis. jam 00:30 lokal, masih gelap) berarti sunset hari itu masih ~17 jam lagi — kondisi
  "due" tidak pernah terpenuhi, padahal jelas masih gelap dan relevan untuk alert "nyalakan lampu".
- **Perbaikan:** `SunCalculator` dapat fungsi baru `sunriseUtc` (formula sama dengan `sunsetUtc`,
  di-generalisasi lewat `SunEvent`, sudut jam dicerminkan 360°-x untuk sunrise). `LightReminder.isDue`
  sekarang juga `true` kalau `nowMs` masih sebelum sunrise hari itu (berarti masih gelap dari malam
  sebelumnya), selain cek mendekati/sudah lewat sunset.
- **Verifikasi:** unit test baru di `SunCalculatorTest` (equator sunrise ~06:00, Jakarta sunrise pagi <
  sunset hari yang sama, tidak ada sunrise saat polar night) lulus.

## Catatan (tidak diperbaiki, diterima sebagai batasan)
- `hasFired` (sekali per ride) disimpan di memori, tidak di-restore dari checkpoint langsung — hanya
  dari event `REMINDER_LIGHT` yang **sudah ter-flush ke DB** (`RecordingSession.resume`, flush tiap 5 d).
  Kalau proses di-kill dalam jendela 5 detik itu, setelah recovery alert bisa muncul sekali lagi.
  Risiko dinilai rendah (jarang, window kecil, tidak merusak data).
- Cek lampu memakai `metrics.latestFix?.takeIf { isFixFresh(nowMs) }`, sama seperti field data lain —
  kalau GPS belum fix/basi (mis. ride mulai di dalam gedung/parkiran tertutup), alert tertunda sampai
  fix segar didapat, bisa saja tidak sempat sebelum ride selesai (ride pendek). Konsisten dengan
  perlakuan field GPS lain di `RideRecorder`, tidak diberi pengecualian khusus.
- Di polar night/midnight sun, `sunsetUtc` **dan** `sunriseUtc` sama-sama `null` → alert lampu tidak
  pernah menyala (padahal mungkin gelap sepanjang hari di polar night). Kasus ekstrem, di luar area
  penggunaan utama (cycling computer, bukan ekspedisi kutub).
- `lightReminderMinutesBefore` dari storage tidak divalidasi terhadap `ReminderConfig.LIGHT_MINUTES_CHOICES`
  (hanya `toIntOrNull()` + fallback ke default kalau gagal parse) — konsisten dengan `drinkIntervalMin`/
  `eatIntervalMin` yang juga tidak dibatasi ke pilihan UI-nya. Risiko sama di semua field reminder,
  bukan spesifik ke fitur ini.
- `RideReminders.snooze()` memanggil `light.yieldSlot()` tanpa syarat; tidak berefek kalau alert lampu
  memang tidak sedang pending. Secara UI aman karena banner lampu cuma punya tombol "Sudah" (tanpa
  "Tunda"), jadi `SNOOZE_REMINDER` tidak pernah dipicu saat banner lampu yang tampil.
