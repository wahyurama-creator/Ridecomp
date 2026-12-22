---
Phase: phase22-post-ride
Status: in-progress
Depends on: T22.0 (mockup)
Related: -
---

# Feature Report — T22.1: Simpan ride jadi rute ("Jadikan rute")

**Tanggal:** 2026-12-22
**Branch:** kerja langsung di `main` sesi ini (lihat catatan di §6)
**Status:** Menunggu review pemilik

## 1. Ringkasan
Tombol "Jadikan rute" baru di layar detail Riwayat (bagian "LAINNYA"): track GPS ride yang sudah
selesai disederhanakan (Douglas-Peucker, util yang sudah ada) dan disimpan sebagai rute baru, muncul
otomatis di tab Rute (Room `Flow`, tanpa kode tambahan di UI Rute). Tap ulang pada ride yang sama
mengganti rute yang sebelumnya dibuat dari ride itu (tanpa duplikat). Ride tanpa titik GPS
menampilkan banner gagal, bukan membuat rute kosong.

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `engine/route/RouteModels.kt` | `Route`/`NewRoute` dapat field `sourceRideId: Long?` |
| Domain (`:core`) | `repository/SettingsRepositories.kt` | `RouteRepository.findIdsBySourceRide(rideId)` baru |
| Domain (`:core`) | `usecase/RouteUseCases.kt` | `SaveRideAsRouteUseCase` baru: paging sample via `forEachSample`, simplifikasi, ascent dari `activity.totals.ascentM` (bukan dihitung ulang), simpan dulu baru hapus rute lama (urutan aman) |
| Data (`:data`) | `db/entity/RouteEntities.kt` | `RouteEntity.sourceRideId` + index, **tanpa foreign key** (pola sama dengan `bike_id` di `ActivityEntity`: hapus ride tidak menghapus rute turunannya) |
| Data (`:data`) | `db/dao/RouteDao.kt`, `repository/RouteRepositoryImpl.kt` | `findIdsBySourceRide` |
| Data (`:data`) | `db/RideCompDatabase.kt` | **Migrasi v11→v12** (`MIGRATION_11_12`): `ALTER TABLE routes ADD COLUMN source_ride_id` + index |
| Presentation (`:feature-history`) | `viewmodel/ActivityDetailViewModel.kt` | Event `SaveAsRoute`, `FileMessage.ROUTE_SAVED`/`ROUTE_FAILED`, `runFileAction` kini terima pesan gagal kustom |
| Presentation (`:feature-history`) | `ui/ActivityDetailScreen.kt` | Baris "Jadikan rute" di `MoreSection` (selalu tampil; use case yang menolak ride tanpa GPS) |
| DI | `app/di/UseCaseModule.kt`, `feature-history/di/HistoryFeatureModule.kt` | Wiring `SaveRideAsRouteUseCase` |
| Strings | `feature-history` `values/` + `values-in/` | `detail_save_as_route_title/_subtitle`, `detail_route_saved`, `detail_route_save_failed` |

## 3. Dependency baru
Tidak ada.

## 4. Resource & siklus hidup
Tidak ada resource baru (murni baca/tulis DB internal, tanpa GPS/BLE/wakelock/service).

## 5. Checklist kode
- Arsitektur: ✅ — logika di `SaveRideAsRouteUseCase` (`:core`), bukan di ViewModel; feature-history tetap hanya bergantung `:core`+`:ui-common`.
- Penamaan & gaya: ✅ — sufiks `UseCase`, nama rute `.trim().take(RouteConfig.MAX_NAME_LENGTH)` (konsisten dengan `ImportGpxUseCase`/`ReverseRouteUseCase`).
- Error & konkurensi: ✅ — tidak ada `!!`; kerja CPU (simplify+deteksi) di `withContext(dispatchers.default)`; tidak ada race (save selalu sebelum delete rute lama).
- Memori & baterai: ✅ — paging sample pakai `forEachSample` (chunk `ActivityConfig.TRACK_CHUNK_SIZE`, sudah ada), tanpa koleksi tak berbatas.
- Data: ✅ — migrasi eksplisit + test migrasi; tidak ada `fallbackToDestructiveMigration`.
- Keamanan: N/A — tidak ada input eksternal baru (data dari DB internal sendiri), tanpa komponen manifest baru.
- UI: ✅ — event→ViewModel→UiState (UDF), baris list reusable (`ListCardRow`).

