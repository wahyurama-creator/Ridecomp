---
Phase: phase27-advanced-maps
Status: in-progress
Depends on: T27.3a (format paket)
Related: T11.12, T27.4, D-247, D-252, D-255
---

# Feature Report — T27.3b: Unduh data tanjakan

**Tanggal:** 2026-12-24
**Branch:** `feature/T27.3b-unduh-data-tanjakan`
**Status:** Menunggu review pemilik

## 1. Ringkasan
Di layar Peta ada bagian "Data tanjakan per provinsi": 38 provinsi, bisa dicari dengan nama provinsi, kota, atau kabupaten tanpa internet. Paket
diunduh dari GitHub Releases, dan bisa dihapus lagi. HP dengan barometer hanya melihat keterangan bahwa data ini tidak perlu.
**Datanya belum dipakai menghitung ulang ride (T27.3c). Jangan merilis app sebelum T27.3c selesai.**

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `PackRepository`, `ElevationPackRepository`, `MapRegionSearch`, `ObserveElevationRegionsUseCase` | Unduhan peta T11.12 dipakai bersama; ID dan nama file berawalan `elevation-` |
| Platform | `AndroidElevationPackStore`, `PackFiles`, `AndroidMapPackDownloader` | File di `files/elevation`, header diperiksa sebelum dipakai |
| UI | `ElevationSection`, `SearchField`, `OfflineMapsScreen` | Sesuai [mockup](https://claude.ai/artifact/E7zLd7yEQnLEyyHL812Wvg) |
| Aset | `assets/elevation/regions.json` (24 KB) | Dibuat `scripts/dem/index.js` |
| Skrip | `check.js`, `index.js`, `places.json` | Pemeriksaan paket; 514 kota/kabupaten dari OpenStreetMap, provinsinya dari Wikidata |

Berlaku juga untuk peta provinsi: selama satu unduhan berjalan tombol unduh lain nonaktif, dan pesan gagal menyebut Wi‑Fi, internet, atau ruang HP.

## 3. Dependency baru
Tidak ada.

## 4. Resource & siklus hidup
Satu unduhan pada satu waktu, milik `MapPackDownloads`. Dijeda saat app ditinggalkan atau ride dimulai. Data tanjakan ikut dihitung dalam batas
peta offline. Paket provinsi yang tidak ada lagi di daftar dihapus saat layar Peta dibuka.

## 5. Hasil testing
| Pemeriksaan | Hasil |
|---|---|
| `ktlintCheck detekt lint test koverVerify assembleDebug` | BUILD SUCCESSFUL (2026-12-24) |
| Unit test baru | 7: pencarian (4), data tanjakan bersama peta dan batas ruang (1), ViewModel (1), jeda setelah batal (1) |
| Isi 38 paket (611 MB) | Setiap titik sama dengan data mentah; 448 petak MD5-nya sama dengan server, 159 petak laut |
| Unggahan `elevation-2026-12` | 38 file diunduh ulang, ukuran dan SHA-256 sama |
| Emulator Android 17, build debug | Lolos: daftar, pencarian, unduh, jeda lalu lanjut, batal, hapus, buka ulang app, 320 dp dengan huruf 1,3×, tema terang; SHA-256 di HP sama; tidak ada crash atau temuan StrictMode/LeakCanary |
| Review | Review agent dan `/code-review`; semua temuan ada di [BUGS.md](BUGS.md) |

Emulatornya punya barometer, jadi daftar diuji dengan build sementara yang menganggap tidak ada barometer (tidak di-commit).
Perbaikan setelah `/code-review` (BUGS #3–#5) hanya diuji dengan unit test, tidak diulang di emulator.
Tidak diuji: HP fisik, build release, TalkBack.

## 6. Keamanan (checklist §D)
| Poin | Jawaban |
|---|---|
| Jaringan | HTTPS, hanya dari GitHub Releases proyek; ukuran dan SHA-256 dari daftar di APK |
| Input luar | File paket: SHA-256, lalu header; teks pencarian hanya dicocokkan di HP |
| Data keluar | Hanya permintaan file provinsi yang dipilih; pencarian tidak dikirim |
| Penyimpanan | Internal storage, tidak masuk cadangan cloud |
| Lainnya | Tidak berubah |

## 7. Penyimpangan dari spesifikasi / RULE-EXCEPTION
Tidak ada.

## 8. Risiko & bug yang diketahui
- Teks di layar menjanjikan hitung ulang yang baru ada di T27.3c.
- Kota atau kabupaten hasil pemekaran baru perlu ditambahkan ke `places.json`.
