---
Phase: phase29-advanced-analysis
Status: review
Depends on: T29.0 (mockup)
Related: T29.1b (UI ghost), T29.2 (bandingkan ride), BUGS.md
---

# Feature Report — T29.1a: Mesin ghost

**Tanggal:** 2026-12-23
**Branch:** `feature/T29.1a-ghost-engine`
**Status:** Menunggu diterima pemilik

## 1. Ringkasan
Rekaman ride kini bisa dibandingkan langsung dengan ride lama di rute yang sama: selisih waktu, jarak ke ghost, dan posisi
ghost di rute (untuk peta, D-224). **Belum ada tampilan untuk pengguna; itu T29.1b.**

Rute tanpa ride yang memenuhi syarat menghasilkan daftar ghost kosong, jadi pengguna baru tidak punya pilihan ghost (D-225).

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `RouteTimeline`, `GhostFollower`, `GhostConfig` (baru) | Waktu bergerak di tiap titik rute; selisih live, jeda saat keluar rute, hasil akhir |
| Domain | `GetGhostCandidatesUseCase`, `LoadGhostUseCase`, `LoadRouteTimelineUseCase` (baru) | Daftar ghost (tercepat di rute dulu, D-228) dan pembacaannya |
| Domain | `RideRecorder`, `RecordingSession`, `ResolveRideStartUseCase` | `LiveRide.ghost`; ghost harus ride tersimpan di rute yang sama |
| Domain | `StandingTime.kt` | Aturan waktu berhenti dari hasil workout, kini dipakai bersama |
| Data (`:data`) | DB v15→v16: `activities.ghost_activity_id` dan `route_moving_ms` (nullable); `RouteRideRepositoryImpl` | Pulih melawan ghost yang sama |
| Platform (`:platform`) | `RecordingService`, `ServiceIntents` | Mulai dengan ghost, dibaca di latar (D-226) |

## 3. Dependency baru
Tidak ada. Tidak ada izin baru.

## 4. Resource & siklus hidup
Tidak ada resource baru. Pembacaan ghost berjalan di scope service dan ikut batal saat service berhenti. Data ghost di memori
disimpan per 10 m, sekitar 4.000 titik untuk 40 km.

## 5. Hasil testing
- `./gradlew ktlintCheck detekt lint test koverVerify :app:assembleDebug`: BUILD SUCCESSFUL, exit 0 pada kode final.
- Test baru: `GhostTest` (20), `GhostRideTest` (3, lewat pipeline rekaman penuh termasuk app mati dan pulih); tambahan di
  `ResolveRideStartUseCaseTest`, `RideControlUseCasesTest`, `MigrationSqlTest`.
- Test database di emulator (API 37): 27/27 lulus, termasuk migrasi v15→v16 dan syarat ghost di SQL.
- **Belum diuji:** ride dengan ghost di aplikasi yang berjalan (tombolnya baru ada di T29.1b), termasuk pembacaan ghost oleh
  `RecordingService`; lama pembacaan ghost di HP low-end.
- `/code-review medium` satu ronde: 7 temuan, semuanya diperbaiki dengan test. Perbaikannya belum di-review lagi.

## 6. Keamanan
Id ghost lewat intent internal (service tidak di-export) dan diperiksa ulang ke database. Log tidak memuat lokasi. Poin §D
lain: tidak ada perubahan.

## 7. Penyimpangan dari spesifikasi / RULE-EXCEPTION
Tidak ada.

## 8. Risiko & bug yang diketahui
9 temuan diperbaiki, 2 batasan kecil: [BUGS.md](BUGS.md).
