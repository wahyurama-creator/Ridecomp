---
Phase: phase10-beta-release
Status: done
Depends on: T38.3c, T38.3e, T10.27
Related: D-444, D-445, D-446, [BUGS](BUGS.md)
---

# Feature Report — T10.28: Tanjakan pelan dan gerakan palsu saat diam

**Tanggal:** 2027-01-02
**Branch:** `feature/T10.28-nanjak-pelan`
**Status:** Menunggu persetujuan pemilik

## 1. Ringkasan
Dua masalah di mesin perekaman, satu dari komentar pengguna dan satu dari ride asli pemilik.

- **Tanjakan curam yang sangat pelan.** Di bawah ± 3 km/h ride terjeda sendiri, dan tanjakan selama jeda dibuang. Sekarang jeda di tanjakan menunggu 30 detik, ride bisa lanjut di kecepatan berapa pun asal posisinya maju terus, dan 30 detik itu ikut dihitung (D-444).
- **GPS meloncat saat HP diam.** Kecepatan yang mustahil untuk sepeda yang baru berangkat tidak lagi melanjutkan ride, kecuali terbukti 30 detik dan 100 m (D-445).
- **HP yang melaporkan 0 atau hampir 0 saat pelan.** Kalau barometer naik dan posisi maju terus selama 30 detik, kecepatan itu diabaikan. Syaratnya, kecepatan yang dilaporkan menjelaskan kurang dari separuh jaraknya. Kalau lebih, HP-nya benar dan pengendara memang berhenti. Jarak yang ditahan dibuang kalau hanya goyangan GPS (D-446).

## 2. Hasil ukur

Simulasi tanjakan 100 m di kemiringan 15 %, GPS bergoyang beberapa meter, barometer, rata-rata 10 ulangan:

| Kecepatan | Tanjakan dulu | Sekarang | Jarak dulu | Sekarang |
|---|---|---|---|---|
| 1,5 km/h | 3 m | 100 m | 1 % | 69 % |
| 2 km/h | 24 m | 104 m | 15 % | 95 % |
| 2,5 km/h | 87 m | 104 m | 65 % | 102 % |
| 3 km/h | 104 m | 104 m | 89 % | 104 % |
| 4 km/h | 104 m | 104 m | 99 % | 104 % |

HP yang melaporkan kecepatan 0 di bawah 4 km/h:

| Kecepatan | Tanjakan dulu | Sekarang | Jarak dulu | Sekarang |
|---|---|---|---|---|
| 2 km/h | 0 m | 103 m | 0 % | 70 % |
| 2,5 km/h | 1 m | 103 m | 0 % | 92 % |
| 3 km/h | 10 m | 103 m | 3 % | 98 % |
| 4 km/h | 95 m | 104 m | 47 % | 100 % |

Tanpa barometer, HP seperti itu masih kehilangan sebagian: 59 m di 2,5 km/h dan 83 m di 3 km/h.

Ride asli pemilik (`data-lokal/ride/`) diputar ulang lewat `RideRecorder`. Kecepatan per detiknya dihitung balik dari nilai yang dihaluskan di FIT, jadi ini perkiraan dari yang diterima HP:

| | Kode sebelum T10.28 | Sekarang |
|---|---|---|
| Jarak tercatat saat HP diam di awal (detik 71–95) | 220 m | 0 m |
| Kecepatan maksimum | 60,2 km/h | 42,8 km/h |
| Jarak tercatat selama istirahat panjang | 192 m | 9 m |
| Lanjut palsu saat istirahat itu | 3 kali | 0 kali |
| Jarak total | 33,69 km | 33,21 km |

Istirahat 30 menit dengan jeda otomatis aktif: 0 m. Dengan jeda otomatis dimatikan dan GPS bergoyang kuat: 161 m sebelum T10.28, sekarang 33 m.

## 3. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `SetOffCheck` (baru) | Kapan ride sungguh lanjut dari jeda |
| | `SteadyMove` (baru) | Maju terus menurut posisi. Dipindah dari `ZeroSpeedCheck`, dipakai berdua |
| | `AutoPauseDetector` | Jeda 30 detik di tanjakan pelan |
| | `DistanceTracker` | Detik yang sangat pelan ditahan sampai 15 detik, tidak langsung dibuang |
| | `ZeroSpeedCheck` | Kecepatan 0 atau hampir 0 diabaikan kalau barometer dan posisi sama-sama menunjukkan tanjakan |
| | `ElevationTracker`, `RideMetricsAccumulator`, `RideRecorder` | Jarak, waktu, dan tanjakan 30 detik itu dihitung. `isRising`: barometer naik terus 30 detik |

UI, dependency, izin, dan database tidak berubah.

## 4. Resource & siklus hidup
Tidak ada resource baru. Posisi dan ketinggian yang disimpan di memori paling banyak 30 detik. GPS tidak dibaca lebih sering.

## 5. Hasil testing
- `./gradlew ktlintCheck detekt lint test koverVerify`: BUILD SUCCESSFUL, 2.135 test, 0 gagal, 2 dilewati.
- `SlowClimbRideTest` (16 test) dan tiga test baru di `AutoPauseDetectorTest`. Enam test ride dan tiga test detektor terlihat gagal dulu. Enam lainnya menjaga perilaku yang sudah benar. Dari empat test yang ditambahkan sesudah review kedua, tiga terlihat gagal dulu.
- `/code-review`: 8 temuan. Dua bug dan tiga kerapian diperbaiki, tiga tidak diubah dengan alasan ([BUGS](BUGS.md)). Ride asli diputar ulang sesudahnya, hasilnya sama.
- `/code-review` kedua atas D-446: 7 temuan. Dua bug dan satu test yang longgar diperbaiki, empat tidak diubah dengan alasan. Satu bug lain ketahuan saat memperbaikinya (R11). Ride asli tetap 33,21 km.
- **Belum diuji:** di HP, di tanjakan sungguhan, dan dengan sensor roda asli. Simulasinya buatan sendiri.

## 6. Keamanan
Tidak ada input, izin, atau komunikasi baru. Ride pemilik hanya dibaca di Mac, tidak ada posisi yang masuk repo.

## 7. Batas
- HP tanpa barometer yang melaporkan 0 di bawah 4 km/h masih kehilangan sebagian tanjakan sampai 3 km/h. Ketinggian GPS terlalu kasar untuk jadi bukti.
- Di HP tanpa barometer yang melaporkan 0 di bawah 2 km/h, jarak pada 2 km/h sekarang 83 %, sebelum D-446 93 %. Tanjakannya tidak berubah.
- Di tanjakan pelan, label "JEDA OTOMATIS" muncul setelah 30 detik. Detik diamnya tetap dibuang dari waktu bergerak.
- Menuntun sepeda sangat pelan saat jeda sekarang ikut tercatat kalau maju terus 30 detik.
- Ride lama tidak dihitung ulang.
