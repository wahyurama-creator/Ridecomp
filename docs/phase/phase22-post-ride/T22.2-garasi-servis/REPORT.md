---
Phase: phase22-post-ride
Status: done
Depends on: T7.3 (garasi sepeda dasar), T22.0 (mockup)
Related: -
---

# Feature Report — T22.2: Garasi sepeda + pengingat servis

**Tanggal:** 2026-12-22
**Branch:** `feature/T22.2-garasi-servis`
**Status:** Menunggu review pemilik

## 1. Ringkasan
T7.3 (fase sebelumnya) sudah membangun dasar garasi sepeda (model komponen, batas km, layar
Garasi/Komponen, reset "Sudah diganti"). T22.2 melengkapi dua hal yang belum ada: (1) **notifikasi
sistem** sungguhan setelah ride disimpan, saat sebuah komponen baru saja melewati batas km-nya —
bukan cuma banner sebelum ride seperti sebelumnya; dan (2) **restyle UI** daftar komponen mengikuti
mockup T22.0: status 3 tingkat (Aman/Mendekati batas/Lewat batas, hijau/kuning/merah) dengan tombol
"Sudah diganti" inline langsung di baris komponen (dengan dialog konfirmasi, karena aksi ini
mereset jarak komponen ke 0 dan tidak bisa dibatalkan).

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `model/BikeComponents.kt` | `WearStatus` enum (OK/NEAR/DUE), `ComponentWear.status` (ambang NEAR = 80% dari batas), `BikeComponent.notifiedDue` |
| Domain (`:core`) | `model/RideModels.kt` | `Activity.bikeId` (sudah ada di entity, belum pernah dipetakan ke domain — ditambahkan agar tahu sepeda mana yang baru dipakai) |
| Domain (`:core`) | `usecase/BikeComponentUseCases.kt` | `SaveComponentUseCase` hanya reset `notifiedDue` bila `limitM`/`initialDistanceM`/`installedAtMs` berubah (ganti nama saja tidak reset); `FindDueComponentsUseCase` (baca murni) + `MarkComponentsNotifiedUseCase` (tulis, dipanggil hanya setelah notifikasi benar-benar tampil) menggantikan desain awal satu use case yang menandai "sudah dinotifikasi" sebelum notifikasi dikonfirmasi tampil |
| Data (`:data`) | `db/entity/BikeComponentEntity.kt`, `repository/BikeComponentRepositoryImpl.kt` | Kolom `notified_due` |
| Data (`:data`) | `db/RideCompDatabase.kt` | **Migrasi v12→v13** (`MIGRATION_12_13`): `ALTER TABLE bike_components ADD COLUMN notified_due INTEGER NOT NULL DEFAULT 0` |
| Data (`:data`) | `mapper/ActivityMappers.kt` | `bikeId` dipetakan di `toDomain()` |
| Platform (`:platform`) | `reminder/ComponentServiceNotifier.kt` (baru) | Notifikasi lokal via channel terpisah dari `ride_recording`; ID notifikasi per-sepeda (`2002 + bikeId % 1000`) agar notifikasi sepeda berbeda tidak saling timpa; `show()` mengembalikan `false` bila notifikasi tidak diizinkan/gagal ditampilkan, sehingga flag `notifiedDue` tidak ditulis (retry ride berikutnya) |
| Platform (`:platform`) | `reminder/ComponentServiceCheck.kt` (baru, dalam file sama) | Orkestrasi: ambil `bikeId` dari ride yang baru disimpan → `FindDueComponentsUseCase` → bila notifikasi tampil, `MarkComponentsNotifiedUseCase` |
| Platform (`:platform`) | `service/RecordingDependencies.kt`, `service/RecordingService.kt` | `checkComponentServiceDue(activityId)` dipanggil **sebelum** `stopRide()` (yang memicu `stopSelf()` → `onDestroy()` → scope coroutine service dibatalkan) agar panggilan tidak terpotong |
| DI | `app/di/UseCaseModule.kt`, `app/di/PlatformModule.kt` | Wiring use case baru + `ComponentServiceCheck` |
| Presentation (`:feature-ride`) | `model/ProfileLabels.kt` | `WearStatus.labelRes()` |
| Presentation (`:feature-ride`) | `ui/ComponentScreen.kt` | `ComponentRow` restyle: label status 3 tingkat + warna, tombol "Sudah diganti" inline saat `wear.isDue` |
| Presentation (`:feature-ride`) | `viewmodel/BikesViewModel.kt`, `ui/BikesScreen.kt` | Alur konfirmasi `AskReplaceComponent`/`ConfirmReplaceComponent`/`DismissReplaceComponent` + `ConfirmDialog` (pola sama dengan konfirmasi hapus yang sudah ada) |
| Strings | `platform` & `feature-ride` `values/` + `values-in/` | Teks notifikasi servis, label status 3 tingkat, teks konfirmasi reset komponen |

