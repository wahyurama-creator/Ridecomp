---
Phase: phase16-training-coach
Status: done
Depends on: T16.5 (BottomNav redesign, FAB Ride)
Related: T16.5-bottomnav-redesign/BUGS.md (BUG-fab-content-overlap)
---

# Feature Report — T16.10: Perbaikan konten ketutup FAB Ride & kapsul abu-abu

**Tanggal:** 2026-12-10
**Branch:** `feature/T16.10-fix-fab-content-overlap`
**Status:** Menunggu review pemilik

## 1. Ringkasan
Uji manual sebagai user awam (setelah T16.9 mulai dikerjakan) menemukan dua masalah visual pada FAB "Ride" (BottomNav, T16.5), keduanya diperbaiki di task ini:
1. **BUG-fab-content-overlap**: item/kartu paling bawah di hampir semua layar (Home, Latihan, Setelan) tertutup separuh oleh kapsul FAB dan tidak bisa discroll lepas. Diperbaiki dengan menambah padding bawah konten sebesar tinggi kenaikan FAB, di satu titik (`RideCompApp.kt`).
2. **Kapsul `surfaceAlt` di belakang lingkaran FAB** terlihat sebagai blok abu-abu yang mengganggu (atas permintaan langsung pemilik setelah melihat hasil perbaikan #1). Dihapus — FAB kini hanya lingkaran oranye + label.

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Presentation (`:app`) | `RideCompApp.kt` | `Scaffold`'s content `Modifier.padding(innerPadding)` ditambah `.padding(bottom = RideCompDimens.bottomNavFabRise)` saat BottomNav tampil (`hasBottomBar`). Root cause: `NavFabCapsule` dinaikkan via `Modifier.offset()` yang tidak menambah ukuran layout terukur, sehingga `innerPadding` Scaffold tidak pernah menghitung bagian kapsul yang menonjol di atas bar. (D-166) |
| Presentation (`:ui-common`) | `component/Navigation.kt` (`NavFabCapsule`) | Hapus `.background(colors.surfaceAlt, RoundedCornerShape(...))` dari `Column` pembungkus FAB — kapsul kini transparan. (D-167) |

## 3. Dependency baru
Tidak ada.

## 4. Resource & siklus hidup
N/A — murni perubahan layout padding, tidak ada resource berat.

## 5. Checklist kode
- Arsitektur: perubahan di `:app` (root scaffold), tidak melanggar batas layer. ✅
- Tidak ada magic number baru: pakai `RideCompDimens.bottomNavFabRise` yang sudah ada (bukan literal dp baru). ✅
- Tidak ada `!!`, catch kosong, `GlobalScope`/`runBlocking`. ✅ (tidak relevan, tidak ada coroutine di perubahan ini)

## 6. Hasil testing
- `./gradlew ktlintCheck detekt lint test koverVerify assembleDebug`: ✅ semua lulus.
- `scripts/check-docs-links.sh` & `scripts/check-status-sync.py`: exit 0.
- Uji perangkat fisik (install APK debug, device Android 15, 720×1600 320dpi), mode gelap & terang:
  - Home: jarak antara "MULAI RIDE" dan BottomNav bertambah sedikit (sesuai ekspektasi, bukan regresi tampilan).
  - Setelan: baris "Lisensi open source" & "Developer" (sebelumnya kepotong FAB) kini tampil penuh di atas FAB.
  - Latihan: card "Rencana latihan" (sebelumnya teks "...persiapan lomba, Gran Fondo)" kepotong FAB) kini terbaca penuh.
  - FAB: lingkaran oranye + label "Ride" tanpa kapsul abu-abu di belakangnya, divider bar tetap rapi (tidak terpotong), diverifikasi gelap & terang.
- LeakCanary: 0 Distinct Leaks (dicek sebelum perbaikan, baseline bersih).

## 7. Keamanan
Tidak relevan — perubahan padding UI murni, tidak menyentuh input luar, izin, atau komponen export.

## 8. Penyimpangan dari spesifikasi / RULE-EXCEPTION
Tidak ada.

## 9. Risiko & bug yang diketahui
Tidak ada risiko baru. Bug lama (BUG-fab-content-overlap, T16.5/BUGS.md) ditandai fixed oleh task ini.

## 10. Cara menguji (untuk pemilik proyek)
1. Install APK debug, buka layar Setelan, scroll ke bawah — pastikan baris "Developer" & teks footer tampil penuh di atas FAB, tidak kepotong.
2. Buka layar Latihan, scroll ke bawah — pastikan card "Rencana latihan" & pesan "Belum ada beban latihan..." tidak ketutup FAB.
3. Ulangi di mode terang (Setelan → Tampilan → Terang).
