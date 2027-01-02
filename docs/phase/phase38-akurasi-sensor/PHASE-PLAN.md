# Rencana Fase 38 — Akurasi sensor

Status & checklist: [STATUS.md](STATUS.md) · Indeks: [../../MEMORY.md](../../MEMORY.md)

**Judul di roadmap:** Fase 38 — Akurasi sensor

**Hasil/tujuan:** Pembacaan sensor diaudit, POWER EST lebih dekat ke power meter asli dan terukur.
**Status:** ✅ Selesai 2027-01-01, belum dirilis. Target pertama tercapai (7,2 %), target kedua tidak (22 dari 40 ride, D-373). T38.3e sampai T38.7 diputuskan agent atas delegasi pemilik. Urutan fase disetujui pemilik 2026-12-28 (D-314). Rencana tiap task disetujui satu per satu.

**Terkait:** [Fase 14](../phase14-physics-accuracy/PHASE-PLAN.md) (D-152, D-153), [Fase 26 cuaca](../phase26-weather/PHASE-PLAN.md), [05-DATA-MODEL](../../core/05-DATA-MODEL.md) §3.


## Dua hal yang berbeda
- **POWER** berasal dari power meter. Akurasinya ditentukan alat. App hanya bisa membaca dengan benar dan membantu kalibrasi nol.
- **POWER EST** dihitung app dari kecepatan, tanjakan, berat, dan udara. Ini yang bisa dibuat lebih akurat, tapi tetap estimasi.

## Temuan audit awal
| # | Temuan | Tempat | Akibat |
|---|---|---|---|
| 1 | Power meter yang terputus dihitung 0 watt | `PowerMetrics.addMovingSecond` | Rata-rata dan NP turun |
| 2 | Setelah pemulihan, detik tanpa data power malah tidak dihitung | `SensorRideMetrics.restoreSecond` | Ride yang sama bisa punya rata-rata berbeda |
| 3 | Paket dengan watt negatif ditolak seluruhnya, termasuk cadence di dalamnya | `CyclingPowerParser` | Data hilang sesaat |
| 4 | Angin tidak dihitung. Ramalan punya kecepatan, belum punya arah | `WeatherForecast` | EST meleset saat angin kencang |
| 5 | Hambatan ban hanya dua angka, hambatan udara hanya tiga | `EstimatedPowerConfig` | Sama untuk semua orang dan sepeda |
| 6 | Tidak ada kalibrasi nol power meter | `:platform` BLE | Pengguna harus memakai app lain |
| 7 | Hasil Fase 14 belum pernah dibandingkan dengan ride nyata | D-153 | Besar kesalahan sekarang tidak diketahui |
| 8 | Rata-rata POWER EST membuang detik 0 watt, padahal rata-rata power meter menghitungnya (ditemukan 2026-12-31) | `AverageMax.add` | Rata-rata EST terlalu tinggi |

## Urutan: ukur dulu
Task pertama membuat alat ukur. Ride yang punya power meter dihitung ulang dengan rumus EST, lalu dibandingkan. Tiap perbaikan rumus harus menurunkan kesalahan di alat ini. Kalau tidak, perbaikan itu dibuang.

**Target (D-355):** di 40 ride uji, selisih tengah rata-rata yang tampil paling banyak 8 %, dan minimal 24 ride berselisih di bawah 10 %. Target lama, semua ride di bawah 10 %, diganti setelah angka awal diketahui.

**Angka awal (T38.1, 40 ride uji):** selisih tengah rata-rata yang tampil 24,5 %, dan hanya 1 ride masuk 10 %. Setelah temuan 8 diperbaiki, perkiraannya 7,9 % dan 23 ride ([laporan](T38.1-alat-ukur/REPORT.md)).

Pemilik tidak punya power meter, jadi ukurannya memakai data publik GoldenCheetah OpenData, lisensi CC0 (D-354). Data itu tidak memuat lokasi, jadi angin (T38.4) butuh sumber lain.

