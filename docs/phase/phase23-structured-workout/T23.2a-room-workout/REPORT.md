---
Phase: phase23-structured-workout
Status: done
Depends on: T23.1 (model domain)
Related: T23.2b (UI editor memakai repository ini)
---

# Feature Report — T23.2a: Room untuk workout (v13→v14)

**Tanggal:** 2026-12-22
**Branch:** `feature/T23.2a-room-workout`
**Status:** Diterima pemilik 2026-12-22, merge ke `main`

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
- `WorkoutsJsonTest` (5): round trip semua jenis target/akhir step, 12 variasi input rusak/tak dikenal →
  `null` (termasuk setelah code review: angka berbungkus string dan field durasi berpecahan desimal).
- `WorkoutRepositoryImplTest` (6): insert/update/delete, baris rusak & tidak valid dilewati, workout tidak
  valid ditolak saat simpan, nama di-trim (setelah code review), simpan ulang id yang terhapus
  menyisip baris baru alih-alih diam-diam gagal (setelah code review).
- `MigrationSqlTest` (JVM, tanpa device): tambah kasus `migration 13 to 14 matches the exported workouts
  table`, cek SQL migrasi persis sama dengan schema export (setelah code review).
- `RideCompMigrationTest` di HP fisik (realme RMX3830, Android 15), sebelum perbaikan review: **12/12
  lulus**, termasuk `migrate_13_to_14_adds_an_empty_workouts_table_and_keeps_rides` dan
  `all_migrations_open_on_latest_schema`. Perbaikan review tidak menyentuh skema/SQL migrasi (hanya
  DAO return type, logika repository, parser JSON), jadi tidak diulang di device.
- `./gradlew ktlintCheck detekt lint test koverVerify assembleDebug` → exit 0 (2026-12-22, setelah
  perbaikan review).

## 7. Keamanan
JSON dari DB diperlakukan sebagai input luar: parser tanpa exception keluar, nilai tak dikenal → seluruh
workout dibuang, hasil divalidasi `ValidateWorkoutUseCase` (min ≤ max, durasi/jarak > 0, batas step/ulangi).
Data di internal storage, ikut backup DB yang sudah ada. Tanpa izin, komponen, jaringan, atau log baru.

## 8. Penyimpangan dari spesifikasi / RULE-EXCEPTION
Tidak ada RULE-EXCEPTION. Dua `@Suppress` detekt dicatat di D-197.

## 9. Risiko & bug yang diketahui
Backup lama (v13) yang di-restore akan dimigrasi ke v14 lewat jalur migrasi biasa (tabel kosong).

`/code-review medium` (2026-12-22) menemukan 6 hal, 1 penting + 5 nit, 4 diperbaiki di branch ini:
- **Penting (diperbaiki):** `save()` pada workout yang sudah dihapus pemilik lain menganggap sukses
  padahal `@Update` 0 baris — kini `WorkoutDao.update()` mengembalikan jumlah baris; 0 baris → `save()`
  menyisip ulang sebagai baris baru alih-alih kehilangan perubahan diam-diam.
- **Nit (diperbaiki):** nama workout sekarang di-`trim()` sebelum disimpan.
- **Nit (diperbaiki):** `WorkoutsJson` memakai `org.json` yang lenient (`"3"` ke-coerce jadi `3`, desimal
  terpotong diam-diam) — ditambah pembaca ketat tipe (`strictInt`/`strictLong`/`strictDouble`/
  `strictString`) untuk tiap field.
- **Nit (diperbaiki):** `MigrationSqlTest` belum punya kasus v13→v14 — ditambahkan.
- **Nit (wontfix, di luar scope task ini):** baris lama tak terbaca permanen kalau `WorkoutsJson.VERSION`
  naik tanpa jalur migrasi versi lama — gap desain masa depan, bukan bug sekarang.
- **Pre-existing (wontfix):** potensi overflow `Long` pada total durasi jika step berdurasi ekstrem —
  berasal dari `ValidateWorkoutUseCase`/`workoutTotals` T23.1 yang sudah di-merge, di luar scope T23.2a.

## 10. Cara menguji (untuk pemilik proyek)
`./gradlew :data:testDebugUnitTest --tests '*Workout*'` dan
`./gradlew :data:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.ridecomp.data.db.RideCompMigrationTest`
