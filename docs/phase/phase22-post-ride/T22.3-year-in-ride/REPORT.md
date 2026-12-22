---
Phase: phase22-post-ride
Status: done
Depends on: T22.0 (mockup), T22.1, T22.2
Related: -
---

# Feature Report — T22.3: Rekap tahunan "Year in Ride"

**Tanggal:** 2026-12-22
**Branch:** `feature/T22.3-year-in-ride`
**Status:** Diterima pemilik 2026-12-22, merge ke `main`

## 1. Ringkasan
Kartu baru "Year in Ride" di tab Riwayat (di bawah "Ringkasan bulan ini") membuka layar rekap tahunan: total
jarak/waktu/tanjakan, jumlah ride, jumlah rekor pribadi (PR) tahun itu, bulan terbaik (jarak terjauh) dan ride
terpanjang tahun itu. Tombol ◀/▶ berpindah tahun kalender (zona waktu HP); tahun tanpa ride menampilkan empty
state. Tombol "BAGIKAN" merender kartu rekap jadi PNG off-screen dan membuka share sheet Android (pola sama
dengan share card ride di Fase 10/11, memakai infrastruktur `ShareCardFiles` yang sudah ada).

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `model/RideModels.kt` (+`MonthTotals`, `RideHighlight`, `YearSummary`) | Model rekap |
| Domain (`:core`) | `repository/ActivityRepository.kt` (+`ActivityYearRepository`) | Query rentang tahun, dipisah dari `ActivityRepository` (TooManyFunctions) |
| Domain (`:core`) | `repository/BestEffortRepository.kt` (+`countRecordsBetween`) | Jumlah PR dalam rentang tanggal |
| Domain (`:core`) | `usecase/GetYearSummaryUseCase.kt` | Agregasi per bulan di `Dispatchers.Default`-setara (bukan `strftime` SQL, karena `started_at` UTC vs zona lokal) |
| Data (`:data`) | `db/dao/ActivityDao.kt` (+`getFinishedBetween`), `db/dao/BestEffortDao.kt` (+`countRecordsBetween`) | Query baca saja, tanpa migrasi skema |
| Data (`:data`) | `repository/ActivityYearRepositoryImpl.kt` (baru), `repository/BestEffortRepositoryImpl.kt` (+1 fungsi) | Implementasi Room |
| Presentation (`:feature-history`) | `viewmodel/YearInRideViewModel.kt`, `ui/YearInRideScreen.kt` | Layar + ViewModel baru |
| Presentation (`:feature-history`) | `ui/HistoryScreen.kt` (+`YearInRideEntryCard`), `di/HistoryFeatureModule.kt` | Entri navigasi + DI |
| App | `navigation/RideCompNavHost.kt`, `di/DataModule.kt`, `di/UseCaseModule.kt` | Route `year_in_ride`, registrasi repository & use case |

## 3. Dependency baru
Tidak ada.

## 4. Resource & siklus hidup
Tidak ada resource berat baru (tidak ada GPS/BLE/wakelock/service). Capture kartu share dipakai sekali per tap
("BAGIKAN"), komposisi `isSharing` dilepas begitu PNG selesai di-encode dan dibagikan (sama pola dengan
`ShareCardViewModel` Fase 10/11, tidak ada resource yang tertinggal).

## 5. Checklist kode
Mengikuti `10-FEATURE-CHECKLIST.md` ②:
- Arsitektur: `:core` murni Kotlin (tanpa Android), logika agregasi di `GetYearSummaryUseCase`, bukan di
  ViewModel; `ActivityYearRepository` dipisah untuk menghindari `TooManyFunctions` di `ActivityRepository`
  (pola sama `ActivityDayRepository`). UDF: event → ViewModel → UiState.
- Penamaan: `camelCase`/`PascalCase`/`SCREAMING_SNAKE` konsisten; sufiks satuan (`totalDistanceM`,
  `totalMovingS`, `totalAscentM`).
- Tidak ada `!!`, tidak ada magic number tanpa nama (`MS_PER_S`, `PNG_QUALITY` dikonstantakan).
- String UI tersedia di `values/` (en) dan `values-in/` (id).
- Error & konkurensi: tidak ada `GlobalScope`/`runBlocking`; dispatcher diinjeksi (`DispatcherProvider`, bukan
  `Dispatchers.Default` langsung — diperbaiki dari draf awal saat implementasi).
- Data: query baca saja, tanpa migrasi skema (tanpa kolom baru); `:core` tidak di main thread (semua `suspend`).
- UI: `YearInRideScreen` stateless + `@ThemePreviews`; recomposition terbatas (state lokal `remember` untuk
  `UnitFormatter`); kartu & tombol pakai target sentuh standar `:ui-common` (`BigButton`, `RideCompCard`).
- N/A: tidak ada perubahan resource siklus-hidup, tidak ada komponen manifest baru.

## 6. Hasil testing
- Unit test baru:
  - `GetYearSummaryUseCaseTest` (6 test): rentang tahun kalender per zona waktu, ride belum selesai diabaikan,
    bulan terbaik berdasar jarak, ride terpanjang, jumlah PR dalam rentang, tahun kosong, tahun default dari jam.
  - `YearInRideViewModelTest` (7 test): state awal tahun berjalan, navigasi tahun sebelumnya/berikutnya, event
    "Bagikan" menyalakan `isSharing`, navigasi "berikutnya" tidak melewati tahun berjalan, kegagalan query
    rekap ditangani (tidak crash), navigasi mundur cepat dua kali tidak tertimpa hasil query lama yang lambat.
