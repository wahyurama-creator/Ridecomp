---
Phase: phase26-weather
Status: done
Depends on: T26.0 (pilihan penyedia)
Related: T26.2 (peringatan saat ride), BUGS.md
---

# Feature Report — T26.1: Ramalan cuaca sebelum ride

**Tanggal:** 2026-12-24
**Branch:** `feature/T26.1-weather-cache`
**Status:** Di-merge atas delegasi pemilik 2026-12-24, belum dicek pemilik

## 1. Ringkasan
Sakelar **Ramalan cuaca** di Setelan, mati secara bawaan. Bila menyala, layar pra-ride menampilkan kartu cuaca: jam mungkin hujan, jam dengan
peluang hujan lebih kecil, atau berapa jam ke depan kecil peluang hujannya, beserta angin. Tanpa internet, kartu menyebut ramalan belum tersedia dan ride tetap bisa dimulai.
Desain disetujui pemilik 2026-12-24 (layar 6.1–6.3 dan 6.5).

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `WeatherArea`, `WeatherForecast`, `WeatherOutlook`, `GetWeatherUseCase`, `WeatherConfig` | Pembulatan lokasi, aturan "mungkin hujan", kapan meminta ulang |
| Data (`:data`) | `WeatherRepositoryImpl`, `WeatherJson`, `SettingsMappers` | Ramalan terakhir di tabel `settings`, tanpa migrasi |
| Platform (`:platform`) | `OpenMeteoSource`, `OpenMeteoJson` | Permintaan HTTPS dan pemeriksaan balasan |
| Presentation | `WeatherCard`, `PreRideViewModel`, `RideSettingsScreen` | Kartu dan sakelar |

Keputusan: D-244 sampai D-246.

## 3. Dependency baru
Tidak ada. Tidak ada izin baru.

## 4. Resource & siklus hidup
Ramalan yang berumur < 1 jam tidak diminta lagi. Bila gagal, jedanya 30 detik lalu berlipat dua sampai 2 menit, hanya selama layar pra-ride terbuka. Batas waktu sambung dan
baca 10 detik; koneksi ditutup di `finally`. Kartu tidak membuat GPS tetap menyala (ada test-nya). Pembaruan selama ride adalah bagian T26.2 (D-248).

## 5. Hasil testing
| Pemeriksaan | Hasil |
|---|---|
| Verifikasi penuh (ktlint, detekt, lint, test, kover, build) | Lulus, BUILD SUCCESSFUL 8 m 12 d |
| Review agent | 8 putaran, yang terakhir tanpa temuan |
| `RideCompDatabaseTest` di emulator | 9 test lulus, termasuk lokasi terhapus saat fitur dimatikan |
| Emulator, online | Ramalan asli tampil |
| Emulator, offline di tempat yang sama | Ramalan tersimpan tetap tampil |
| Emulator, offline di tempat lain | "Ramalan belum tersedia", MULAI tetap ada |
| Emulator, internet kembali | Ramalan masuk sendiri tanpa menutup layar |
| Emulator, tautan sumber | Membuka browser |
| Emulator, 320 dp | Rapi; kartu di bawah, perlu digulir |
| Emulator, keluar dari layar | Permintaan GPS berhenti (`ProviderRequest[OFF]`) |

Tidak diuji: HP fisik, build release, HP tanpa browser, pemakaian baterai.

## 6. Keamanan (checklist §D)
| Poin | Jawaban |
|---|---|
| Input luar | Ya: balasan Open-Meteo. Ukuran ≤ 64 KB, paling banyak 48 jam, setiap angka diperiksa rentangnya, balasan rusak = tidak ada ramalan. |
| Manifest, PendingIntent, file, XML | Tidak berubah |
| Data sensitif | Lokasi dibulatkan 0,01° (±1 km), disebut di kebijakan privasi, dan dihapus saat fitur dimatikan. Tipe `WeatherArea` tidak bisa memuat posisi tepat dan tidak menulis angkanya ke log. |
| Jaringan | HTTPS, tanpa mengikuti redirect. Domain `api.open-meteo.com` dicatat di SEC-NET-03. |
| Backup | Ramalan terakhir (lokasi ±1 km) ikut di backup, yang memang sudah berisi ride. |

## 7. Penyimpangan dari spesifikasi / RULE-EXCEPTION
Dari desain: keterangan sumber menjadi tautan di bawah kartu, karena lisensi Open-Meteo mewajibkan tautan. Selama ramalan diambil, kartu
bertuliskan "Mengambil ramalan…" supaya isi di bawahnya tidak bergeser.

## 8. Risiko & bug yang diketahui
Lihat [BUGS.md](BUGS.md). Ketepatan ramalan tidak diuji. Versi gratis Open-Meteo hanya untuk app tanpa iklan dan langganan.
