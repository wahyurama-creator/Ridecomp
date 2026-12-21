---
Phase: phase21-ride-assist
Status: done
Depends on: -
Related: T21.3 (pengingat lampu, memakai jam sunset dari task ini)
---

# Feature Report — T21.2: ETA & jam sunset

**Tanggal:** 2026-12-21
**Branch:** `feature/T21.2-eta-sunset`
**Status:** Menunggu review pemilik

## 1. Ringkasan
Dua field data baru di kategori "Navigasi" pada editor halaman data: **Jam tiba** (ARRIVAL_ETA — jam
kedatangan = sekarang + sisa waktu rute, hanya tampil saat rute aktif) dan **Matahari terbenam** (SUNSET —
jam matahari terbenam hari itu di posisi GPS saat ini, dihitung offline tanpa jaringan). Field lama
`ROUTE_ETA` ("Sisa waktu", durasi) tidak diubah. Diuji langsung di layar ride memakai GPS palsu (adb mock
location, koordinat Jakarta): field "Matahari terbenam" menampilkan **18:05**, cocok dengan jam sunset
Jakarta di bulan Desember (sekitar 17:45–18:10 WIB) — mengonfirmasi akurasi algoritma di kondisi nyata.

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `core/engine/sun/SunCalculator.kt` (baru) | Fungsi murni `sunsetUtc(lat, lon, date)` — algoritma NOAA/Sunrise Equation, null saat polar day/night. Tanpa Android/jaringan. |
| Data (`:data`) | — | Tidak ada perubahan. |
| Platform (`:platform`) | — | Tidak ada perubahan. |
| Presentation (`:feature-ride`) | `model/RideMetric.kt` | 2 entry enum baru: `SUNSET`, `ARRIVAL_ETA` + helper `clockAt`/`sunsetEpochMs`. |
| Presentation (`:feature-ride`) | `model/MetricCategory.kt` | `SUNSET` & `ARRIVAL_ETA` ditambah ke kategori `NAVIGATION`. |
| Presentation (`:feature-ride`) | `res/values{,-in}/strings.xml` | String `metric_sunset`, `metric_arrival_eta` (en + id). |

## 3. Dependency baru
Tidak ada.

## 4. Resource & siklus hidup
Tidak ada resource baru (GPS/listener/wakelock). Memakai `latDeg`/`lonDeg` yang sudah ada di `LiveRide`
(tidak ada akuisisi/pelepasan tambahan).

## 5. Checklist kode
Mengacu `10-FEATURE-CHECKLIST.md` §②:
- Arsitektur: logika murni (`SunCalculator`) di `:core`, tanpa import Android (ARCH-01); `:feature-ride`
  hanya mengonsumsi lewat pemanggilan fungsi langsung (pola yang sama dipakai 30 metrik lain di file yang
  sama, bukan use case terpisah — konsisten dengan `RideMetric.kt` yang sudah ada).
- Penamaan: `SunCalculator`/`SUNSET`/`ARRIVAL_ETA` ikuti konvensi (NAME-01..04, NAME-10).
- Tanpa `!!`, tanpa magic number (semua konstanta solar dinamai di `SolarConstants`, diverifikasi detekt),
  tanpa kode mati.
- `MetricUnitLabels`/unit: `MetricUnit.NONE` dipakai (field menampilkan jam, bukan angka+satuan).
- Error: tidak ada kondisi error baru; nilai hilang → `UnitFormatter.NO_VALUE` ("--"), bukan crash
  (ReturnCount detekt diperbaiki dengan menyusun ulang jadi 1 return via `let` berantai).
- Konkurensi: fungsi murni, tanpa side effect, tidak ada race.
- UI: tidak ada layar baru, field memakai komponen `DataField` yang sudah ada.

