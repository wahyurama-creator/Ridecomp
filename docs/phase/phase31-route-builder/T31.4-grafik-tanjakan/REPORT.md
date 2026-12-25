---
Phase: phase31-route-builder
Status: review
Depends on: T31.3
Related: D-252, D-258, D-266, D-267
---

# Feature Report — T31.4: Grafik tanjakan

**Tanggal:** 2026-12-25
**Branch:** `feature/T31.4-grafik-tanjakan`
**Status:** Menunggu diterima pemilik

## 1. Ringkasan
Layar Buat rute menampilkan jarak, total nanjak, perkiraan waktu, dan grafik ketinggian yang diwarnai menurut kemiringan. Grafik memberi tanda pada tanjakan dan menulis keterangan tanjakan terbesar. Menyentuh grafik menampilkan jarak dari awal, ketinggian, dan kemiringan di titik itu, dan posisinya muncul di peta.

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `engine/elevation/RouteProfile` | Ketinggian tiap 20 m, total nanjak, tanjakan, dan kemiringan per ruas. Perataan dan ambangnya sama dengan ride (T27.3). |
| Domain (`:core`) | `GetRouteProfileUseCase`, `GetUsualSpeedUseCase` | Membaca data tanjakan di HP, dan kecepatan rata-rata pengguna. |
| Domain (`:core`) | `Province`, `ObserveProvincesUseCase` | Data tanjakan ditawarkan juga di HP berbarometer (D-267). |
| Design system (`:ui-common`) | `ClimbChart`, `PlannerPins` | Grafik dan penanda di peta. |
| Presentation (`:feature-routes`) | `RoutePlannerSummary`, `RoutePlannerViewModel` | Panel utama, dan ketinggian di lembar titik. |

## 3. Dependency baru
Tidak ada.

## 4. Resource & siklus hidup
| Resource | Diakuisisi | Dilepas | Diverifikasi dengan |
|---|---|---|---|
| File data tanjakan | Garis rute selesai dicari | Selesai dibaca (`finally`) | Sama dengan T27.3c, tidak ada kode baru |

## 5. Checklist kode
Data immutable, angka di `PlannerConfig` atau konstanta file, teks di `strings.xml` dua bahasa.

## 6. Hasil testing
`./gradlew ktlintCheck detekt lint test koverVerify assembleDebug`: lulus. Tes baru: `RouteProfileTest` (4), `ClimbChartTest` (2), `GetUsualSpeedUseCaseTest` (1), dan kasus 25 di `RoutePlannerViewModelTest`.

Dicoba di emulator dengan data DI Yogyakarta, termasuk lereng Merapi:

| Kasus | Hasil |
|---|---|
| 25 | Tanpa data: ajakan mengunduh, total nanjak "--". Setelah diunduh, grafik muncul sendiri. |
| 26 | Rute melewati batas data: grafik terputus dan labelnya "Nanjak, belum lengkap". |
| 27 | Jalan kota yang hampir datar: rentang sumbu tinggi minimal 20 m. |
| Sentuh | Angka dan titik oranye di peta mengikuti jari, hilang saat jari diangkat. |
| 320 dp, huruf 1,3×, dan landscape | Terbaca. Di 320 dp panel digulir. |

Belum diuji: satuan imperial di layar (kasus 28), TalkBack, waktu hitung di HP RAM kecil, dan ketepatan total nanjak terhadap ride nyata.

## 7. Keamanan
Tidak ada izin, komponen exported, atau alamat jaringan baru. Ketinggian dibaca di HP, koordinat tidak ditulis ke log.

## 8. Penyimpangan dari spesifikasi
- Perkiraan waktu = jarak dibagi kecepatan rata-rata 10 ride terakhir yang minimal 1 km. Tanpa ride seperti itu dipakai 15 km/jam. Tanjakan rute tidak ikut memperlambat perkiraan.
- Kemiringan di bawah 1% dihitung datar, jadi keterangannya "1–3%", bukan "0–3%" seperti di mockup.
- Tombol Simpan di mockup menyusul di T31.5.

## 9. Risiko & bug yang diketahui
Lihat [BUGS.md](BUGS.md). Ketinggian berasal dari satelit, jadi jembatan dan terowongan bisa terbaca sebagai tanjakan.

## 10. Cara menguji
Tab Rute → Buat rute → pasang dua titik → Unduh data tanjakan → kembali. Tahan dan geser jari di grafik.
