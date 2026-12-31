---
Phase: phase38-akurasi-sensor
Status: in-progress
Depends on: [T38.3](../T38.3-data-sensor/REPORT.md)
Related: D-361, D-362, D-364
---

# Feature Report — T38.3f: Memilih sensor di keramaian

**Tanggal:** 2026-12-31
**Branch:** `feature/T38.3f-sensor-keramaian`
**Status:** Menunggu review pemilik

## 1. Ringkasan
Di event sepeda banyak sensor bernama sama. Sekarang angka sensor terlihat dulu, baru disimpan. Semua sesuai mockup yang disetujui (D-362). Tidak ada perubahan database atau dependency baru.

| # | Kejadian | Sebelum | Sesudah |
|---|---|---|---|
| 12 | Beberapa sensor bernama sama | Tidak bisa dibedakan | Kode empat huruf dari ujung alamat, hanya kalau namanya kembar |
| 12 | Kekuatan sinyal berubah saat mencari | Kartu berpindah tempat di bawah jari | Kartu tetap di tempat, yang baru muncul di bawah |
| 13 | Memasangkan sensor | Satu ketukan langsung tersimpan, tanpa melihat angkanya | **Periksa** menampilkan bpm, rpm, km/jam, atau watt langsung, lalu **Simpan** atau **Bukan ini** |
| 13 | Sinyal paling kuat | Tombol oranye | Semua tombol sama, karena sinyal terkuat bisa milik orang di sebelah |
| 14 | Sensor tidak muncul atau tidak bisa disambung | Banner biru tanpa sebab ini | Kartu tiga langkah, dan "Mungkin sedang dipakai alat lain" |
| 15 | Sensor tersimpan tidak pernah tersambung saat ride | Diam saja | Kartu "Belum tersambung" 30 detik setelah mulai, sekali per ride |

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `CheckSensorUseCase`, `SensorCheck` | Menyambung, membaca angka tiap detik, lalu melepas. Menggantikan `ProbeSensorUseCase` |
| | `SensorConnection` (`withScanResult`, `sharedNames`, `shortSensorCode`) | Urutan daftar tetap, kode untuk nama kembar |
| | `MissingSensors`, `RideRecorder` | Sensor tersimpan yang belum tersambung, per jenis |
| | `SensorConnector.readings(canControl)` | `false` = hanya mendengar |
| Platform (`:platform`) | `AndroidSensorConnector`, `RecordingService` | Saat memeriksa, smart trainer tidak dikendalikan. Service memberi tahu sensor mana yang ditunggu |
| Presentation | `SensorCheckSheet`, `SensorsScreen`, `SensorsViewModel` | Lembar periksa, kartu tiga langkah |
| | `SensorNotices` (`:feature-ride`) | Kartu gelap bergaris kuning, dipakai juga oleh "sensor terputus" |
| Debug (`:app`) | `SimulatedSensors` | Sensor jantung kedua dengan nama sama yang tidak pernah tersambung |

## 3. Dependency baru
Tidak ada.

## 4. Resource & siklus hidup
Satu sambungan GATT sementara, di luar ride. Terdaftar di `09-RELIABILITY-RULES` §1.

| Kapan dilepas | Caranya |
|---|---|
| Simpan, Bukan ini, atau lembar ditutup | Coroutine dibatalkan, `close()` di `finally` |
| Layar mati atau app ditinggal | `ON_STOP` |
| 20 detik tidak tersambung | Berhenti mencoba |
| 60 detik | Dilepas walau lembarnya masih terbuka |

## 5. Checklist kode
Dependency rule, penamaan, konstanta di `BleConfig`, KDoc, `when` lengkap, dua bahasa, dan preview: ya. Tidak ada `!!`, catch kosong, atau scope baru. Hal lain: N/A.

## 6. Hasil testing
- Test `:core` ditulis dulu dan gagal, lalu lulus: `CheckSensorUseCaseTest`, `MissingSensorsTest`, `ScanResultsTest`. Test layar Sensor ditulis bersamaan dengan kodenya: `SensorsViewModelTest`, `SensorCheckHintTest`.
- `./gradlew ktlintCheck detekt lint test koverVerify`: BUILD SUCCESSFUL, 1.697 test, 0 gagal, 2 dilewati.
- Membaca ulang kode menemukan satu celah sebelum uji emulator: smart trainer di rumah akan disebut "Belum tersambung" di setiap ride luar. Sudah diperbaiki, dengan test yang gagal dulu.
- Uji emulator (AVD Android 17, sensor simulasi):