- `./gradlew ktlintCheck detekt lint test koverVerify assembleDebug`: ✅ semua lulus (lihat transkrip sesi;
  tidak ada temuan ktlint/detekt baru, lint Security 0 temuan, `koverVerify` lulus ambang 80% `:core`).
- LeakCanary: tidak diuji berulang eksplisit (gap, lihat §9) — alur tidak membuka resource berumur panjang.
- StrictMode: logcat bersih dari pelanggaran kode kita (satu-satunya StrictMode log selama sesi berasal dari
  `MapLibre MapSnapshotter`, library pihak ketiga yang sudah dipakai sejak Fase 18, bukan dari kode T22.3).
- Uji perangkat: realme RMX3830 (Android 15), build **debug**. Alur dicoba: kartu "Year in Ride" muncul di
  tab Riwayat di bawah ringkasan bulan ini → buka layar → total/bulan terbaik/ride terpanjang/PR tampil benar
  untuk data ride yang ada → navigasi ◀ ke tahun tanpa data menampilkan empty state "Belum ada ride tahun ini"
  → ▶ kembali ke 2026 menampilkan data lagi → tombol "BAGIKAN" merender kartu dan membuka share sheet Android
  dengan gambar PNG. `logcat` bersih dari crash.

## 7. Keamanan
- Checklist review manual (§D, 13 poin): tidak ada input luar baru (semua data dari DB lokal), tidak ada
  komponen manifest baru, tidak ada data sensitif baru di log, file PNG share lewat `ShareCardFiles` yang
  sudah memakai FileProvider (direview Fase 10/11), tidak ada jaringan baru, tidak ada kredensial.
- Android Lint Security: 0 temuan (lihat `feature-history/build/reports/lint-results-debug.txt`: "No issues
  found").
- Secret scan: tidak relevan (tidak ada secret ditambahkan).
- Dependency baru: tidak ada.
- Komponen ter-export / izin baru: tidak ada.
- Risiko keamanan sisa: tidak ada yang baru.

## 8. Penyimpangan dari spesifikasi / RULE-EXCEPTION
Tidak ada. Tiga pilihan yang diajukan di rencana disetujui pemilik ("semuanya dong"):
share card dibangun sendiri di `:feature-history` (opsi A, menghindari `:feature-history` bergantung ke
`:feature-training`, ARCH-02), bulan terbaik berdasar jarak terjauh, rentang tahun mengikuti kalender
(1 Jan–31 Des zona lokal).

## 9. Risiko & bug yang diketahui
- Satu bug ditemukan & diperbaiki selama pengujian perangkat: baris navigasi tahun (◀ 2026 ▶) rusak di layar
  nyata — dua `BigButton` sama-sama `fillMaxWidth()` di dalam `Row` tanpa `weight`, membuat tombol kedua dan
  teks tahun terdorong keluar layar. Diperbaiki dengan `Modifier.weight(1f)` pada ketiga elemen + warna teks
  eksplisit. Diverifikasi ulang di perangkat, tampil benar.
- **Code review (`/code-review medium`) dijalankan dan semua 6 temuan sudah diperbaiki** (commit terpisah):
  (1) race kondisi navigasi tahun cepat — job lama dibatalkan sebelum memuat tahun baru, dan tahun yang
  diminta dilacak terpisah (`requestedYear`) dari state hasil yang belum selesai dimuat; (2) kegagalan query
  rekap kini ditangani, bukan crash (`isLoadFailed` + empty state); (3) semantik `countRecordsBetween`
  diperjelas (baris rekor, bukan jumlah ride) dan fake disamakan dengan DAO asli; (4) navigasi "berikutnya"
  dibatasi hingga tahun berjalan; (5) kegagalan capture kartu share (mis. OOM) ditangani tanpa crash; (6)
  string concatenation & magic number di layar dihilangkan. 2 unit test baru ditambahkan untuk (1) dan (2)
  (`YearInRideViewModelTest`, total 7 test), semua lulus.
- Belum diuji: LeakCanary dengan alur diulang ≥5×, build **release** (R8) di perangkat, layar 320 dp, light
  theme, serta kirim gambar nyata ke aplikasi target (share sheet dibuka dan menampilkan gambar, tapi aplikasi
  tujuan tidak benar-benar dipilih untuk mengonfirmasi penerimaan file).

## 10. Cara menguji (untuk pemilik proyek)
1. Buka tab **Riwayat** → kartu **"Year in Ride"** muncul di bawah "Ringkasan bulan ini".
2. Tap kartu → layar rekap tahun berjalan: total jarak/waktu/tanjakan/ride/PR, bulan terbaik, ride terpanjang.
3. Tap ◀/▶ untuk pindah tahun; tahun tanpa ride menampilkan "Belum ada ride tahun ini".
4. Tap **BAGIKAN** → share sheet Android terbuka dengan gambar rekap (PNG).
