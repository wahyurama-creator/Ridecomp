---
Phase: phase27-advanced-maps
Status: done
Depends on: T27.3c (kartu Elevasi dan hitung ulang tanjakan)
Related: T27.4, D-256
---

# Feature Report — T27.5: Redesain halaman detail ride

**Tanggal:** 2026-12-24
**Branch:** `feature/T27.5-redesain-detail-ride`
**Status:** Diterima pemilik 2026-12-24

## 1. Ringkasan
Halaman detail ride punya bagian atas baru (jarak besar, waktu bergerak, rata-rata, tanjakan). Tiap kategori punya bentuk grafik sendiri:
kecepatan batang per km, elevasi bukit, detak jantung garis di atas pita zona, power kolom per zona, cadence kolom per rentang rpm.
Angka utama tampil besar di bawah grafik. Nilai dibaca dengan menyentuh atau menggeser grafik.

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `SplitUseCases.kt`, `LoadActivityAnalysisUseCase`, `ZoneCounter` | Kecepatan per km/mil dan waktu per rentang cadence, dihitung dalam satu kali baca data bersama zona |
| Komponen (`:ui-common`) | `ColumnCharts.kt`, `ChartTouch.kt`, `RideChart.kt`, 4 ikon | `ZoneBars` dihapus, tidak dipakai lagi |
| UI | `RideSections.kt`, `SectionNumbers.kt`, `ActivityDetailScreen.kt`, `ActivityDetailViewModel` | Sesuai [mockup](https://claude.ai/artifact/45sP929AqKYUhFE6XeznaN); halaman memuat ulang saat profil berubah |
| Test | `SplitUseCasesTest`, `ActivityDetailViewModelTest`, `ActivityDetailActionsTest` | `HistoryViewModelsTest` dipecah karena terlalu besar |

Panjang batang mengikuti jarak ride: 0,2 km untuk ride sampai 2 km, 1 km sampai 30 km, 5 km sampai 150 km.

## 3. Dependency baru
Tidak ada.

## 4. Resource & siklus hidup
Tidak ada GPS, BLE, wakelock, service, atau file baru.

## 5. Hasil testing
| Pemeriksaan | Hasil |
|---|---|
| `ktlintCheck detekt lint test koverVerify assembleDebug` | BUILD SUCCESSFUL (2026-12-24) |
| Emulator, ride buatan 24,6 km dengan sensor | Semua grafik, zona, dan sentuhan sesuai; batang yang disentuh menunjukkan km yang benar |
| Ride 120 km, 1,5 km, dan ride tanpa jarak | Tampil benar setelah perbaikan |
| Tema terang, satuan mil, bahasa Inggris | Benar, kecuali bahasa tanggal (BUGS #9) |
| 720 × 1280 dengan huruf 1,3× | Benar setelah perbaikan |
| Log | Tidak ada crash, pelanggaran StrictMode dari app, atau kebocoran memori |
| Review | Review agent, semua temuan ada di [BUGS.md](BUGS.md) |

Tidak diuji: HP fisik, build release, TalkBack, ride rekaman asli dengan sensor, kartu "Perkiraan zona power" di emulator.
Muat ulang zona setelah profil diisi hanya diuji dengan unit test setelah diperbaiki.

## 6. Keamanan (checklist §D)
| Poin | Jawaban |
|---|---|
| Input luar | Tidak ada yang baru |
| Data keluar | Tidak ada |
| Penyimpanan | Tidak berubah |
| Lainnya | Tidak berubah |

## 7. Penyimpangan dari spesifikasi / RULE-EXCEPTION
Grafik power tanpa FTP di mockup D5 tidak dibuat: app selalu punya perkiraan FTP dari berat badan.

## 8. Risiko & batas yang diketahui
- "Tercepat" adalah kecepatan sesaat, bukan nilai batang paling terang; dijelaskan di ⓘ.
- Batang terakhir digambar selebar yang lain walau jaraknya kurang dari satu bagian penuh.
- Di layar kecil, tidak semua kolom punya angka di atasnya.
