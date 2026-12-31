---
Phase: phase38-akurasi-sensor
Status: in-progress
Depends on: [T38.2](../T38.2-audit-sensor/REPORT.md), [T38.3](../T38.3-data-sensor/REPORT.md)
Related: [BUGS](BUGS.md), D-125, D-359, D-363, D-365
---

# Feature Report — T38.3d: Rekor dan angka ringkasan

**Tanggal:** 2027-01-01
**Branch:** `feature/T38.3d-rekor-ringkasan`
**Status:** Menunggu review pemilik

## 1. Ringkasan
Empat temuan audit T38.2 diperbaiki: #13, #20, #22, dan #23. Rekor palsu setelah sinyal GPS hilang tidak muncul lagi, dan rekor semua ride lama dihitung ulang sekali setelah update. Tidak ada layar baru, perubahan skema database, atau dependency baru.

| # | Kejadian | Sebelum | Sesudah |
|---|---|---|---|
| 13 | Ride rata 25,2 km/jam, sinyal hilang 60 detik | 1 km 1:22, 30 detik 75,6 km/jam | 1 km 2:22, 30 detik 25,2 km/jam |
| 13 | HP macet 30 detik tanpa mencatat, ride jalan terus | 30 detik terbaik dua kali kecepatan sebenarnya | Kecepatan sebenarnya. Power di detik yang hilang dianggap tidak diketahui |
| 20 | Satu detik 118 rpm di ride 40 menit | Tertinggi 89 rpm | 118 rpm. Titik tertinggi dan terendah juga dari data per detik |
| 22 | Sore 31 Desember, pagi 1 Januari | Meleset satu hari, pengingat lampu diam | Benar |
| 23 | HR maks 190, 133 bpm | Zona 2 di pelatih, zona 3 di ringkasan | Zona 3 di mana-mana |
| 23 | Rata-rata segmen 200,75 W | 200 W | 201 W |

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `BestEffortCalculator` | Jarak tanpa sinyal dibagi ke detiknya. Waktu di rekaman yang bolong dihitung dari jaraknya dan kecepatan rata-rata ride |
| | `AnalysisConfig` | Versi rekor 4 menjadi 5, jadi semua ride lama dihitung ulang (cara D-125) |
| | `Zones` (`heartRateStarts`, `powerTops`) | Satu sumber batas zona, dipakai `TargetConfig`, `ResolveZoneTargetUseCase`, `HeartRateZoneBounds`, `PowerZoneBounds` |
| | `LoadActivityAnalysisUseCase` | Nilai tertinggi dan terendah dari data per detik. Cadence di atas 200 rpm dari versi lama dilewati |
| | `SunCalculator` | Jam dinormalkan sekali. Percobaan hari sebelum dan sesudahnya dihapus karena tidak perlu lagi |
| | `Segments` | Rata-rata dibulatkan |
| Presentation (`:feature-ride`) | `SessionTarget` | Hanya angka contoh di preview |

## 3. Dependency baru
Tidak ada.

## 4. Resource & siklus hidup
Tidak ada resource baru. Hitung ulang memakai jalur analisis yang sudah ada: hanya saat app terbuka (BAT-05), satu ride setiap kali, dan versi disimpan per ride.

## 5. Checklist kode
Dependency rule, penamaan, konstanta di config, KDoc: ya. Tidak ada `!!`, catch kosong, scope baru, atau string baru. Hal lain: N/A.

## 6. Hasil testing
- 14 test gagal dulu, lalu lulus. Yang utama: sinyal hilang 10, 60, dan 120 detik, rekaman bolong, rekor palsu versi lama yang digantikan, matahari setiap hari 2026 sampai 2029 di empat kota, dan zona pelatih melawan zona ringkasan untuk semua HR maks 140 sampai 220 dan FTP 80 sampai 450.
- `./gradlew ktlintCheck detekt lint test koverVerify`: BUILD SUCCESSFUL, 1.712 test, 0 gagal, 2 dilewati (setelah perbaikan code review).
- Membaca ulang kode menemukan satu celah dari perbaikanku sendiri: watt detik pertama setelah rekaman bolong ikut dikalikan lamanya bolong. Sudah diperbaiki, dengan test yang gagal dulu.
- Code review: 7 temuan. Tiga benar dan sudah diperbaiki ([R1, R2, R3](BUGS.md)), dengan test yang gagal dulu. R1 buatan task ini dan paling parah. Empat tidak diubah:

| Temuan review | Alasan |
|---|---|
| Pembagian dengan nol kalau dua titik punya waktu sama | Tidak bisa terjadi. Perekam menulis paling banyak satu titik per detik, dan waktu adalah kunci tabelnya |
| Jarak pertama setelah lampu merah ikut dibagi ke detik berhenti | Hanya membuat detik itu lebih lambat, jadi tidak bisa menjadi rekor. Dijaga test lampu merah |
| Rata-rata segmen ride lama tidak dihitung ulang | Keputusan D-365 |
| Batas zona di latihan tersimpan bergeser 1 bpm | Keputusan D-365. Latihan tersimpan memegang batas lamanya |