## Perbaikan
**Sinyal putus (temuan 1 dan 2).** Terputus: detik itu tidak masuk rata-rata dan NP. Tersambung tapi diam karena kaki berhenti: tetap 0 watt. Aturan yang sama berlaku setelah pemulihan.

**Watt negatif (3).** Nilai negatif jadi 0, cadence tetap dipakai. Nilai di atas batas tetap ditolak.

**Angin (4).** Tidak dibuat (D-370). Diukur di 193 ride nyata dengan data angin asli: rata-rata ride praktis tetap, selisih per 30 detik hanya turun 1 sampai 2 poin ([laporan](T38.4-angin/REPORT.md)). Kasus 4 dan 5 di bawah tidak berlaku.

**Ban dan posisi (5).** Pilihan jenis ban per sepeda, dan nilai CdA yang bisa diisi sendiri oleh pengguna mahir. Angka bawaan tidak berubah untuk pengguna lama.

**Kalibrasi nol (6).** Tombol di halaman Sensor memakai perintah standar Bluetooth (Cycling Power Control Point, `0x2A66`). Tampil di setiap power meter tersimpan, karena dukungannya baru diketahui setelah alat disambungkan (D-372). Tidak bisa dipakai saat merekam.

**Audit sensor lain.** Detak jantung, cadence, kecepatan roda, trainer, dan barometer diperiksa satu per satu: batas nilai, angka yang meluap, sambung ulang, dan nilai basi. Keliling roda dibandingkan dengan GPS di jalan lurus. Kalau selisihnya besar, app menyarankan angka baru dan tidak menggantinya sendiri.

**Hasil audit (T38.2).** 24 temuan, dengan bukti dan urutan perbaikan di [laporan T38.2](T38.2-audit-sensor/REPORT.md). Task T38.3b sampai T38.3e berasal dari sana.

