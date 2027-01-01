---
Phase: phase38-akurasi-sensor
Status: done
Depends on: [T38.1](../T38.1-alat-ukur/REPORT.md), [T38.3](../T38.3-data-sensor/REPORT.md), [T38.3b](../T38.3b-power-est/REPORT.md), [T38.3c](../T38.3c-ketinggian/REPORT.md), [T38.3d](../T38.3d-rekor-ringkasan/REPORT.md), [T38.3e](../T38.3e-kalori-auto-pause/REPORT.md), [T38.5](../T38.5-ban-cda-roda/REPORT.md), [T38.6](../T38.6-kalibrasi-nol/REPORT.md)
Related: D-355, D-373
---

# Feature Report — T38.7: Ukur ulang, uji menyeluruh, dan panduan

**Tanggal:** 2027-01-01
**Branch:** `feature/T38.7-uji-menyeluruh`
**Status:** Selesai, digabung ke `development` atas delegasi pemilik 2027-01-01. Fase 38 selesai, belum dirilis.

## 1. Ringkasan
POWER EST yang tampil sekarang meleset 7,2 % di 40 ride uji, dari 24,5 %. Ride yang masuk 10 % naik dari 1 menjadi 22. **Target pertama tercapai, target kedua kurang dua ride.**

| 40 ride uji, dengan sensor cadence | Sebelum fase | Sesudah | Target (D-355) |
|---|---|---|---|
| Rata-rata yang tampil: selisih tengah | 24,5 % | **7,2 %** | paling banyak 8 % |
| Rata-rata yang tampil: dalam 10 % | 1 dari 40 | **22 dari 40** | minimal 24 |
| Rata-rata yang tampil: kelebihan | +25,0 % | +3,6 % | |
| Selisih per 30 detik (median) | 34,0 % | 30,7 % | |
| Tanpa sensor cadence: selisih tengah | 23,8 % | 8,9 % | |
| Tanpa sensor cadence: dalam 10 % | 4 dari 40 | 23 dari 40 | |

Rumus tidak disetel lagi setelah hasil ini terlihat. Kalau disetel ke ride uji, angkanya tidak bisa dipercaya lagi.

## 2. Per pengendara
Nilai tengah selisih angka yang tampil, 8 ride per orang.

| Pengendara uji | Sebelum | Sesudah | Dalam 10 %, sebelum | Dalam 10 %, sesudah |
|---|---|---|---|---|
| 1 | +21,7 % | -3,8 % | 0 | 7 |
| 2 | +17,0 % | -10,2 % | 0 | 4 |
| 3 | +20,3 % | -0,8 % | 0 | 6 |
| 4 | +31,4 % | -0,7 % | 1 | 5 |
| 5 | +29,5 % | +26,4 % | 0 | 0 |

Pengendara 5 meleset ke arah yang sama di semua ride-nya, jadi penyebabnya ada di orang atau sepedanya: posisi badan, ban, berat sepeda, sering di belakang orang lain, atau power meter yang meleset. Datanya tidak bisa membedakan. Jenis ban dan CdA (T38.5) dibuat untuk pengendara seperti ini, tapi manfaatnya tidak bisa dibuktikan di sini karena ban dan CdA mereka tidak diketahui.

<details>
<summary>Per ride (watt asli, yang tampil sebelum dan sesudah)</summary>

