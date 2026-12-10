---
Phase: phase17-live-update-notification
Status: done
Depends on: T17.1 (POC ProgressStyle)
Related: T17.3 (verifikasi lanjutan di device lama/baru, promosi Android 16+)
---

# Feature Report — T17.2: Redesign `RecordingNotification.kt`

**Tanggal:** 2026-12-10
**Branch:** `feature/T17.2-redesign-recording-notification`
**Status:** Menunggu review pemilik

## 1. Ringkasan
Notifikasi rekaman ride sekarang memakai `NotificationCompat.ProgressStyle` (progress bar bergaya "Live Update") alih-alih teks polos tanpa bar. Progress bar generik: terisi penuh tiap 1 jam waktu bergerak lalu reset (tidak bergantung rute/objektif latihan), beku saat jeda/auto-jeda, penuh saat selesai. Semua fungsi lama (judul per status, teks durasi/jarak/kecepatan/baterai, tombol Pause/Resume, tombol insiden, channel, flag) **tidak berubah** — hanya ditambah `setStyle(...)` dan `setRequestPromotedOngoing(true)` untuk promosi Android 16+.

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `core/config/RideConfig.kt` | tambah `object NotificationProgressConfig` (`SEGMENT_DURATION_MS` = 1 jam, `PROGRESS_MAX` = 100) |
| Domain (`:core`) | `core/engine/recording/NotificationProgress.kt` (baru) | fungsi murni `segmentProgress(movingMs, status): Int` — wrap tiap jam; `FINISHED`→100, `IDLE`→0 |
| Platform | `platform/service/RecordingNotification.kt` | `build()` dipakaikan `progressStyle(live)` baru (1 `Segment` + 1 `Point` di posisi saat ini) via `setStyle`; tambah `setRequestPromotedOngoing(true)`. Semua method lain tidak diubah. |

## 3. Dependency baru
Tidak ada (lihat T17.1/D-172 — `androidx.core:core` 1.19.1 di catalog sudah mencukupi).

## 4. Resource & siklus hidup
Tidak ada resource baru. Notifikasi tetap dikelola oleh `RecordingNotification`/`RecordingService` yang sudah ada; siklus hidup (buat saat mulai, update ≤1 Hz, hilang saat service berhenti) tidak berubah — diverifikasi manual (§6) bahwa notifikasi hilang setelah ride dibuang.

## 5. Checklist kode
- [x] `:core` tanpa import Android (`NotificationProgress.kt` hanya memakai `com.ridecomp.core.*`).
- [x] Tidak ada magic number: ambang 1 jam & skala 100 di `NotificationProgressConfig` (`core.config`), dipakai di kedua lapisan.
- [x] `when` exhaustive tanpa `else` untuk `RideStatus` di `NotificationProgress.segmentProgress`.
- [x] Tidak ada `!!`, catch kosong, `GlobalScope`/`runBlocking` (tidak disentuh — kode platform tetap sinkron seperti semula).
- [x] String & warna: tidak ada string/warna baru ditambahkan (stage tetap dari judul existing, progress bar tanpa warna custom sesuai rencana yang disetujui).
- [x] KDoc ditambah untuk `NotificationProgress`, `NotificationProgressConfig`, dan `progressStyle()` (alasan "1 Point saja" merujuk temuan T17.1).
- [x] Checklist keamanan §D: N/A — tidak ada input luar, komponen manifest, data sensitif, jaringan, atau izin baru.