## 3. Dependency baru
Tidak ada.

## 4. Resource & siklus hidup
| Resource | Diakuisisi | Dilepas | Diverifikasi dengan |
|---|---|---|---|
| Notification channel/ID `component_service` | `ComponentServiceNotifier.createChannel()` saat `show()` dipanggil | Notifikasi otomatis dibersihkan sistem saat dibuka/di-swipe; tidak ada resource yang perlu dilepas manual | Dicoba manual di RMX3830 (lihat §6, §10) |
| Tidak ada GPS/BLE/wakelock/service baru | — | — | — |

## 5. Checklist kode
Mengacu `10-FEATURE-CHECKLIST.md` §②:
- [x] `:core` tanpa import Android (ARCH-01); `:feature-ride` tidak impor `:data`/`:platform` (ARCH-02)
- [x] Logika bisnis (cari komponen due, reset notifiedDue) di UseCase `:core`, bukan di ViewModel/Service (ARCH-04, ARCH-08)
- [x] Mapper eksplisit (`ActivityMappers.toDomain()`)
- [x] UDF: `AskReplaceComponent`/`ConfirmReplaceComponent` → ViewModel → `BikeEditorUiState`
- [x] Tidak ada `!!`, magic number (ambang NEAR 80% jadi konstanta `NEAR_FRACTION`, ID notifikasi jadi konstanta), `when` exhaustive tanpa `else` untuk `WearStatus`/`RideAction`
- [x] String & warna dari resource/tema; teks `id` & `en` lengkap
- [x] Tidak ada catch kosong; tidak ada `GlobalScope`/`runBlocking`; dispatcher via Koin seperti pola yang ada
- [x] Setiap resource baru (notification channel) terdaftar di §4
- [x] Migrasi skema v12→v13 + test migrasi (`RideCompMigrationTest`)
- [x] Checklist keamanan manual §D dijawab — lihat §7

## 6. Hasil testing
- Unit test baru/diubah (`:core`):
  - `a status of near appears from 80 percent of the limit`
  - `a due part is found once, not again after it is marked notified`
  - `a not-yet-shown notification is not marked, so the next ride retries`
  - `renaming a part keeps it notified, a changed limit notifies again`
- Instrumented (`:data` androidTest, RMX3830): `migrate_12_to_13_adds_notified_due_defaulting_to_false`, `all_migrations_open_on_latest_schema`, 11/11 test migrasi lulus
- `./gradlew ktlintCheck detekt lint test koverVerify assembleDebug`: ✅ BUILD SUCCESSFUL (dijalankan ulang setelah semua perbaikan code review)
- `scripts/check-docs-links.sh`, `scripts/check-status-sync.py`: ✅ exit 0
- LeakCanary/StrictMode: tidak ada komponen baru yang memegang Context/View jangka panjang; tidak diuji terpisah (tidak ada resource berat baru)
- Uji perangkat (RMX3830, build debug):
  - Tambah komponen baru → status "Aman" hijau tampil benar
  - Komponen dengan jarak "sudah dipakai" melebihi batas → status "Lewat batas" merah + bar penuh + tombol "Sudah diganti" inline tampil
  - Tap "Sudah diganti" → dialog konfirmasi tampil → konfirmasi → komponen reset ke "0 / <batas> km", status kembali "Aman"
  - Tidak ada crash di logcat selama pengujian
  - **Belum diuji**: notifikasi sistem setelah ride sungguhan tersimpan (butuh ride GPS nyata yang menempuh jarak melebihi batas komponen; device uji tidak punya app mock-location dan pemilik memilih untuk tidak menginstal tooling tambahan sekarang). Logika pemicunya sudah diverifikasi lewat unit test (§di atas) dan pembacaan kode `RecordingService.perform()`. Lihat `BUGS.md` dan §9.

