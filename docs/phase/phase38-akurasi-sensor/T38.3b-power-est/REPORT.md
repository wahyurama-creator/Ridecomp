---
Phase: phase38-akurasi-sensor
Status: done
Depends on: [T38.1](../T38.1-alat-ukur/REPORT.md), [T38.2](../T38.2-audit-sensor/REPORT.md)
Related: [T38.3e](../T38.3e-kalori-auto-pause/REPORT.md), D-355, D-368
---

# Feature Report — T38.3b: POWER EST

**Tanggal:** 2027-01-01
**Branch:** `feature/T38.3b-power-est`
**Status:** Selesai, digabung ke `development` atas delegasi pemilik 2027-01-01

## 1. Ringkasan
Dua temuan audit T38.2 diperbaiki:

- **#5:** rata-rata POWER EST sekarang menghitung detik meluncur sebagai 0 W, sama seperti power meter. Sebelumnya detik itu dibuang, jadi rata-ratanya terlalu tinggi.
- **#7:** kemiringan untuk rumus diambil dari laju naik barometer 8 detik terakhir. Sebelumnya memakai kemiringan layar, yang terlambat 7 sampai 10 detik.

Hasil di 80 ride asli dengan power meter (kelompok "perbaikan"; 40 ride "uji" tidak dibuka sampai T38.7):

| Ukuran | Sebelum | Sesudah |
|---|---|---|
| Rata-rata yang tampil, meleset (median) | 16,2 % | 9,0 % |
| Ride yang meleset paling banyak 10 % | 27 dari 80 | 43 dari 80 |
| Kelebihan rata-rata | +18,7 % | +0,8 % |
| Selisih per 30 detik | 30,0 % | 25,3 % |
| Tanjakan (asli 194 W) | 217 W | 209 W |
| Turunan (asli 106 W) | 64 W | 73 W |
| Tanpa sensor cadence, rata-rata yang tampil | 17,3 % | 12,6 % |

Tidak ada layar baru, perubahan database, izin, atau dependency.

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `ClimbRate` | Garis lurus terbaik dari bacaan barometer 8 detik terakhir, dibagi kecepatan |
| | `RideRecorder` | Memakainya untuk POWER EST. HP tanpa barometer tetap memakai kemiringan layar |
| | `SensorRideMetrics` | Rata-rata perkiraan memakai `PowerMetrics`, aturan yang sama dengan power meter |
| Alat uji (debug) | `DebugSensorConnector` | Sensor simulasi mengikuti sakelarnya, jadi kembali setelah app pulih (N2 di [T38.3e](../T38.3e-kalori-auto-pause/BUGS.md)) |

Angka kemiringan di layar tidak berubah.

## 3. Dependency baru
Tidak ada.

## 4. Resource & siklus hidup
Tidak ada resource baru. Bacaan barometer yang disimpan dibatasi 16.

## 5. Checklist kode
Dependency rule, penamaan, konstanta di config, KDoc: ya. Tidak ada `!!`, catch kosong, scope baru, atau string baru. Hal lain: N/A.

## 6. Hasil testing
- `./gradlew ktlintCheck detekt lint test koverVerify :app:assembleDebug`: BUILD SUCCESSFUL, 1.749 test, 0 gagal, 2 dilewati.
- 3 test gagal dulu, lalu lulus: tenaga tanjakan terasa dalam 6 detik, meluncur menurunkan rata-rata, dan alat ukurnya sendiri.
- Panjang jendela dipilih dari simulasi di 80 ride yang sama, dengan derau barometer 0,15 m dan 0,4 m. 6 detik lebih cepat (24,4 %) tetapi menambah 3,6 % tenaga kalau barometernya berisik. 8 detik menambah 1,8 %.
- Untuk HP tanpa barometer, cara yang sama hanya memperbaiki 51,6 % menjadi 50,6 %, jadi tidak dipasang.

## 7. Keamanan
N/A: tidak ada input luar, izin, komponen, jaringan, atau log baru.

## 8. Penyimpangan dari spesifikasi
Tidak ada. `05-DATA-MODEL` §3.7 diperbarui.

## 9. Risiko & batas yang diketahui
- Target fase (8 %) belum tercapai di kelompok perbaikan: 9,0 %. T38.3c dan T38.5 menyentuh sisanya. Angka resminya diukur di T38.7.
- Jendela 8 detik dipilih dari data yang sama dengan tabel di atas, jadi tabel itu sedikit terlalu bagus. Ride uji di T38.7 yang menentukan.
- Rata-rata POWER EST ride lama tidak dihitung ulang. Ride baru akan tampak lebih rendah, karena yang lama terlalu tinggi.
- Barometer di HP asli belum diuji.