## Daftar task
- [x] T38.1 Alat ukur dan angka awal.
- [x] T38.2 Audit semua sensor dan rumus. Hasilnya tabel temuan, disetujui pemilik sebelum perbaikan di luar daftar ini.
- [x] T38.3 Data sensor: sinyal putus, pemulihan, watt negatif, dan nilai mustahil.
- [x] T38.3f Memilih sensor di keramaian, dengan mockup. Dikerjakan tepat setelah T38.3 (D-361).
- [x] T38.3b POWER EST: detik 0 watt dan waktu kemiringan.
- [x] T38.3c Ketinggian dan tanjakan.
- [x] T38.3d Rekor dan angka ringkasan. Rekor ride lama dihitung ulang (D-359).
- [x] T38.3e Kalori, auto-pause, beban latihan, dan detik yang terlewat ([#26](T38.3-data-sensor/BUGS.md)).
- [x] T38.4 Angin di POWER EST.
- [x] T38.5 Jenis ban, CdA, dan saran keliling roda, dengan mockup.
- [x] T38.6 Kalibrasi nol power meter, dengan mockup.
- [x] T38.7 Ukur ulang, uji menyeluruh, laporan, dan panduan pengguna.

## Kasus yang harus benar
| # | Kasus | Yang terjadi |
|---|---|---|
| 1 | Power meter putus 60 detik saat mengayuh | Rata-rata dan NP tidak turun karena putusnya. |
| 2 | Kaki berhenti di turunan | Dihitung 0 watt. |
| 3 | Ride dengan sinyal putus, dipulihkan di tengah | Rata-rata sama dengan ride tanpa pemulihan. |
| 4 | Angin dari depan, belakang, samping | EST naik, turun, hampir tetap. |
| 5 | Angin belakang lebih cepat dari sepeda | EST tidak negatif. |
| 6 | Cuaca mati, tanpa internet, atau ramalan basi | EST sama seperti sebelum fase ini. |
| 7 | Alat tidak mendukung, menolak, atau tidak menjawab kalibrasi | Pesan jelas, koneksi tidak menggantung. |
| 8 | Paket sensor acak atau terpotong | Tidak crash. |
| 9 | Ride lama | Angkanya tidak berubah, kecuali rekor yang dihitung ulang (D-359). |
| 10 | Ekspor FIT | EST tetap tidak ditulis ke field `power`. |
| 11 | Ride di keramaian, banyak sensor orang lain di sekitar | Hanya sensor yang sudah dipasangkan yang tersambung. |
| 12 | Beberapa sensor bernama sama saat mencari | Bisa dibedakan, dan urutannya tidak meloncat saat mau ditekan. |
| 13 | Sensor orang lain terpasang karena salah pilih | Ketahuan sebelum ride, karena angkanya terlihat saat memasangkan. |
| 14 | Sensor sendiri sedang dipakai HP atau cycling computer lain | Ada pesan yang menjelaskan sebabnya. |
| 15 | Sensor tersimpan tidak pernah tersambung sejak ride dimulai | Ada peringatan. |

## Sensor di keramaian
Ditanyakan pemilik 2026-12-31. Hasil pemeriksaan kode:

| Kasus | Sebelum T38.3f |
|---|---|
| 11 | Benar. Sensor dikenali dari alamat Bluetooth, tidak pernah dipilih otomatis, dan sambung ulang langsung ke alamat itu. |
| 12 | Belum. Kartu hasil pencarian hanya berisi nama, jenis, dan sinyal kuat atau lemah. Daftar diurutkan ulang setiap ada sinyal masuk. |
| 13 | Belum. Halaman Sensor tidak menampilkan angka dari sensor. Sensor teman yang salah terpasang juga bisa menjadi tidak tersedia untuk pemiliknya. |
| 14 | Belum. Pesan "tidak ada sensor baru" tidak menyebut kemungkinan ini. |
| 15 | Belum. Peringatan hanya muncul untuk sensor yang pernah tersambung lalu putus. Halaman sebelum ride hanya menulis "Tersimpan". |

Mockup T38.3f: [canvas](https://claude.ai/artifact/SQsnvzTyMfbesvcnGWXgp8) (privat, milik pemilik), [salinan](mockup/T38.3f-sensor-di-keramaian.png). Disetujui pemilik 2026-12-31: kartu info A, kartu peringatan A (D-362).

Mockup T38.5 dan T38.6: [canvas](https://claude.ai/artifact/Fwyq2aY14i9SDb6W9SEfGr) (privat, milik pemilik), [salinan](mockup/T38.5-T38.6-ban-roda-kalibrasi.png). Dipilih agent atas delegasi pemilik 2027-01-01, belum dilihat pemilik.

## Dampak data
Jenis ban dan CdA disimpan per sepeda, jadi ada migrasi skema DB (v19 ke v20) dengan nilai bawaan setara angka lama. Tanpa migrasi destruktif.

## Di luar lingkup
Menghitung ulang ride lama, menyamakan angka dengan Strava, uji meluncur untuk mencari CdA, estimasi keseimbangan kaki.

## Keputusan yang ditunggu
1. ~~Power meter?~~ Pemilik tidak punya (2026-12-31). Kalibrasi nol (T38.6) tidak bisa diuji dengan alat asli; dibahas lagi sebelum task itu.
2. ~~Aturan sinyal putus.~~ Detik putus tidak dihitung (D-356).
3. ~~Temuan rumus #13 sampai #24 dan urutannya.~~ Disetujui (D-358). Urutan pengerjaan: T38.3, T38.3f (D-361), T38.3d, T38.3e, T38.3b, T38.3c.
4. ~~Rekor ride lama.~~ Dihitung ulang (D-359).

## DoD
- Semua kasus di atas punya unit test atau bukti uji, dicatat per nomor di laporan task.
- `./gradlew ktlintCheck detekt lint test koverVerify` lulus.
- Laporan T38.7 memuat angka sebelum dan sesudah per ride uji. Kalau target tidak tercapai, ditulis apa adanya.
- Kalibrasi nol diuji dengan power meter asli, atau ditandai belum teruji.
