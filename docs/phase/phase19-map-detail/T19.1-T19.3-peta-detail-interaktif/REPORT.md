---
Phase: phase19-map-detail
Status: in-progress
Depends on: T18.2 (lanjutan, kartu peta snapshot D-175)
Related: D-177, D-178, D-179
---

# Feature Report — T19.1–T19.3: Halaman peta detail interaktif

**Tanggal:** 2026-12-11
**Branch:** `feature/T19.1-T19.3-map-detail`
**Status:** Menunggu review pemilik (T19.4 sebagian: uji perangkat dasar selesai, penutup fase belum)

## 1. Ringkasan
Tap area peta di kartu Rute atau Riwayat membuka halaman full-screen berisi `MapView` MapLibre hidup: geser/zoom/rotasi, tombol zoom +/-, tombol "tampilkan seluruh rute", toggle 2D/3D (pitch 60 derajat, bangunan 3D), penanda Mulai (hijau) dan Selesai (merah). Di Riwayat garis rute berwarna per kecepatan (biru lambat, kuning, merah cepat) dengan legenda; di Rute garis polos warna aksen (data kecepatan tidak ada). Bagian kartu selain peta tetap membuka detail ride/rute seperti sebelumnya.

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `ActivityConfig.MAP_DETAIL_MAX_POINTS` (1500) | Batas titik ride untuk halaman peta (grafik tetap 300). |
| UI bersama (`:ui-common`) | `RouteMapDetail.kt` (`RouteMapDetailScreen`), `SpeedGradient.kt`, `OfflineMapStyle.kt` (`isDetail`), `RouteMap.kt` (helper jadi `internal`), `ic_plus.xml`, string `map_detail_*` (en + in) | Layar stateless + MapView lifecycle; style detail menambah layer extrusion, `route_speed` (line-gradient, `lineMetrics`), `endpoints`. |
| Presentation | `:feature-routes` `RouteMapDetailViewModel`/`RouteMapDetailRoute`; `:feature-history` `ActivityMapDetailViewModel`/`ActivityMapDetailRoute`; `RoutesScreen`/`HistoryScreen` (peta kartu `clickable`) | Tidak ada ketergantungan antar fitur (ARCH-02). |
| App | `RideCompNavHost` (`route_map/{routeId}`, `activity_map/{activityId}`) | |

## 3. Dependency baru
Tidak ada. MapLibre 13.7.1 sudah di catalog; tile OpenFreeMap yang sudah dipakai. Tidak ada API key/akun.

## 4. Resource & siklus hidup
| Resource | Diakuisisi | Dilepas | Diverifikasi dengan |
|---|---|---|---|
| `MapView` (RouteMapDetail) | Composable masuk komposisi (`onCreate`), `onStart/onResume` mengikuti lifecycle | `DisposableEffect.onDispose`: `onPause/onStop/onDestroy` + observer dilepas | 7x buka-tutup halaman beruntun di RMX3830: tanpa crash; `dumpsys meminfo` Activities=1; tidak ada laporan LeakCanary di logcat |
| Jaringan tile | hanya saat `mapSource.isOnline` (`MapLibre.setConnected`) | | sama dengan `RouteMap` |
Terdaftar di 09-RELIABILITY-RULES §1 (baris MapView diperluas). Tidak ada GPS/BLE/wakelock di halaman ini.

## 5. Checklist kode
Tanpa `!!`, tanpa magic number (konstanta bernama), string di `strings.xml` (en + in), `collectAsStateWithLifecycle`, screen stateless, dispatcher diinjeksi (`DispatcherProvider` untuk konversi titik). Detekt: dua `@Suppress` beralasan (`SpreadOperator` pada vararg API MapLibre maks 100 stop; `TooManyFunctions` pada `AppRoutes`).

## 6. Hasil testing
- Unit test baru: 4 (`SpeedGradientTest`: tanpa garis, urutan fraksi & level lambat/cepat, kecepatan konstan, batas stop).
- `./gradlew ktlintCheck detekt lint test koverVerify assembleDebug`: BUILD SUCCESSFUL (lulus semua).
- Uji perangkat (realme RMX3830, Android 15, build debug via adb, 2026-12-11):
  - Riwayat: tap peta kartu membuka halaman; gradient kecepatan, marker, legenda, tombol tampil benar. 3D: bangunan extrusion muncul dari tile yang sama saat zoom dekat + pitch.
  - Rute: tap peta kartu membuka halaman, garis polos + marker.
  - Buka-tutup 7 kali beruntun + Home dan kembali: tanpa crash (`FATAL` 0), `Activities: 1`.
  - Tema gelap dan terang dicek; di tema terang tombol kontrol tak terlihat (warna sama dengan peta), diperbaiki dengan border tipis, lalu dicek ulang. Tema dikembalikan ke Gelap.
  - StrictMode: tidak ada pelanggaran dari halaman baru. Ada pelanggaran lama `IncorrectContextUse` dari `MapSnapshotter.createTextView` (kartu Riwayat/Rute, kode Fase 18/D-175, bukan dari Fase 19); dicatat di §9.
  - LeakCanary: tidak ada laporan di logcat sepanjang sesi.
- Uji ulang build release/R8: tidak dilakukan.

## 7. Keamanan
- Input luar: hanya titik dari DB lokal; tanpa intent/jaringan baru. Komponen ter-export / izin baru: tidak ada. Tidak ada data lokasi di log. Tile lewat HTTPS yang sama (D-90). Secret: tidak ada.
- Dependency baru: tidak ada. Lint Security lulus.

## 8. Penyimpangan dari spesifikasi / RULE-EXCEPTION
Tidak ada. Breakdown PHASE-PLAN digabung (D-179: T19.1 riset dilebur ke laporan ini).

## 9. Risiko & bug yang diketahui
- Belum diuji: layar 320 dp, rotasi layar/landscape, offline (tanpa jaringan, dengan cache/region), ride panjang (1500 titik) di HP low-end, build release.
- Bangunan 3D warna sama dengan bangunan datar sehingga di tema gelap kontras rendah (tidak diubah).
- Ride uji yang ada hanya garis lurus (data mock), jadi gradient kecepatan di jalur riil belum terlihat.
- StrictMode `IncorrectContextUse` dari `MapSnapshotter` (kartu D-175): temuan lama, belum ditulis di BUGS.md Fase 18; sebaiknya dibuat task terpisah.
- Penutup T19.4 (feature report final, acceptance pemilik) menunggu review.

## 10. Cara menguji (untuk pemilik proyek)
1. Riwayat: tap peta pada kartu ride, cek garis warna kecepatan, tombol 2D/3D, recenter, +/-.
2. Rute: tap peta kartu rute, cek garis dan marker.
3. Zoom dekat ke kota lalu tekan 2D/3D untuk melihat bangunan.
4. Buka-tutup halaman berkali-kali, pantau memori/LeakCanary.