## 6. Hasil testing
- Unit test baru (`:core`): 7 — `SaveRideAsRouteUseCaseTest` (simpan rute dari GPS; skip sample tanpa fix; ride tanpa GPS gagal; ride tidak ada gagal; tap ulang mengganti rute lama; distance dihitung dari fix GPS pertama bukan awal ride; ascent & nama dari ride).
- Unit test baru (`:feature-history`): 2 — simpan rute sukses (cek rute benar-benar tersimpan di repo), simpan rute gagal untuk ride tanpa GPS (cek banner `ROUTE_FAILED`, tidak ada rute tersimpan).
- Migrasi (`:data`, instrumented): `migrate_11_to_12_adds_source_ride_id_and_keeps_existing_routes` — rute lama (v11) tetap utuh, kolom baru bisa diisi, `all_migrations_open_on_latest_schema` tetap lulus.
- `./gradlew ktlintCheck detekt lint test koverVerify assembleDebug`: ✅ semua lulus.
- Coverage `:core`: tidak turun (koverVerify lulus, ambang 80%).
- LeakCanary / StrictMode: tidak diuji berulang (fitur tidak membuka Activity/View/listener baru — tanpa resiko leak); build debug diuji manual tanpa crash.
- Uji perangkat: **realme RMX3830, Android 15, build debug.** Alur penuh: buka ride "Gowes Pagi" (0,96 km, GPS) → scroll ke "LAINNYA" → tap "Jadikan rute" → banner "Tersimpan sebagai rute." → buka tab Rute → rute baru muncul (0,95 km, ↑10 m, dari totals ride asli) → tap rute → terbuka peta detail, bisa dinavigasi. Tap "Jadikan rute" lagi pada ride yang sama → rute lama diganti (tetap satu entri di tab Rute, tidak dobel). `adb logcat` bersih tanpa `FATAL`/crash di kedua percobaan.

## 7. Keamanan
- Checklist review manual (§D): tidak relevan — tidak ada input luar, komponen manifest, jaringan, atau data sensitif baru.
- Android Lint Security: 0 temuan baru (lint lulus).
- Secret scan: tidak relevan (tidak ada secret).
- Dependency baru: tidak ada.
- Komponen ter-export / izin baru: tidak ada.
- Risiko keamanan sisa: tidak ada.

## 8. Penyimpangan dari spesifikasi / RULE-EXCEPTION
Tidak ada. Keputusan desain (penamaan otomatis dari nama ride, replace-duplikat pakai `source_ride_id`,
migrasi v11→v12 dikerjakan di T22.1 bukan ditunda ke T22.2) dikonfirmasi pemilik sebelum implementasi —
dicatat [D-189](../../../reports/DECISIONS.md).

## 9. Risiko & bug yang diketahui
- Code review (`/code-review medium`) menemukan 2 bug penting sebelum perangkat diuji, keduanya sudah
  diperbaiki sebelum verifikasi akhir: (1) urutan hapus-lalu-simpan saat replace duplikat bisa
  kehilangan rute lama kalau simpan gagal/dibatalkan → dibalik jadi simpan-dulu-baru-hapus; (2)
  `cumDistanceM`/`distanceM` rute ikut jarak kumulatif ride sejak start, bukan sejak fix GPS pertama
  (salah kalau fix GPS telat beberapa ratus meter) → dikurangi offset titik pertama. 4 nit lain juga
  diperbaiki (ascent dari totals ride bukan dihitung ulang, nama ride di-trim, pesan gagal dedicated
  `ROUTE_FAILED`, baris UI selalu tampil + tombol tidak gating sendiri secara terpisah dari use case).
  Tidak ada bug terbuka.
- `RouteEntity.sourceRideId` sengaja **tanpa foreign key** (pola sama dengan `bike_id`): menghapus ride
  tidak menghapus rute turunannya (desain disengaja — rute yang sudah dipakai untuk navigasi tetap ada).

## 10. Cara menguji (untuk pemilik proyek)
1. Buka ride apa pun yang punya GPS di tab Riwayat → scroll ke bawah ke bagian "LAINNYA".
2. Tap "Jadikan rute" → muncul banner "Tersimpan sebagai rute."
3. Buka tab Rute → rute baru ada, bisa dibuka dan dinavigasi.
4. Tap "Jadikan rute" lagi pada ride yang sama → rute lama diganti, tidak jadi dobel.
