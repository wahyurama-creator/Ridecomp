---
Phase: phase31-route-builder
Status: in-progress
Depends on: T31.1
Related: D-266
---

# Feature Report — T31.2: Aturan mengedit rute

**Tanggal:** 2026-12-25
**Branch:** `feature/T31.2-aturan-edit`
**Status:** Menunggu review pemilik

## 1. Ringkasan
Semua aturan mengubah rute ada di `:core`: tambah, sisip, geser, hapus, balik arah, tutup dan buka putaran, hapus semua, urungkan. Rute hanya berisi daftar titik dan tanda putaran. Garisnya dihitung dari situ dan disimpan per pasangan titik, jadi hasil pencarian lama tidak bisa menimpa yang baru. Belum ada tampilan.

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `engine/planner/RoutePlan`, `PlanHistory` | Titik, putaran, dan 50 langkah urungkan. |
| Domain (`:core`) | `RoutePlanner` | Mencari satu bagian yang belum ada per panggilan. Bisa memasang lagi garis tersimpan dan mencari ulang garis lurus setelah peta diunduh. |
| Domain (`:core`) | `PlannedRoute` | Garis, jarak, boleh disimpan atau tidak, dan arti ketukan (titik, garis, atau tanah). |
| Domain (`:core`) | `RoadArea.way` | Ujung potongan sama persis dengan titiknya, supaya tidak ada titik kembar di sambungan. |

## 3. Dependency baru
Tidak ada.

## 4. Resource & siklus hidup
| Resource | Diakuisisi | Dilepas | Diverifikasi dengan |
|---|---|---|---|
| Potongan garis di memori | `findNext` | Paling banyak 300, yang lama dibuang | Kode |
| Jaringan jalan | `findNext` | `release()`, dipanggil layar di T31.3 | Unit test T31.1 |

## 5. Checklist kode
Data immutable, tidak ada `!!`, angka di `PlannerConfig`.

## 6. Hasil testing
Tes baru: `RoutePlanTest` (10) dan `RoutePlannerTest` (10). `./gradlew ktlintCheck detekt lint test koverVerify assembleDebug`: lulus.

| Kasus | Bukti |
|---|---|
| 6, 8, 10, 11, 12, 13, 17, 18, 19, 20, 21 | `RoutePlanTest`, nomor kasus ada di nama tes |
| 7, 8, 12, 13, 15, 16, 17, 20, 22, 24, 35 | `RoutePlannerTest`, bagian aturannya. Tampilannya diuji di T31.3 dan T31.5 |
| 1–5 | `LegFinderTest` (T31.1). Tol, tangga, dan jalan pribadi: tes T27.0 |
| 14 | Geseran baru dicatat saat jari dilepas, jadi dibuktikan di layar T31.3 |

## 7. Keamanan
Tidak ada input luar baru, jaringan, izin, atau log koordinat.

## 8. Penyimpangan dari spesifikasi
- Kasus 6 diperjelas: titik kembar berarti kurang dari 10 m dari titik sebelum atau sesudahnya. Menggeser titik ke atas tetangganya juga diabaikan. Pergi-pulang A–B–A tetap boleh.
- Kasus 8: titik garis baru diketahui setelah jalan dicari. Jadi di atas 50.000 titik garis rute tidak bisa disimpan, sedangkan titik ketukannya tidak ditolak.
- Kasus 10: kalau titik tengah A–B–A dihapus, kedua A jadi satu titik.
- Kasus 17: kalau titik terakhir sudah di titik awal, menutup putaran membuang titik terakhir itu.

## 9. Risiko & bug yang diketahui
Lihat [BUGS.md](BUGS.md).

## 10. Cara menguji
Belum ada tampilan. `./gradlew :core:test --tests '*planner*'`.
