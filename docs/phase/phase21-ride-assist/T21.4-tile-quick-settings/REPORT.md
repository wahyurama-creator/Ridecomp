---
Phase: phase21-ride-assist
Status: done
Depends on: -
Related: D-187 (RULE-EXCEPTION), T9.2 (widget, ACTION_START_RIDE), [BUGS.md](BUGS.md)
---

# Feature Report — T21.4: Tile Quick Settings "Mulai ride"

**Tanggal:** 2026-12-22
**Branch:** `feature/T21.4-tile-quick-settings`
**Status:** Menunggu review pemilik

## 1. Ringkasan
Tile Quick Settings baru "Mulai ride": pengguna menambahkannya sendiri ke panel Quick Settings
(seperti tile sistem lainnya), tap membuka layar persiapan ride ("Siap berangkat?") — aksi yang
sama persis dengan tombol "Mulai ride" di widget layar utama (T9.2). Tidak memulai rekaman
otomatis; pengguna tetap melalui alur persiapan (cek GPS, profil, dll.) seperti biasa.

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | — | Tidak ada, murni shortcut UI/intent |
| Data (`:data`) | — | Tidak ada |
| Platform (`:platform`) | — | Memakai ulang `R.drawable.ic_notification_ride` yang sudah ada |
| Presentation (`app`) | `RideTileService.kt` (baru), `AndroidManifest.xml`, `strings.xml`/`strings.xml` (values-in) | `TileService` baru; label & ikon tile; manifest entry `exported=true` + `BIND_QUICK_SETTINGS_TILE` |

## 3. Dependency baru
Tidak ada.

## 4. Resource & siklus hidup
| Resource | Diakuisisi | Dilepas | Diverifikasi dengan |
|---|---|---|---|
| — | — | — | Tile tidak memegang resource berat (bukan GPS/BLE/wakelock); hanya intent sekali tap |

## 5. Checklist kode
- Tanpa magic number/string baru di luar `WidgetConfig` yang sudah ada (dipakai ulang).
- Tanpa `!!`, tanpa `GlobalScope`/`runBlocking`.
- `@SuppressLint("StartActivityAndCollapseDeprecated")` + `@Suppress("DEPRECATION")` untuk overload
  `startActivityAndCollapse(Intent)` di API < 34 (satu-satunya overload yang ada pada rentang itu;
  lint tetap menandainya walau sudah digerbang `Build.VERSION.SDK_INT`).
- PendingIntent (API 34+) eksplisit + `FLAG_IMMUTABLE`.

## 6. Hasil testing
- Unit test baru: 0. `TileService` murni kelas framework Android (lifecycle `onStartListening`/
  `onClick`), tidak ada logika bisnis untuk diuji terisolasi; `:core` tidak tersentuh.
- `./gradlew ktlintCheck detekt lint`: ✅
- `./gradlew test koverVerify`: ✅ (tidak ada test baru, coverage `:core` tidak berubah)
- `./gradlew assembleDebug`: ✅
- LeakCanary/StrictMode: N/A (tidak ada resource/IO baru untuk dipantau)
- Uji perangkat: realme RMX3830 (Android 15), build debug via `adb install`. Tile ditambahkan ke
  Quick Settings lewat `adb shell cmd statusbar add-tile com.ridecomp.app.debug/com.ridecomp.app.RideTileService`
  (catatan: perlu nama paket **debug** `com.ridecomp.app.debug`, bukan `com.ridecomp.app`, karena
  `applicationIdSuffix = ".debug"`). Screenshot panel menunjukkan tile "Mulai ride" dengan ikon
  sepeda tampil benar. Tap tile → panel collapse otomatis, layar "Siap berangkat?" terbuka
  (screenshot dilampirkan di percakapan). `adb logcat` sesudahnya tanpa `FATAL`/crash.
  Tile dilepas lagi dari panel (`remove-tile`) setelah uji selesai.
  **Android 11 (vivo 1904) tidak diuji** — keputusan pemilik, dicatat sebagai gap diketahui
  (lihat §9).

## 7. Keamanan
- Checklist review manual (`11-SECURITY-RULES.md` §D):
  1. Input dari luar baru? Tidak — tile tidak menerima data, hanya `onClick()` tanpa parameter.
  2. Komponen manifest baru/`exported` berubah? **Ya** — `RideTileService` baru, `exported=true`
     (wajib untuk `TileService`). Lihat §8.
  3. Data sensitif baru disimpan/log/kirim? Tidak.
  4. File ditulis/dibaca/dibagikan? Tidak.
  5. PendingIntent? Ya, `FLAG_IMMUTABLE` + eksplisit (API 34+); di bawahnya `Intent` eksplisit biasa.
  6. Request jaringan? Tidak.
  7. SQL di luar `@Query`? Tidak.
  8. Rahasia/hardcoded credential? Tidak.
  9. Izin baru? `BIND_QUICK_SETTINGS_TILE` — bukan izin yang diminta app, melainkan izin yang
     melindungi komponen (hanya proses bertanda tangan sistem/System UI yang bisa bind).
  10. Dependency baru? Tidak.
  11. Error bisa membocorkan info? Tidak — tidak ada error path dengan data pengguna.
  12. Fitur debug aktif di release? Tidak — tile sama di semua build variant (bukan fitur debug).
  13. Menyentuh SMS/kontak darurat/share? Tidak.
