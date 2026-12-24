---
Phase: phase26-weather
Status: done
Depends on: T26.1 (ramalan cuaca), T21.3 (pola pengingat lampu)
Related: T28.2 (uji baterai di HP fisik), BUGS.md
---

# Feature Report — T26.2: Peringatan hujan saat ride

**Tanggal:** 2026-12-24
**Branch:** `feature/T26.2-rain-alert`
**Status:** Di-merge atas delegasi pemilik 2026-12-24, belum dicek pemilik

## 1. Ringkasan
Bila **Ramalan cuaca** menyala, layar ride menampilkan satu peringatan per ride saat hujan mungkin turun dalam 60 menit: jam, peluang, jam
ramalan diambil, dan tombol OK. HP bergetar dua kali dan suara menyebutnya bila pengumuman suara aktif. Banner hilang sendiri setelah 10 detik.
Ramalan diperbarui selama ride dengan batas D-248.

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `RainWatch`, `OneShotBanner`, `RideReminders`, `RideRecorder`, `GetRideForecastUseCase` | Kapan meminta ramalan, kapan memperingatkan, urutan banner: minum/makan, lampu, hujan |
| Platform (`:platform`) | `RideWeatherLoader`, `RecordingService` | Permintaan di samping rekaman, satu per satu |
| Presentation | `RainBanner` di `RideComponents` | Banner kuning |
| Teks | Setelan, `PRIVACY.md` | Menyebut lokasi ±1 km juga dikirim sekitar sekali per jam selama ride |

Keputusan: D-248, D-249.

## 3. Dependency baru
Tidak ada. Tidak ada izin baru.

## 4. Resource & siklus hidup
Pemeriksaan menumpang detik perekam: tanpa timer, GPS, atau wakelock tambahan. Satu ramalan di memori, dilepas setelah peringatan tampil.
Permintaan dibatalkan di `stopPipeline()` bersama GPS. Tercatat di tabel §1 dokumen 09.

| Ukuran di emulator (build debug) | Hasil |
|---|---|
| Permintaan pada ride 5 jam | 5 (dari unit test, bukan ride 5 jam di emulator) |
| Permintaan tanpa sinyal | Tiap 15 menit (unit test) |
| CPU selama 60 detik ride (sebelum perbaikan B4–B10) | 845 tick dengan cuaca, 833 tanpa cuaca (satu kali ukur) |
| Memori setelah GC (sebelum perbaikan B4–B10), menit 0,5 sampai 3,5 | Java 7,6–7,7 MB, native 26,8–27,0 MB, tidak naik |
| Setelah ride dibuang | GPS `OFF`, 0 service, 0 wakelock |

## 5. Hasil testing
| Pemeriksaan | Hasil |
|---|---|
| Verifikasi penuh (ktlint, detekt, lint, test, kover, build) | Lulus, BUILD SUCCESSFUL 5 m 18 d |
| Review agent | 5 putaran, 11 temuan: 10 diperbaiki, B11 wontfix |
| Emulator, ramalan asli | Banner "Mungkin hujan sekarang" dan "Mungkin hujan sekitar 10:00" tampil, OK menutupnya |
| Emulator, dibiarkan | Banner hilang sendiri |
| Emulator, ride dijeda lalu dilanjutkan | Tidak ada banner di layar jeda, tampil setelah dilanjutkan, lalu hilang sendiri. Dijeda tepat saat banner tampil hanya diuji di unit test. |
| Emulator, app dimatikan paksa di tengah ride | Setelah "Lanjutkan", ride utuh dan peringatan tidak diulang (8 kali cek) |

Tidak diuji: HP fisik, build release, ride berjam-jam sungguhan, pemakaian baterai dan panas (bersama T28.2), suara, memori dengan cuaca mati.

## 6. Keamanan (checklist §D)
| Poin | Jawaban |
|---|---|
| Input luar | Balasan Open-Meteo lewat pemeriksaan yang sama dengan T26.1 |
| Manifest, PendingIntent, file, XML | Tidak berubah |
| Data sensitif | Yang dikirim hanya `WeatherArea` (dibulatkan 0,01°, ±1 km), paling sering sekali per jam bila berhasil. Tidak ada lokasi di log. |
| Jaringan | Alamat dan HTTPS sama dengan T26.1 |

## 7. Penyimpangan dari spesifikasi / RULE-EXCEPTION
Desain menulis "Selama ride tidak ada data yang dikirim"; itu diganti oleh D-248 atas persetujuan pemilik.

## 8. Risiko & bug yang diketahui
Lihat [BUGS.md](BUGS.md). Peringatan hanya sekali per ride, jadi hujan kedua di ride yang sama tidak diberitahukan.