## 7. Keamanan
- Checklist review manual (§D, ringkas):
  1. Input luar baru? Tidak — hanya baca `bikeId` dari ride yang sudah tersimpan di DB sendiri.
  2. Komponen manifest baru? Tidak.
  3. Data sensitif baru disimpan/log? Tidak (nama komponen & jarak, bukan lokasi/token).
  4. File baru? Tidak.
  5. PendingIntent baru? Tidak (notifikasi tanpa aksi/tap-intent di versi ini).
  6. Request jaringan baru? Tidak.
  7. SQL di luar `@Query` berparameter? Tidak (hanya `ALTER TABLE` migrasi, literal tetap).
  8. Rahasia/hardcoded credential? Tidak.
  9. Izin baru? Tidak (notifikasi runtime permission sudah ada sejak fitur notifikasi training existing).
  10. Dependency baru? Tidak.
  11. Error bisa bocor info? Tidak — tidak ada try/catch baru yang menampilkan detail ke UI.
- Android Lint Security: 0 temuan baru.
- Secret scan: bersih (pre-commit hook).

## 8. Penyimpangan dari spesifikasi / RULE-EXCEPTION
- String generik jenis komponen (`component_type_chain`, dst.) terduplikasi antara `:platform` (untuk teks notifikasi) dan `:feature-ride` (untuk UI), karena `:platform` tidak boleh bergantung pada `:feature-ride` (ARCH-02 pembatasan arah dependency). Diterima sebagai trade-off kecil, dicatat sebagai temuan nit di `BUGS.md` (wontfix, bukan bug perilaku).

## 9. Risiko & bug yang diketahui
Lihat `BUGS.md` di folder task ini — dua putaran `/code-review medium`: putaran pertama (7 temuan,
6 diperbaiki, 1 duplikasi string diterima wontfix) dan putaran kedua setelah itu (4 temuan baru,
semua diperbaiki: try/catch pelindung sebelum `stopRide()`, cek level channel notifikasi, ID
notifikasi anti-tabrakan, update kolom tunggal anti-race saat menandai notifikasi).
Risiko sisa: jalur notifikasi-setelah-ride belum diuji end-to-end dengan ride GPS sungguhan di perangkat (lihat §6, §10).

## 10. Cara menguji (untuk pemilik proyek)
1. Buka Setelan → Sepeda saya → pilih sepeda → scroll ke "Komponen" → "Tambah komponen", isi "Sudah dipakai" lebih besar dari "Ganti/servis setelah" → simpan. Komponen harus langsung tampil "Lewat batas" (merah) dengan tombol "Sudah diganti" di barisnya.
2. Tap "Sudah diganti" → harus muncul dialog konfirmasi ("Jaraknya kembali ke 0 km...") → konfirmasi → komponen kembali "Aman" dan jaraknya 0.
3. **Untuk menguji notifikasi sistem**: pasang satu komponen dengan batas kecil (mis. 1 km) di sepeda yang aktif dipakai, lalu lakukan ride sungguhan (GPS, luar ruangan) sampai jarak total sepeda melewati batas itu, simpan ride. Notifikasi sistem "… lewat batas servis" harus muncul sekali saja (tidak berulang di ride berikutnya selama belum diganti/batas tidak berubah).