- Android Lint Security: 0 temuan.
- Secret scan: bersih.
- Komponen ter-export: **Ya**, lihat §8 (RULE-EXCEPTION D-187).
- Risiko keamanan sisa: tile hanya membuka layar persiapan ride (sama dengan widget), tidak ada
  jalur data keluar; dilindungi izin sistem `BIND_QUICK_SETTINGS_TILE` sehingga app lain tidak bisa
  mem-bind tile ini.

## 8. Penyimpangan dari spesifikasi / RULE-EXCEPTION
`RideTileService` di `AndroidManifest.xml`: `exported="true"` + `android:permission=
"android.permission.BIND_QUICK_SETTINGS_TILE"`. Ini wajib secara platform — `TileService` tidak
bisa di-bind System UI kalau `exported=false`. Dimitigasi oleh izin sistem itu sendiri (tanda
tangan, hanya dimiliki System UI), bukan app pihak ketiga mana pun. Sudah disetujui eksplisit oleh
pemilik sebelum implementasi (lihat pertanyaan persetujuan di percakapan) dan tercatat di
[D-187](../../../reports/decisions/phase21-22-ride-assist-post-ride.md), serta entri baru di
threat model `11-SECURITY-RULES.md` §E.

## 8b. Code review
`/code-review medium`: 1 bug penting ditemukan & diperbaiki — `onClick()` tidak mengecek
`isLocked`/`unlockAndRun`, jadi tile tidak melakukan apa-apa saat dipakai dari lock screen (tile
Quick Settings bisa dijangkau dari lock screen, sistem menolak membuka activity di atas keyguard
tanpa `unlockAndRun`). Diperbaiki: `onClick()` sekarang membungkus peluncuran lewat
`if (isLocked) unlockAndRun { launch() } else launch()`. Sekalian dibenahi 1 nit (severity nit,
diperbaiki karena murah): `PendingIntent` tile memakai request code sendiri (`REQUEST_TILE_START`)
alih-alih berbagi `WidgetConfig.REQUEST_START` dengan widget — sebelumnya dengan
`FLAG_UPDATE_CURRENT` keduanya bisa saling menimpa record PendingIntent yang sama. 3 nit lain
(reminder gate, validasi range menit lampu di mapper, flush event sebelum crash) diterima sebagai
temuan kecil di luar scope T21.4 (tidak menyentuh kode tile), tidak diperbaiki.
Diuji ulang di perangkat fisik (RMX3830) setelah fix: tile tetap tampil & berfungsi normal (tap →
layar "Siap berangkat?"), `logcat` bersih. **Keterbatasan:** perangkat uji tidak memakai PIN/pola
lock (hanya swipe), sehingga kondisi keyguard benar-benar "locked" (`deviceLocked=1`) tidak bisa
disimulasikan tanpa mengubah setelan keamanan HP pribadi pemilik — fix memakai API resmi
`TileService.isLocked`/`unlockAndRun` sesuai dokumentasi Android, tidak diverifikasi end-to-end di
kondisi lock aktual.
Semua `ktlintCheck detekt lint test koverVerify assembleDebug` lulus lagi setelah fix.

## 9. Risiko & bug yang diketahui
- **Gap diketahui:** tile belum diuji di Android 11 (vivo 1904) — keputusan pemilik untuk hemat
  waktu, risiko dinilai rendah karena `TileService` API tersedia sejak API 24 (jauh di bawah
  minSdk 26) dan tidak memakai API spesifik versi tinggi selain overload
  `startActivityAndCollapse(PendingIntent)` yang sudah digerbang `SDK_INT` dengan fallback.
- Tile tidak menampilkan status "sedang riding" (state selalu `STATE_INACTIVE`, label statis) —
  beda dari tombol widget yang berubah jadi "Buka ride" saat sedang merekam. Disederhanakan karena
  acceptance criteria hanya minta tile "tampil dan berfungsi", bukan mencerminkan status rekaman;
  bisa ditingkatkan nanti bila pemilik minta.

## 10. Cara menguji (untuk pemilik proyek)
1. Install APK (debug atau release).
2. Buka Quick Settings → ikon pensil (Edit) → cari tile "Mulai ride" → tarik ke panel aktif.
3. Tap tile — pastikan panel collapse dan app terbuka ke layar "Siap berangkat?".
4. (Opsional) Hapus tile dari panel lewat Edit lagi.