| Ride | Asli | Sebelum | Sesudah | Selisih sebelum | Selisih sesudah |
|---|---|---|---|---|---|
| 1.1 | 150 | 185 | 142 | +23,5 % | -5,2 % |
| 1.2 | 148 | 195 | 157 | +31,4 % | +5,8 % |
| 1.3 | 135 | 168 | 136 | +24,8 % | +1,0 % |
| 1.4 | 153 | 170 | 144 | +11,3 % | -5,7 % |
| 1.5 | 173 | 200 | 169 | +15,7 % | -2,3 % |
| 1.6 | 141 | 228 | 191 | +61,4 % | +35,2 % |
| 1.7 | 129 | 152 | 118 | +17,6 % | -8,7 % |
| 1.8 | 155 | 186 | 147 | +19,9 % | -5,2 % |
| 2.1 | 148 | 185 | 148 | +24,8 % | -0,2 % |
| 2.2 | 159 | 181 | 134 | +13,7 % | -15,8 % |
| 2.3 | 150 | 181 | 141 | +20,3 % | -6,3 % |
| 2.4 | 146 | 164 | 117 | +12,7 % | -19,6 % |
| 2.5 | 148 | 163 | 117 | +10,3 % | -20,9 % |
| 2.6 | 139 | 173 | 138 | +24,2 % | -0,9 % |
| 2.7 | 146 | 191 | 146 | +30,8 % | -0,1 % |
| 2.8 | 142 | 158 | 122 | +11,3 % | -14,1 % |
| 3.1 | 124 | 142 | 115 | +14,2 % | -7,5 % |
| 3.2 | 134 | 169 | 143 | +26,1 % | +6,7 % |
| 3.3 | 142 | 165 | 133 | +16,5 % | -6,1 % |
| 3.4 | 149 | 168 | 140 | +12,8 % | -6,0 % |
| 3.5 | 137 | 170 | 137 | +24,1 % | 0,0 % |
| 3.6 | 144 | 159 | 142 | +10,2 % | -1,6 % |
| 3.7 | 118 | 157 | 131 | +33,3 % | +11,2 % |
| 3.8 | 120 | 169 | 137 | +40,8 % | +14,1 % |
| 4.1 | 126 | 164 | 128 | +30,5 % | +1,8 % |
| 4.2 | 126 | 167 | 127 | +32,4 % | +0,7 % |
| 4.3 | 134 | 158 | 125 | +17,6 % | -7,0 % |
| 4.4 | 89 | 102 | 70 | +14,8 % | -21,2 % |
| 4.5 | 138 | 147 | 120 | +6,1 % | -13,4 % |
| 4.6 | 120 | 164 | 118 | +36,2 % | -2,0 % |
| 4.7 | 160 | 213 | 167 | +32,7 % | +4,1 % |
| 4.8 | 64 | 106 | 70 | +66,7 % | +10,1 % |
| 5.1 | 140 | 188 | 187 | +34,5 % | +33,8 % |
| 5.2 | 162 | 203 | 202 | +25,5 % | +24,9 % |
| 5.3 | 142 | 189 | 189 | +32,6 % | +32,6 % |
| 5.4 | 138 | 179 | 173 | +29,7 % | +25,3 % |
| 5.5 | 150 | 189 | 188 | +26,0 % | +25,3 % |
| 5.6 | 139 | 180 | 177 | +29,6 % | +27,5 % |
| 5.7 | 143 | 185 | 184 | +29,3 % | +28,6 % |
| 5.8 | 151 | 188 | 187 | +24,3 % | +23,7 % |
</details>

## 3. Alat ukur sempat salah
Hasil pertama 8,4 % dan 22 dari 40. Ride perbaikan ikut bergeser dari 9,0 % ke 9,2 % padahal rumusnya sama, jadi alatnya diperiksa. Sejak T38.3c ketinggian kosong sampai GPS memberi angka, sedangkan alat ukur tidak memberi ketinggian GPS, sehingga udara dihitung setebal di permukaan laut. Setelah ketinggian diberikan, 80 ride perbaikan kembali persis ke angka T38.3b (9,0 %, 43 ride, 25,3 %). Di app GPS selalu ada saat merekam. Sekarang ada test yang menjaganya.

## 4. Perubahan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Test `:core` | `PowerEstimateBenchmark` | Memakai ketinggian GPS |
| Presentation (`:feature-settings`) | Panduan **Menyambungkan sensor** dan **Jam tangan**, dua bahasa | Sebelumnya menyebut tab Sensor, Scan ulang, dan pencarian otomatis yang sudah tidak ada. Ditambah: Periksa, Kalibrasi nol, POWER EST dan batasnya, keliling roda |
| Test (`:feature-settings`) | `GuideTextsTest` | Mencocokkan panduan dengan nama tombol asli |

Dependency baru, resource baru, izin baru: tidak ada.

## 5. Hasil testing
- `./gradlew ktlintCheck detekt lint test koverVerify :app:assembleDebug`: BUILD SUCCESSFUL, 1.792 test, 0 gagal, 2 dilewati. Dua yang dilewati adalah pengukuran yang butuh data dari luar.
- `:app:assembleRelease generateLicenseReport`: BUILD SUCCESSFUL.
- 2 test baru, gagal dulu: panduan sensor dan alat ukur di ketinggian 2.000 m.

Uji emulator (Android 17). Kasus 1 memakai build release, sisanya build debug.

| Kasus | Hasil |
|---|---|
| 1. Update dari rilis publik 0.14.0 | Dua ride lama: jarak, waktu, kecepatan, tanjakan, dan kalori tetap. Rekor 1 km dihitung ulang dari 2:44 ke 2:45. Waktu di zona power bergeser 1 sampai 4 detik (D-366) |
| 2. Ride baru setelah update | 1,43 km, tanjakan 49 m untuk kenaikan 50 m di barometer |
| 3. Ride 17 menit dengan semua sensor, app dimatikan paksa di menit ke-5 | Kembali dalam 2 detik, jarak dan waktu berlanjut, detak jantung dan power ada lagi |
| 4. Angka ride itu dihitung ulang dari titiknya di luar app | Jarak, kecepatan, detak jantung, cadence, power, dan normalized power cocok |
| 5. Setelah disimpan, app di Beranda | Tidak ada GPS, wakelock, atau foreground service |
| 6. Ekspor FIT dari halaman ride | File tersimpan, 30 KB, header-nya sah. Isinya tidak dibaca lebih jauh |
| 7. Panduan di 320 dp, huruf 130 %, dua bahasa | Tidak ada teks terpotong |
| 8. Kartu keliling roda dan garis pemisah | Ride 16:30 tanpa dimatikan: kartu menawarkan 2.233 mm, 5,7 % terlalu pendek (benar), tombolnya terlihat sebagai tombol. Setelah ditekan sepeda jadi 2.233 mm dan jarak ride tetap 5,64 km. Garis pemisah benar untuk power meter dan smart trainer |