- Jeda disapu lewat perekam asli: 4 kecepatan, 6 lama berhenti (8 detik sampai 1 jam), 3 akurasi GPS, otomatis dan manual, 2.268 rekor. Versi lama memberi 475 rekor yang kelewat bagus lebih dari 1 %, paling jauh 26,7 %. Versi baru 162, paling jauh 6,7 %. Rekor power 20 menit tetap 200 W di semua kombinasi.
- Uji emulator dilakukan sebelum perbaikan power dan R1 sampai R3. Semuanya hanya perhitungan di `:core` dan diuji lewat test.
- Kode lama dan baru dibandingkan di 80 ride publik (hanya ride perbaikan):

| Yang dibandingkan | Hasil |
|---|---|
| Ride apa adanya | 74 sama. 6 berubah, semuanya punya detik diam lalu lompatan. Terbesar: 47 detik diam lalu 363 m, rekor 30 detik 58,0 menjadi 33,6 km/jam |
| Rekor power | Sama di semua ride |
| Sinyal hilang ditiru 10, 60, 120 detik di tiga tempat (6.957 rekor) | Lama: 1.761 kelewat bagus lebih dari 5 %. Baru: 0, paling jauh 1,6 % |
| Rekor yang jadi lebih rendah lebih dari 1 % | 33, karena bagian tercepatnya jatuh di detik yang hilang |
| Waktu matahari, dua tahun, lintang 60° selatan sampai 60° utara | Beda satu hari hanya di 31 Desember dan 1 Januari. Selebihnya paling banyak 184 detik |

- Uji update di emulator (AVD Android 17), dua ride buatan. App lama dipasang, menghitung rekornya sendiri, lalu di-update:

| Yang diuji | Hasil |
|---|---|
| Rekor 1 km | "Sinyal hilang" 1:22 diganti "Ride bersih" 2:05 |
| Rekor 30 detik | 75,6 menjadi 28,8 km/jam |
| Data ride | Jarak, tanjakan, dan 2.401 titik per ride tidak berubah |
| App dibuka lagi | Rekor sama persis |
| App ditutup paksa sebelum hitungan mulai, lalu dibuka lagi | Dihitung sampai selesai, hasil sama |
| Cadence tertinggi | 89 menjadi 118 rpm |
| Logcat | Tidak ada crash, temuan StrictMode, kebocoran memori, atau error database |

![Rekor sebelum update, rekor sesudah update, cadence sesudah update](hasil.png)

- Titik tertinggi tidak terbukti di emulator, karena puncak di data uji ada di lembah. Dibuktikan lewat test.

## 7. Keamanan
N/A: tidak ada input luar, izin, komponen, jaringan, atau log baru. Lint Security 0 temuan.

## 8. Penyimpangan dari spesifikasi
Tidak ada. Spesifikasi diperbarui: `05-DATA-MODEL` §3.8 dan §3.9, `12-FEATURE-SPECS` §8.

## 9. Risiko & batas yang diketahui
- Setelah jeda otomatis 15 menit atau lebih, GPS baru kembali ke satu detik sesudah berangkat. Rekor 30 detik yang dimulai tepat saat berangkat bisa kelewat bagus sampai 6,7 %. Orang yang baru jalan dari diam jarang secepat itu.
- HP yang tidak mencatat saat menanjak pelan: waktunya dihitung dengan kecepatan rata-rata ride, jadi bisa sedikit kurang.
- Dengan akurasi GPS sekitar 29 m, jeda otomatis terlambat mengenali berhenti dan rekor bisa sampai 9 % lebih rendah. Sama seperti sebelumnya.
- Kecepatan di detik yang hilang dianggap rata. Sprint di dalam terowongan tidak menjadi rekor.
- Pengguna bisa melihat rekornya memburuk setelah update, tanpa penjelasan di app. Ditulis di catatan rilis (D-365).
- App yang ditutup tepat di antara dua ride tidak sempat diuji di emulator. Versi disimpan per ride, jadi ride yang sudah selesai tidak diulang.
- Rata-rata segmen di ride lama tetap yang lama, selisih paling banyak 1.
- Di atas lintang 60°, waktu terbenam sekitar tengah malam bisa jatuh ke tanggal sebelahnya, sekitar dua hari dalam setahun per tempat. Sebelumnya juga begitu.

## 10. Cara menguji
1. Pasang build debug di atas versi lama yang punya riwayat ride, lalu buka app.
2. Buka Riwayat, tab Rekor. Rekor kecepatan yang tidak masuk akal sudah hilang.
3. Buka satu ride panjang dengan sensor cadence. Cadence tertinggi sekarang nilai per detik.