## 6. Hasil testing
- Unit test baru: 7 (`NotificationProgressTest`) — nol, setengah segmen, tepat 1 segmen (wrap ke 0), lewat beberapa segmen, status PAUSED/AUTO_PAUSED ikut fraksi yang sama, FINISHED selalu 100, IDLE selalu 0.
- `./gradlew ktlintCheck detekt lint test`: ✅ (semua modul, tanpa warning).
- Coverage `:core`: tidak turun (fungsi baru diuji penuh; `koverVerify` tidak dijalankan terpisah di sesi ini, `test` sudah mencakup assersi unit).
- LeakCanary: tidak relevan (tidak ada resource/listener baru berumur panjang).
- StrictMode: bersih — dicek logcat selama alur manual di bawah, tidak ada pelanggaran.
- `dumpsys notification --noredact`: `channel=ride_recording`, `flags=ONGOING_EVENT|ONLY_ALERT_ONCE|NO_CLEAR|FOREGROUND_SERVICE`, `actions={[0] "Jeda" -> ...startService}` — identik dengan sebelum perubahan (tidak ada regresi flag/action).
- Uji perangkat: **realme RMX3830, Android 15 (API 35)**, build debug, GPS simulasi (3 km loop). Alur dicoba: mulai ride → notifikasi "Merekam ride" + progress bar tampil, expand menunjukkan teks durasi/jarak/kecepatan lengkap → tap "Jeda" di notifikasi → judul berganti "Ride dijeda", tombol jadi "Lanjutkan", bar beku di posisi saat jeda → tap "Lanjutkan" → kembali merekam, bar lanjut bergerak → ride dibuang dari layar ride → notifikasi hilang (foreground service berhenti bersih). Screenshot: `notification-recording-start.png`, `notification-recording-progress.png`, `notification-paused.png` (folder task ini).
- **Belum diuji** di sesi ini: device/Android lama (API 26, build release), battery mode SAVER/CRITICAL/EMERGENCY, incident countdown/alerted, mode layar mati, promosi Android 16+ — semua didelegasikan ke **T17.3** sesuai rencana fase (verifikasi khusus, bukan bagian redesign).

## 7. Keamanan
- Checklist §D: N/A, tidak ada permukaan baru.
- Android Lint Security / secret scan: tidak berubah.
- Dependency baru: tidak ada.
- Komponen ter-export / izin baru: tidak ada; `PendingIntent.FLAG_IMMUTABLE` tetap dipakai di semua action (tidak disentuh).
- Risiko keamanan sisa: tidak ada.

## 8. Penyimpangan dari spesifikasi / RULE-EXCEPTION
Tidak ada. (Catatan proses: implementasi sempat ditulis sebelum branch dibuat; branch `feature/T17.2-redesign-recording-notification` dibuat sebelum commit pertama sehingga riwayat tetap bersih — tidak ada commit di `main` yang perlu di-reset.)

## 9. Risiko & bug yang diketahui
- Pewarisan temuan T17.1: hanya 1 `Point` dipakai di `ProgressStyle` (bukan 3) untuk menghindari bug dedup sistem — belum ada kerugian fungsional karena titik tunggal ini sudah mewakili posisi "sekarang", stage tetap jelas dari judul teks.
- Tampilan di Android 16+ (promosi otomatis ke Live Update, status bar chip) belum terverifikasi — risiko ditunda ke T17.3 sesuai rencana (tidak ada device/emulator API 36 di sesi ini).
- Tampilan di Android lama (API 26-27, segmen degradasi ke progress bar klasik) belum diuji di device fisik — didelegasikan ke T17.3.

## 10. Cara menguji (untuk pemilik proyek)
1. `./gradlew :app:assembleDebug`, install ke HP, aktifkan "Simulated GPS" di menu Developer (`adb shell am start -n com.ridecomp.app.debug/com.ridecomp.app.MainActivity --es com.ridecomp.debug.SCREEN developer`).
2. Mulai ride dari tab Ride → buka panel notifikasi → lihat progress bar + teks. Tap "Jeda"/"Lanjutkan" langsung dari notifikasi untuk cek regresi.
3. Biarkan ride berjalan >1 jam waktu bergerak (atau ubah `NotificationProgressConfig.SEGMENT_DURATION_MS` sementara untuk uji cepat) untuk lihat bar reset ke 0 setelah penuh.
4. Review diff di branch `feature/T17.2-redesign-recording-notification`, lalu merge `--no-ff` ke `main` bila diterima.