- Log: tidak ada crash, ANR, pelanggaran StrictMode, laporan kebocoran, atau kesalahan database.
- Ketinggian di ride baru 19 m lebih rendah dari versi 0.14.0 (13 m, dulu 32 m). Itu memang perbaikan T38.3c: dulu tinggi terhadap acuan GPS, sekarang di atas permukaan laut.
- Di kasus 2 grafik ketinggian hanya berentang 28 m. Sebabnya GPS palsu di uji ini datar sementara barometernya naik. Dihitung ulang dengan GPS yang ikut naik, rentangnya 50 m.
- **Belum dicek:** sensor Bluetooth asli, HP fisik, HP tanpa barometer, dan Android selain 17.

## 6. Kasus di rencana fase
| # | Kasus | Hasil |
|---|---|---|
| 1–3 | Power meter putus, kaki berhenti, dipulihkan di tengah | Unit test T38.3 |
| 4–6 | Angin | Tidak berlaku, angin tidak dibuat (D-370) |
| 7 | Kalibrasi ditolak, tidak dijawab, tidak didukung | Unit test dan emulator, dengan power meter simulasi. **Belum dengan alat asli** |
| 8 | Paket acak atau terpotong | Unit test semua parser |
| 9 | Ride lama tidak berubah selain rekornya | Emulator kasus 1: angkanya tetap, hanya rekor yang berubah |
| 10 | EST tidak masuk field `power` di FIT | `FitWriterTest` |
| 11–15 | Sensor di keramaian | Unit test dan emulator di [T38.3f](../T38.3f-sensor-keramaian/REPORT.md) |

## 7. Keamanan (akhir fase)
| Pemeriksaan | Hasil |
|---|---|
| CVE dengan `scripts/osv-scan.py` | Tidak ada High/Critical. 8 temuan rendah dan sedang di alat build, sama dengan rilis 0.14.0, tidak masuk APK |
| CVE dengan `dependencyCheckAggregate` | Tidak dijalankan. Di T41.5 gagal karena server CISA menjawab 403 |
| Dependency | Tidak berubah sejak 0.14.0. Versi baru belum dicek |
| Lisensi | `generateLicenseReport` berhasil. Data EGM96 di APK milik publik (NGA), dicatat di T38.3c |
| Rahasia di commit | `gitleaks`: 67 commit sejak 0.14.0, tidak ada temuan |
| Manifest release | Izin sama dengan 0.14.0, komponen ter-export tetap 4 |
| Ukuran APK arm64 | 17,17 MB, dari 16,99 MB |
| Threat model | Baris Sensor BLE diperbarui: sekarang ada satu perintah tulis, Kalibrasi nol |
| MobSF | **Belum dijalankan.** Alatnya tidak terpasang. Wajib sebelum rilis |

## 8. Risiko & batas yang diketahui
- Tidak ada satu pun yang diuji dengan sensor Bluetooth asli. Pemilik tidak punya.
- Angka di atas berasal dari ride orang yang serius bersepeda, dengan ketinggian dan kecepatan dari cycling computer. HP tanpa barometer meleset lebih jauh.
- Selisih per 30 detik masih sekitar 31 %. Untuk memandu interval, POWER EST masih terlalu kasar.
- Ride baru menunjukkan tanjakan sekitar 12 % lebih tinggi dari ride lama di jalan yang sama, karena yang lama tidak dihitung ulang. Catatan rilis wajib menyebut ini dan rekor yang dihitung ulang (D-365).
- Ukuran roda diukur dari nol lagi kalau app sempat dimatikan sistem. Kartunya baru muncul setelah 5 km berikutnya.
- Temuan yang masih terbuka: R3 di [T38.3f](../T38.3f-sensor-keramaian/BUGS.md), dan temuan audit #12 yang ditunda (D-357).

## 9. Cara menguji
1. Ukur ulang: ikuti [scripts/power/README.md](../../../../scripts/power/README.md).
2. Buka **Setelan**, lalu **Bantuan & panduan**, lalu **Menyambungkan sensor**.
