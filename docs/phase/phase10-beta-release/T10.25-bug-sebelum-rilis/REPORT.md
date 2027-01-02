---
Phase: phase10-beta-release
Status: done
Depends on: T31.7, T41.2, T41.8, T39.3
Related: D-441, [BUGS](BUGS.md)
---

# Feature Report — T10.25: Empat bug sebelum rilis 0.15.0

**Tanggal:** 2027-01-02
**Branch:** `feature/T10.25-bug-sebelum-rilis`
**Status:** Di-merge 2027-01-02 untuk rilis 0.15.0 atas perintah pemilik

## 1. Ringkasan
Empat temuan lama yang paling terlihat pengguna diperbaiki.

| Bug | Dulu | Sekarang |
|---|---|---|
| Peta di layar ride tanpa posisi GPS ([T31.7](../../phase31-route-builder/T31.7-simpan-gpx-rute/BUGS.md) nomor 4) | Samudra Atlantik | Rutenya, atau Indonesia kalau tidak ada rute. Pindah ke posisi begitu GPS dapat |
| Rute yang digambar sebelum data tanjakan diunduh ([T41.2](../../phase41-mesin-rute/T41.2-tanjakan/BUGS.md) nomor 6) | "Tidak punya data elevasi" | Tanjakan dan grafiknya terisi saat halaman rutenya dibuka, lalu tersimpan |
| Halaman Rekor di layar 320 dp dengan teks 200 % ([T39.3](../../phase39-event-aplikasi/T39.3-halaman-badge/BUGS.md) nomor 3) | Kata terpotong | Kartu bersusun satu kolom |
| Peta layar penuh di layar mendatar ([T41.8](../../phase41-mesin-rute/T41.8-panel-geser/BUGS.md) nomor 10) | Menu bawah memakan tinggi layar | Menu bawah hilang di layar mendatar, tombol kembali tetap ada |

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `FillRouteHeightsUseCase`, `RouteRepository.replace(isSameLine)` | Mengisi ketinggian rute buatan sendiri, dengan hitungan yang sama seperti saat menyimpan rute |
| Data (`:data`) | `RouteDao.replaceWithChildren` | Waktu ride di rute itu tetap disimpan, karena garisnya sama |
| Design system (`:ui-common`) | `RouteMap` | Peta membuka rute atau Indonesia selama belum ada posisi |
| Presentation | `RouteDetailViewModel`, `RecordsUi` | |
| App | `AppRoutes.isFullScreen` | |

## 3. Dependency, izin, database
Tidak ada yang berubah.

## 4. Resource & siklus hidup
Tidak ada resource baru. Tanjakan dihitung sekali per rute di `Dispatchers.Default`, hanya saat halamannya dibuka.

## 5. Hasil testing
- `./gradlew ktlintCheck detekt lint test koverVerify`: BUILD SUCCESSFUL, 2.116 test, 0 gagal, 2 dilewati.
- Dua test baru, keduanya terlihat gagal dulu. `RideCompMigrationTest` di emulator: 20 test, 0 gagal.
- Emulator Android 17, build release: keempat bug dicoba dan hasilnya sesuai tabel di atas. Data tanjakan dan rutenya buatan (bukit 119 m dekat Semarang).
- `/code-review`: 6 temuan. Dua diperbaiki, empat tidak diubah dengan alasan ([BUGS](BUGS.md)).
- **Belum diuji:** HP fisik.

## 6. Keamanan
Tidak ada input, izin, atau komunikasi baru.

## 7. Batas
- Hanya rute yang dibuat di RideComp yang diisi. File GPX tanpa ketinggian tetap apa adanya.
- Rute lama baru terisi saat halamannya dibuka. Kalau langsung dipakai ride tanpa pernah dibuka, info tanjakannya belum ada.
