---
Phase: phase10-beta-release
Status: done
Depends on: T1.11
Related: D-450, [BUGS](BUGS.md)
---

# Feature Report — T10.29: Lama layar menyala sebelum redup bisa dipilih

**Tanggal:** 2027-01-02
**Branch:** `feature/T10.29-redup-otomatis`
**Status:** Menunggu persetujuan pemilik

## 1. Ringkasan
Permintaan pengguna: layar meredup sebelum sempat membaca angkanya. Sekarang ada baris "Redup setelah" di Setelan → Layar & baterai, pilihannya 15, 30, atau 45 detik. Bawaannya tetap 15. Di mode hemat, kritis, dan darurat selalu 15 (D-450).

Barisnya hanya tampil kalau "Layar saat ride" disetel Redup otomatis.

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `AutoDimConfig`, `RideSettings.autoDimDelayS` | Pilihan dan nilai bawaan |
| | `BatteryModePolicy.effectiveAutoDimDelayS` | 15 detik di luar mode normal |
| Data (`:data`) | `SettingsMappers` | Disimpan sebagai satu baris setelan. Nilai yang tidak dikenal kembali ke 15. Skema DB tetap v22 |
| UI | `RideSettingsScreen`, `RideScreenModeEffect` | Baris pilihan, dan jeda sebelum redup |

Tidak ada resource, izin, atau dependency baru.

## 3. Hasil testing
- `ktlintCheck detekt lint test koverVerify`: lulus. 2.136 test, 0 gagal, 2 dilewati. Dua test terlihat gagal dulu.
- Emulator, ride berjalan, pilihan 45 detik, diukur dari kecerahan jendela:

| Kondisi | Meredup setelah |
|---|---|
| Baterai normal | 45,3 detik |
| Baterai 18 %, mode hemat | 15,5 detik |

- Hitungannya mulai lagi kalau ada peringatan, lap, atau jeda otomatis, sama seperti sebelumnya.
- Sentuhan menyalakan layar lagi. Pilihannya tetap ada setelah aplikasi dimatikan.
- `/code-review`: 3 temuan kecil, satu diperbaiki ([BUGS](BUGS.md)). Layar yang sudah redup sekarang tetap redup saat baterai turun ke mode hemat.
- **Belum diuji:** di HP sungguhan. Tambahan pemakaian baterai untuk 30 dan 45 detik tidak diukur.

## 4. Batas
- Teks pilihannya "15 dtk", di mockup "15 detik". Ini mengikuti baris lain di halaman yang sama.
- Kalau setelan umum "Selalu nyala" tetapi profil aktivitas memakai Redup otomatis, barisnya tidak tampil dan nilai yang terakhir dipilih yang dipakai.
