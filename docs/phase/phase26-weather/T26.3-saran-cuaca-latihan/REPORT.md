---
Phase: phase26-weather
Status: in-progress
Depends on: T26.1 (ramalan cuaca), T16.6 (layar Latihan)
Related: D-251
---

# Feature Report — T26.3: Saran hujan di Latihan

**Tanggal:** 2026-12-24
**Branch:** `feature/T26.3-saran-cuaca`
**Status:** Menunggu review pemilik

## 1. Ringkasan
Bila mungkin hujan dalam 6 jam, layar Latihan menampilkan kartu di bawah "Hari ini": jam berangkat paling lambat (jam hujan dikurangi durasi
latihan), atau saran memakai trainer atau menunggu reda. Rencana latihan tidak diubah. Kartu tidak muncul saat kering, hari istirahat, sudah ada
ride hari ini, belum ada ramalan, atau fitur cuaca mati. Mockup disetujui pemilik 2026-12-24.

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `RainAdvice`, `GetTrainingRainAdviceUseCase` | Aturan saran; memakai `GetWeatherUseCase` yang sudah ada |
| Data, Platform | - | Tidak berubah, tanpa migrasi |
| Presentation | `TrainingViewModel.rainAdvice`, `RainAdviceCard` | Kartu di Latihan |
| `:ui-common` | `WeatherRow`, `WeatherSourceLink` | Dipindah dari kartu cuaca pra-ride, dipakai keduanya |

## 3. Dependency baru
Tidak ada. Tidak ada izin baru.

## 4. Resource & siklus hidup
Berjalan hanya selama layar Latihan terlihat (`WhileSubscribed` 5 detik), diperiksa sekali per menit. Internet dipakai hanya bila ramalan berumur
≥ 1 jam. Tanpa GPS: tempatnya dari ramalan terakhir.

## 5. Hasil testing
| Pemeriksaan | Hasil |
|---|---|
| `ktlintCheck detekt lint test koverVerify assembleDebug` | Lulus, BUILD SUCCESSFUL 2 m 56 d |
| Unit test baru | 7: `GetTrainingRainAdviceUseCaseTest` (6), `TrainingViewModelTest` (+1) |
| Review agent | 1 putaran, tanpa temuan penting; 6 catatan kecil (lihat §8) |
| Emulator (Android 17, build debug): masih sempat, tidak sempat, hujan sekarang | Lulus, memakai ramalan buatan. Hujan 15:00 dan latihan 33 menit menghasilkan 14:27 |
| Emulator: kering, tanpa ramalan, fitur mati | Tidak ada kartu; ramalan tersimpan terhapus saat fitur dimatikan |
| Emulator: ramalan berumur 2 jam, online | Diminta ulang dari Open-Meteo; dibuka lagi dalam satu jam: tidak diminta ulang. GPS tidak aktif |
| Emulator: ramalan berumur 2 jam, mode pesawat | Kartu tetap dari ramalan tersimpan |
| Emulator: terang, gelap, 320 dp | Tidak ada teks terpotong |
| Emulator: kartu cuaca pra-ride | Tetap benar |
| Emulator: setelah ride disimpan | Kartu hilang (ride uji 2 detik) |
| Logcat | Tanpa crash, laporan LeakCanary, atau StrictMode |

Tidak diuji: HP fisik, build release, hari istirahat di perangkat (hanya unit test), alamat yang dibuka tautan sumber (browser terbuka).

## 6. Keamanan (checklist §D)
| Poin | Jawaban |
|---|---|
| Input luar | Balasan Open-Meteo lewat pemeriksaan yang sama dengan T26.1 |
| Manifest, PendingIntent, file, XML | Tidak berubah |
| Data sensitif | Yang dikirim tetap lokasi ±1 km dari ramalan terakhir. Teks Setelan dan `PRIVACY.md` menyebut Latihan |
| Jaringan | Alamat dan HTTPS sama dengan T26.1 |

## 7. Penyimpangan dari spesifikasi / RULE-EXCEPTION
Roadmap menulis "berdasar cuaca ride terakhir". Data itu tidak disimpan app, jadi dipakai ramalan ke depan (D-251, disetujui pemilik).

## 8. Risiko & bug yang diketahui
- Di kota lain, saran masih untuk tempat ramalan terakhir sampai pengendara menyiapkan ride di sana.
- Kartu muncul sesaat setelah layar terbuka, jadi isi di bawahnya bergeser.
- Bila layar dibiarkan terbuka melewati tengah malam, saran ikut rencana kemarin, sama seperti kartu "Hari ini".
- Ketepatan ramalan tidak diuji.

## 9. Cara menguji (untuk pemilik proyek)
1. Setelan → Layar & baterai → nyalakan **Ramalan cuaca**.
2. Buka layar persiapan ride sampai kartu cuaca tampil, lalu kembali.
3. Buka **Latihan**. Bila mungkin hujan dalam 6 jam, kartu muncul di bawah "Hari ini".
