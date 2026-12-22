---
Phase: phase23-structured-workout
Status: review
Depends on: T23.1 (model domain)
Related: T23.2b (UI editor memakai repository ini)
---

# Feature Report — T23.2a: Room untuk workout (v13→v14)

**Tanggal:** 2026-12-22
**Branch:** `feature/T23.2a-room-workout`
**Status:** Menunggu review pemilik

## 1. Ringkasan
Workout tersimpan di DB: tabel baru `workouts` (`id`, `name`, `items_json`, `updated_at_ms`), migrasi eksplisit
v13→v14, codec JSON berversi untuk step/blok ulangi, `WorkoutRepositoryImpl`, dan wiring Koin. Belum ada UI
(T23.2b).

## 2. Perubahan per lapisan
- **Data (`:data`):** `WorkoutEntity`, `WorkoutDao`, `DbNames.TABLE_WORKOUTS`, `RideCompMigrations.MIGRATION_13_14`
  (SQL sama persis dengan `schemas/…/14.json`), `json/WorkoutsJson.kt`, `repository/WorkoutRepositoryImpl.kt`.
- **App:** `DataModule` mendaftarkan `WorkoutRepository`.
- **Core / presentation:** tidak berubah.

## 3. Dependency baru
Tidak ada (`org.json` bawaan Android, dipakai juga oleh `PlansJson`).

## 4. Resource & siklus hidup
Tidak ada resource berat.

## 5. Checklist kode
Migrasi eksplisit, tanpa `fallbackToDestructiveMigration`. Waktu dari `Clock` yang diinjeksi. Dua
`@Suppress` dengan alasan di baris yang sama (D-197).

## 6. Hasil testing
- `WorkoutsJsonTest` (3): round trip semua jenis target/akhir step, 10 variasi input rusak/tak dikenal → `null`.
- `WorkoutRepositoryImplTest` (3): insert/update/delete, baris rusak & tidak valid dilewati, workout tidak
  valid ditolak saat simpan.
- `RideCompMigrationTest` di HP fisik (realme RMX3830, Android 15): **12/12 lulus**, termasuk
  `migrate_13_to_14_adds_an_empty_workouts_table_and_keeps_rides` dan `all_migrations_open_on_latest_schema`.
- `./gradlew ktlintCheck detekt lint test koverVerify assembleDebug` → exit 0 (2026-12-22).

## 7. Keamanan
JSON dari DB diperlakukan sebagai input luar: parser tanpa exception keluar, nilai tak dikenal → seluruh
workout dibuang, hasil divalidasi `ValidateWorkoutUseCase` (min ≤ max, durasi/jarak > 0, batas step/ulangi).
Data di internal storage, ikut backup DB yang sudah ada. Tanpa izin, komponen, jaringan, atau log baru.

## 8. Penyimpangan dari spesifikasi / RULE-EXCEPTION
Tidak ada RULE-EXCEPTION. Dua `@Suppress` detekt dicatat di D-197.

## 9. Risiko & bug yang diketahui
Backup lama (v13) yang di-restore akan dimigrasi ke v14 lewat jalur migrasi biasa (tabel kosong).

## 10. Cara menguji (untuk pemilik proyek)
`./gradlew :data:testDebugUnitTest --tests '*Workout*'` dan
`./gradlew :data:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.ridecomp.data.db.RideCompMigrationTest`