| Yang diuji | Hasil |
|---|---|
| Daftar | Lima kartu sesuai urutan muncul, kode hanya di dua sensor bernama sama |
| Periksa cadence | Tersambung sekitar 1 detik, angka berubah tiap detik, Simpan jadi oranye. Dilepas setelah 63 detik |
| Bukan ini | Sensor tidak tersimpan, daftar tetap ada |
| Periksa detak jantung, power meter, smart trainer | 151 bpm, 216 W, 103 W |
| Sensor yang dipakai orang lain | "Mungkin sedang dipakai alat lain" setelah 24 detik. Coba lagi berfungsi |
| App ditinggal saat memeriksa | Lembar tertutup, tidak ada crash |
| Tidak ada sensor (Bluetooth emulator asli) | Kartu tiga langkah setelah 15 detik |
| Ride dengan sensor yang tidak tersambung | Kartu muncul di detik 35. Setelah ditutup tidak kembali selama 60 detik |
| Ride dengan dua strap tersimpan, satu tersambung | Tidak ada kartu. Saat strap putus, banner "terputus" memakai gaya baru, lalu hilang |
| Huruf 1,3 kali | Tidak ada teks terpotong |
| Logcat | Tidak ada crash, temuan StrictMode, atau kebocoran memori dari app |

![Daftar, periksa, tidak bisa tersambung, tidak ada sensor, belum tersambung, terputus](hasil.png)

- Waktu di emulator 3 sampai 5 detik lebih lama dari batasnya, karena dihitung per detik di emulator yang sibuk (sebab yang sama dengan [#26](../T38.3-data-sensor/BUGS.md)).
- Keadaan 0 rpm ("Putar pedalmu") tidak sempat muncul di emulator. Teksnya dibuktikan lewat test.
- Setelah foto diambil, teks kode dibuat putih seperti mockup dan jarak di lembar gagal dilonggarkan. Emulator tidak diulang untuk dua hal ini.

## 7. Keamanan
Yang disentuh: BLE (§D poin 1). Sambungan hanya terjadi atas ketukan pesepeda, tanpa bonding, dan paling lama 60 detik. Smart trainer orang lain tidak diambil alih. Paket sensor lewat parser yang sama dengan ride. Kode sensor hanya empat karakter alamat, tampil di layar dan tidak ditulis ke log. Poin lain: N/A. Lint Security 0 temuan.

## 8. Penyimpangan dari spesifikasi
Tidak ada. Spesifikasi diperbarui: `02-DESIGN` §3.8, `04-INTEGRATIONS` §A.5, `09-RELIABILITY-RULES` §1, `11-SECURITY-RULES`, dan `13-UI-SCREENS` #4 dan #30.

Yang tidak digambar di mockup dan kuputuskan sendiri:
- Tombol silang di kartu ride 56 dp, sesuai aturan sarung tangan (UI-07). Di mockup 48 dp.
- Setelah 60 detik atau sinyal putus, lembar menulis "Angkanya berhenti". Simpan tetap bisa ditekan.
- Baris kedua kartu ride menulis "Speed/cadence", karena app belum tahu sensor itu mengukur roda atau pedal. Untuk detak jantung: "cek sensornya".
- Dua sensor tersimpan bernama kembar juga menampilkan kode, supaya tidak salah hapus.
- Smart trainer tidak ditunggu di ride luar.

## 9. Risiko & batas yang diketahui
- Belum pernah dicoba dengan sensor asli atau di keramaian sungguhan.
- Sensor yang tidak bisa tersambung tidak bisa disimpan dari lembar gagal. Harus dibangunkan dulu, atau ditekan Simpan selagi menyambung.
- "Belum tersambung" dihitung per jenis. Sepeda yang tidak punya cadence tetap diperingatkan kalau sensor cadence sepeda lain tersimpan, sekali per ride.
- Bluetooth HP yang mati saat ride juga tampil sebagai "Belum tersambung", tanpa saran menyalakannya.
- Memeriksa perangkat yang ternyata jam GloryFit menyalakan mode olahraga di jam itu sampai lembar ditutup.

## 10. Cara menguji
1. Pasang build debug, buka Setelan lalu Developer, nyalakan simulasi GPS dan sensor.
2. Buka Sensor, tekan Cari sensor. Dua SIM HR Strap punya kode berbeda.
3. Tekan Periksa di SIM Speed/Cadence. Angkanya bergerak tiap detik. Tekan Bukan ini.
4. Tekan Periksa di SIM HR Strap berkode IM05. Setelah 20 detik muncul "Mungkin sedang dipakai alat lain".
5. Tekan Periksa lagi di IM05, lalu Simpan selagi menyambung. Mulai ride. Di detik 30 muncul "Belum tersambung".
