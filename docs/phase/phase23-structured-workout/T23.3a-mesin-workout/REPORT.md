---
Phase: phase23-structured-workout
Status: review
Depends on: T23.1 (model domain), T23.2a (repository Room, format JSON)
Related: T23.3b (layar ride & tombol mulai), T23.4 (hasil vs rencana), BUGS.md
---

# Feature Report — T23.3a: Mesin workout live

**Tanggal:** 2026-12-22
**Branch:** `feature/T23.3a-workout-engine`
**Status:** Menunggu penerimaan pemilik

## 1. Ringkasan
Rekaman ride kini bisa memandu workout: step berganti sendiri, ada peringatan 10 detik sebelumnya (getar + bunyi, plus
suara bila pengumuman suara aktif), dan panduan berlanjut di step yang benar setelah app mati. Satu step = satu lap.
**Belum ada tombol atau tampilan untuk pengguna; itu T23.3b.**

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `WorkoutGuide`, `WorkoutStatus`, `WorkoutCue` (baru); `RideRecorder`, `RecordingSession`, `LapTracker` | Transisi, peringatan, lewati step, status target; auto-lap ditahan selama workout |
| Domain | `LapTrigger.TIME`, FIT lap trigger `time` | Lap dari step waktu |
| Data (`:data`) | DB v14→v15: `activities.workout_json` (nullable) | Salinan workout di ride |
| Platform (`:platform`) | `RecordingService`, `RideVoiceCoach`, `AnnouncementSpeech`; `RideAlerts.kt` (pecahan) | Mulai dengan `workoutId`, getar/bunyi/suara |
| App | `PlatformModule` | DI `GetWorkoutUseCase` |

## 3. Dependency baru
Tidak ada. Tidak ada izin baru.

## 4. Resource & siklus hidup
Tidak ada resource baru. Panduan menumpang tick 1 Hz perekam; suara memakai `VoiceAnnouncer` yang sudah ada. Setelah
ride disimpan, `RecordingService` tidak lagi berjalan (dicek dengan `dumpsys`).

## 5. Checklist kode
Logika di `:core` tanpa `android.*`, tanpa `!!`, tanpa `@Suppress` baru, konstanta di `WorkoutConfig`, teks `id` + `en`,
migrasi eksplisit.

## 6. Hasil testing
- `./gradlew ktlintCheck detekt lint test koverVerify :app:assembleDebug` → BUILD SUCCESSFUL, exit 0 pada kode final.
- Test baru: `WorkoutGuideTest`, `WorkoutRideTest`; tambahan di `LapTrackerTest`, `WorkoutsJsonTest`, `MigrationSqlTest`.
- `RideCompMigrationTest` di emulator: 13/13 lulus, termasuk v14→v15.
- **Emulator** (AVD Pixel 10 Pro, API 37, GPS simulasi 8 m/s). Karena tombolnya belum ada, workout dipicu lewat kode
  sementara yang sudah dibuang. Workout 30 dtk → 300 m → 10 dtk → 60 dtk → 20 dtk tersimpan sebagai 5 lap persis sepanjang
  itu; berhenti 22 detik tidak memotong step; proses dimatikan paksa di tengah step → lanjut sendiri di step dan sisa yang
  sama; lewati step; mati di layar ringkasan → lanjut di step yang sama.
- Setelah code review ronde 3 workout diuji ulang pada kode final: berhenti tepat saat step berakhir, lalu dimatikan paksa di
  tengah step. Ride lanjut di step yang sama dan jumlah waktu lap (111 dtk) = waktu gerak ride. Ride tanpa workout juga
  diuji setelah ronde 2 (lap manual, mati di layar ringkasan, pulih, simpan). Tidak ada crash atau pelanggaran StrictMode.
- `/code-review medium` tiga ronde; perbaikan ronde 3 dijaga unit test dan uji emulator, tidak di-review lagi.
- **Belum diuji:** suara dan getar di HP fisik (di emulator hanya teks ucapannya yang dicek lewat log), sensor HR/power
  sungguhan, build release.

## 7. Keamanan
`workoutId` lewat intent internal (service tidak di-export); id tak dikenal = ride biasa. JSON salinan divalidasi saat
dibaca; bila rusak, ride lanjut tanpa panduan. Log tidak memuat lokasi. Poin §D lain: tidak ada perubahan.

## 8. Penyimpangan dari spesifikasi / RULE-EXCEPTION
Tidak ada RULE-EXCEPTION baru. `RideRecorder` tetap besar (D-186); logika baru diletakkan di `WorkoutGuide`.

## 9. Risiko & bug yang diketahui
15 temuan diperbaiki, 1 batasan kecil: [BUGS.md](BUGS.md). Tombol Volume Atas (= lap) kini melewati step selama workout.

## 10. Cara menguji (untuk pemilik proyek)
Panduan workout baru bisa dicoba dari aplikasi setelah T23.3b. Yang bisa dicek sekarang: ride biasa, lap manual,
auto-lap, dan lanjut setelah app dimatikan tetap seperti sebelumnya.
