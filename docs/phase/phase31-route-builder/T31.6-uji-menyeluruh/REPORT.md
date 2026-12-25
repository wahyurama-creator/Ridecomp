---
Phase: phase31-route-builder
Status: done
Depends on: T31.5
Related: D-266, D-267, D-268
---

# Feature Report — T31.6: Uji menyeluruh

**Tanggal:** 2026-12-25
**Branch:** `feature/T31.6-uji-menyeluruh`
**Status:** Diterima pemilik 2026-12-25

## 1. Ringkasan
Seluruh alur dicoba di emulator: pengguna baru, unduh peta, buat rute, simpan, lalu ride sampai habis. Ada lima temuan, semuanya diperbaiki. Lihat [BUGS.md](BUGS.md). Atas permintaan pemilik, dua bug lama dari T27.5 (#9 bahasa tanggal, #10 angka tanjakan patah) ikut diperbaiki di sini.

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `EditableRoute`, `GetEditableRouteUseCase` | Ikut membawa ketinggian yang tersimpan. |
| Presentation (`:ui-common`) | `PlannerPins`, `RoutePlannerMap` | Pin tanpa `androidx.core`. Permintaan posisi peta yang lebih baru menang. |
| Presentation (`:feature-routes`) | `RoutePlannerViewModel`, `RouteDetailViewModel` | Peta pertama, ketinggian lama, dan syarat tombol "Ubah rute". |

## 3. Dependency baru
Tidak ada.

## 4. Resource & siklus hidup
Tidak ada resource baru.

## 5. Checklist kode
Mengikuti pola yang ada, tanpa teks baru.

## 6. Hasil testing
`./gradlew ktlintCheck detekt lint test koverVerify assembleDebug :app:assembleRelease`: lulus. Tes baru: 3, ditambah pemeriksaan di tes kasus 22 dan detail rute.

| Yang dicoba | Hasil |
|---|---|
| Build release (R8, bertanda tangan) | Pasang baru, onboarding, unduh peta, buat rute 4 titik, tutup putaran, simpan. 15,3 MB untuk arm64. |
| Ride simulasi satu putaran 4,95 km (build debug, GPS emulator) | Petunjuk belok dan sisa jarak benar. Keluar 130 m dari jalur memberi peringatan dan jalur balik, lalu petunjuk kembali. Sisa jarak di akhir 0,00 km dan waktu rute tercatat. |
| 301 rute, 102.641 titik (build debug) | Daftar bisa digulir, 7% frame terlambat, memori 107 MB. |
| Mode pesawat, peta dan cache dihapus | Rute lama tetap utuh dan bisa diubah. Rute baru menawarkan unduhan. |
| TalkBack | Titik ditambah di tengah peta, dihapus lewat daftar. Dicoba singkat dengan ketukan, suaranya tidak didengarkan. |
| Tema terang, satuan imperial, bahasa Inggris | Sesuai. |
| Data tanjakan dihapus, rute disimpan ulang | Total nanjak tetap ada. |

Belum diuji: HP asli dengan RAM kecil, ride sungguhan, pemulihan backup lama, dan ride di build release.

## 7. Keamanan
Tidak ada izin, komponen, atau akses jaringan baru.

## 8. Penyimpangan dari spesifikasi
Tidak ada.

## 9. Risiko & bug yang diketahui
Bila garis diubah saat data tanjakan tidak ada, ketinggian seluruh rute hilang dan layar menampilkan `--`. Ketinggian lama tidak cocok untuk garis baru.

## 10. Cara menguji
Tab Rute → Buat rute → Simpan → Ride rute ini.