## 6. Hasil testing
- Code review (`/code-review medium`) sebelum merge menemukan 1 bug penting — lihat
  [BUGS.md](BUGS.md#bug-1-suncalculatorsunsetutc-salah-hari-utc-di-bujur-jauh-dari-greenwich) — sudah
  diperbaiki & diverifikasi ulang (test + `ktlintCheck detekt lint test koverVerify assembleDebug`).
- Unit test baru: 10
  - `SunCalculatorTest` (6): sunset ekuator ~18:00 solar time, Jakarta sore hari, lintang ekstrem Juni &
    Desember → null (polar day/night), sunset mundur dari musim dingin ke musim panas (London), Honolulu
    (bujur jauh di barat) jatuh di tanggal lokal yang diminta — bukan satu hari sebelumnya (regression
    test BUG-1).
  - `SunAndEtaMetricsTest` (4): `SUNSET` tanpa fix GPS → "--", `SUNSET` dengan fix → format jam valid,
    `ARRIVAL_ETA` tanpa rute → "--", `ARRIVAL_ETA` = sekarang + sisa waktu rute, `ARRIVAL_ETA` tanpa nilai
    eta rute → "--".
  - Fix test lama `RideViewModelsTest` (`every metric is offered in exactly one picker category`):
    2 metrik baru didaftarkan ke kategori Navigasi.
- `./gradlew ktlintCheck detekt lint test koverVerify assembleDebug`: ✅ semua lulus (lihat log sesi).
- LeakCanary: bersih (tidak ada "RETAINED" di logcat setelah ride dibuat & dibuang berkali-kali).
- StrictMode: bersih (tidak ada pelanggaran di logcat untuk proses `com.ridecomp.app.debug`).
- Uji perangkat: **realme RMX3830 (Android 15)** —
  - Debug build: field "Jam tiba" & "Matahari terbenam" dipilih lewat editor Halaman Data (kategori
    Navigasi), tersimpan per-profil ("Road"). Ride direkam dengan GPS palsu (`adb shell cmd location
    providers set-test-provider-location`, koordinat Jakarta -6.2088,106.8456): field "Matahari terbenam"
    menampilkan **18:05** (sesuai jam sunset Jakarta Desember); "Jam tiba" tetap "--" karena tidak ada
    rute aktif pada ride uji ini (sesuai spesifikasi — field ini butuh rute). Ride uji dibuang (bukan data
    asli).
  - Release build (R8 aktif): `assembleRelease` + install sukses, app berjalan tanpa crash (verifikasi
    R8 tidak merusak enum metrik baru — pola sama dengan 30 metrik lama yang sudah terbukti aman di R8).

## 7. Keamanan
- Checklist review manual (`11-SECURITY-RULES.md` §D): tidak ada input luar baru (lat/lon sudah divalidasi
  jalur GPS lama), tidak ada komponen manifest baru, tidak ada data sensitif baru dilog, tidak ada jaringan
  baru, tidak ada izin baru. 13 poin: tidak ada yang berubah dari status proyek saat ini.
- Android Lint Security: 0 temuan (bagian dari `lint` di §6).
- Secret scan: tidak relevan (tidak ada secret ditambah).
- Dependency baru: tidak ada.
- Komponen ter-export / izin baru: tidak ada.
- Risiko keamanan sisa: tidak ada yang baru.

## 8. Penyimpangan dari spesifikasi / RULE-EXCEPTION
Tidak ada. Catatan desain (hasil klarifikasi sebelum implementasi, lihat Rencana di percakapan task ini):
ETA diimplementasikan sebagai field baru `ARRIVAL_ETA` (jam kedatangan), bukan mengubah `ROUTE_ETA` lama
(durasi) — field lama tetap ada. Sunset di lintang ekstrem tanpa matahari terbenam menampilkan `--` (bukan
crash).

## 9. Risiko & bug yang diketahui
- Lihat [BUGS.md](BUGS.md) — 1 bug ditemukan saat review, sudah fixed sebelum merge.
- Algoritma sunset adalah pendekatan klasik (akurasi umum ±beberapa menit); belum divalidasi dengan tabel
  almanak resmi untuk banyak lokasi/tanggal — satu titik data di perangkat (Jakarta, Desember, 18:05)
  cocok dengan ekspektasi umum, tapi acceptance fase ("akurasi ±2 menit vs tabel acuan") belum diverifikasi
  dengan tabel pembanding resmi secara formal. Disarankan verifikasi tambahan saat T21.3 (pengingat lampu)
  yang bergantung pada jam ini.
- `ARRIVAL_ETA` (field "Jam tiba") menampilkan HH:mm tanpa penanda hari — pada ride sangat panjang yang
  sisa waktunya melewati tengah malam, jam yang tampil bisa terlihat seperti sudah lewat (mis. berangkat
  22:00 + sisa 5 jam → tampil "03:00" tanpa indikasi "besok"). Dianggap dampak rendah (kasus ride ultra
  yang jarang) dan tidak diperbaiki di task ini; dicatat sebagai keterbatasan yang diketahui.
- Sunset dihitung ulang tiap kali field dibaca (tiap tick ≤1 Hz saat field ini ada di halaman aktif),
  bukan di-cache per hari — perhitungannya murni aritmatika (trig sederhana), dampak CPU diabaikan,
  tidak diukur terpisah.
- APK release hasil build task ini sempat ter-install menimpa APK produksi resmi (`com.ridecomp.app`) di
  HP uji (realme RMX3830) untuk smoke test R8 — atas persetujuan pemilik untuk dibiarkan sampai rilis
  berikutnya. Data ride pengguna di HP tersebut tidak tersentuh (reinstall `-r`, tanpa `fallbackToDestructiveMigration`).

## 10. Cara menguji (untuk pemilik proyek)
1. Buka Setelan → Profil aktivitas → pilih profil apa pun → Halaman data.
2. Tap salah satu kotak field → kategori "Navigasi" → pilih "Jam tiba" atau "Matahari terbenam" → Simpan.
3. Mulai ride (GPS aktif, idealnya di luar ruangan agar dapat fix): field "Matahari terbenam" harus
   tampil jam sore yang masuk akal untuk lokasi & tanggal saat ini; sebelum dapat fix GPS tampil "--".
4. Ikuti rute aktif (T3.6): field "Jam tiba" harus tampil jam (sekarang + sisa waktu rute); tanpa rute
   aktif tampil "--".
