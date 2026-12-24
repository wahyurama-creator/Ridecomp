---
Phase: phase27-advanced-maps
Status: done
Depends on: T27.3b (paket data tanjakan per provinsi)
Related: T11.12, T11.13, T27.6, D-258, D-260
---

# Feature Report — T27.4: Peta offline untuk 38 provinsi

**Tanggal:** 2026-12-24
**Branch:** `feature/T27.4-peta-38-provinsi`
**Status:** Diterima pemilik 2026-12-24, dengan syarat uji emulator bersih

## 1. Ringkasan
Peta offline tersedia untuk 38 provinsi. Peta dan data tanjakan kini satu item per provinsi di layar Peta. Saat mengunduh, pengguna memilih
peta dan data tanjakan, peta saja, atau data tanjakan saja; bagian yang belum ada bisa ditambah nanti. Provinsi dicari lewat nama
provinsi atau kota, dan daftar lengkapnya ada di balik "Lihat provinsi lain". HP dengan barometer langsung mengunduh peta.

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `Province.kt`, `ObserveProvincesUseCase`, `MapRegionSearch` | Pasangan peta dan data tanjakan, dan apa yang diunduh berikutnya |
| Domain (`:core`) | `MapPackDownloads`, `MapLimitCheck` | Beberapa paket jadi satu unduhan dengan satu progres; mulai, jeda, dan batal selalu berurutan |
| UI | `ProvinceSection.kt`, `ProvinceDownloadSheet.kt`, `OfflineMapsViewModel` | Sesuai [mockup](https://claude.ai/artifact/FfLig5vkXog3CAJWwm3g4d); menggantikan `ElevationSection` dan bagian peta lama |
| Komponen (`:ui-common`) | `ListCardRow`, `LinkText` | Tempat untuk progres atau tautan di bawah subjudul |
| Data | `assets/maps/regions.json` | 38 provinsi, rilis `maps-2026-12`, build Protomaps 20261224 |
| Skrip | `scripts/maps/build-regions` | User-Agent umum |

Paket: 38 file, 1.327 MB, di rilis GitHub publik `maps-2026-12`. Ukuran dan SHA-256 semua file di GitHub sama dengan indeks.

## 3. Dependency baru
Tidak ada.

## 4. Resource & siklus hidup
Tidak ada resource baru. Unduhan tetap berhenti saat app ditinggalkan dan saat ride dimulai.

## 5. Hasil testing
| Pemeriksaan | Hasil |
|---|---|
| `ktlintCheck detekt lint test koverVerify assembleDebug` | BUILD SUCCESSFUL (2026-12-24), coverage gabungan 94,5% |
| Emulator, unduhan asli dari GitHub | Tiga pilihan, tambah bagian, hapus, batal, jeda, app dimatikan paksa, tanpa internet, dan batas 500 MB sesuai |
| Peta tanpa internet | Jalan tampil di layar ride dan di peta semua ride |
| Ride simulasi 2,24 km di Yogyakarta, tanpa barometer | Jalur naik 80 m; data tanjakan 84 m, GPS 70 m. "Hitung ulang" memberi 84 m juga |
| Ride 30 detik lebih dengan layar mati | Rekaman tidak terputus |
| Ride tanpa data tanjakan (Gorontalo) | Tidak crash, tanjakan dari GPS, tawaran unduh muncul |
| Unduh saat ride | Ditolak dengan pesan yang jelas; unduhan yang berjalan dijeda |
| 320 dp dengan huruf 1,3×, tema terang, bahasa Inggris, HP dengan barometer | Benar setelah perbaikan |
| Log | Tidak ada crash, pelanggaran StrictMode, atau kebocoran memori; setelah ride tidak ada service, GPS, atau wakelock |
| Review | Dua putaran, temuan ada di [BUGS.md](BUGS.md) |

Tidak diuji: HP fisik, build release, TalkBack, unduhan di jaringan lambat (hanya diputus), dan ke-38 paket satu per satu di app.

## 6. Keamanan (checklist §D)
| Poin | Jawaban |
|---|---|
| Input luar | Indeks dan file diperiksa seperti sebelumnya: alamat rilis sendiri, ukuran, SHA-256, dan header |
| Data keluar | Hanya permintaan unduh ke GitHub lewat HTTPS |
| Penyimpanan | Internal storage, batas total tetap berlaku untuk peta dan data tanjakan |
| Lainnya | Tidak ada izin, komponen, atau dependency baru |

## 7. Penyimpangan dari spesifikasi / RULE-EXCEPTION
Tidak ada.

## 8. Risiko & batas yang diketahui
- Peta Yogyakarta versi November akan ditandai "ada data lebih baru".
- Tiga provinsi besar di Jawa bersama-sama ±320 MB; batas bawaan 1 GB tidak cukup untuk seluruh Indonesia.
- Batal setelah data tanjakan selesai tetap menyimpan data tanjakannya.
- Jalan kecil dan bangunan di peta sulit terlihat; dikerjakan di [T27.6](../T27.6-peta-lebih-jelas/PLAN.md).
