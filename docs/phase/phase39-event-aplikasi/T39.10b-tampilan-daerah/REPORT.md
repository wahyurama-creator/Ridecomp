---
Phase: phase39-event-aplikasi
Status: done
Depends on: [T39.10a](../T39.10a-mesin-daerah/REPORT.md), [T39.3](../T39.3-halaman-badge/REPORT.md), [T39.4](../T39.4-setelah-ride/REPORT.md)
Related: D-380, D-387, D-413, D-419 sampai D-422, [bugs](BUGS.md), [mockup T39.1](../T39.1-mockup-badge-event/REPORT.md)
---

# Feature Report — T39.10b: Tampilan badge daerah

**Tanggal:** 2027-01-01
**Branch:** `feature/T39.10b-tampilan-daerah`
**Status:** Menunggu persetujuan pemilik

## 1. Ringkasan
Badge daerah dari T39.10a sekarang terlihat di app, mengikuti mockup 07 dan 08. Selama daftar kota belum diunggah ke situs, pengguna belum melihat apa-apa.

- **Halaman Badge** punya rak "Daerah", misalnya "Semarang: 3 dari 8". Ketuk rak itu untuk membuka Badge daerah.
- **Badge daerah** berisi semua kota. Kota dengan badge terbanyak ada di atas.
- **Halaman kota** menampilkan kemajuan "Semarang tuntas", lalu tanjakan dan tempatnya.
- **Lembar badge** yang belum didapat menjelaskan caranya dan punya tombol "Buat rute".
- **Setelah ride,** medali yang dibuka menampilkan nama kotanya dan kartu "Semarang 3 dari 8".
- **Kartu share** berlatar bukit dengan warna tempat itu. Tanjakan menampilkan panjang dan kemiringan, tempat menampilkan tanggal.

## 2. "Buat rute"
Rute dimulai dari titik awal ride terakhir kalau jaraknya sampai 20 km. Kalau lebih jauh atau belum ada ride, app meminta ketukan di titik awal. GPS tidak dinyalakan (D-419).

Untuk tanjakan, rute lewat kaki, tengah, dan puncaknya. Saya hitung jalur terpendek lewat tiga titik itu memakai data jalan OpenStreetMap yang sudah ada dari T39.10a:

| Tanjakan | Garis badge | Rute | Paling jauh dari garis |
|---|---|---|---|
| Gombel | 1.102 m | 1.114 m | 9 m |
| Sigar Bencah | 1.468 m | 1.471 m | 14 m |
| Trangkil | 1.597 m | 1.607 m | 8 m |
| Gedong Songo | 1.425 m | 1.419 m | 9 m |

Batas badge 40 m, jadi rute ini memberi badgenya.

## 3. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `CityShelf`, `CityPlace`, `BadgeOverview` | Kota, badge tiap kota, dan badge yang kotanya tidak ada di daftar |
| | `CityBook.observe`, `PlanSpotRouteUseCase` | Halaman ikut berubah saat daftar baru datang; titik-titik rute |
| Presentation | `Shield`, `ShieldColors` (`:ui-common`) | Gambar perisai, warna terang dan gelap |
| | `CitiesScreen`, `CityScreen`, `CityBadge`, `PlaceShareCard` | Halaman, teks, dan kartu share |
| | `BadgesScreen`, `BadgeDetailSheet`, `RewardsScreen`, `BadgeLabels` | Rak, lembar, dan buka medali |
| | `RoutePlannerViewModel` | Terbuka dengan rute ke tempat itu |
| | `RideCompNavHost` | Rute `cities`, `city/{cityId}`, dan `spotId` di Buat rute |

Dua temuan T39.10a selesai: lembar hapus ride menyebut badge kota yang ikut hilang, dan teks sakelar "Event musiman" menyebut kota baru.

## 4. Dependency baru
Tidak ada. Izin dan skema database juga tidak berubah.

## 5. Resource & siklus hidup
- Tidak ada GPS, jaringan, alarm, atau service baru. Daftar kota dibaca dari HP saat halaman badge terbuka.
- Perisai digambar dengan kode dari daftar, tanpa file gambar.

## 6. Hasil testing
- `./gradlew ktlintCheck detekt lint test koverVerify assembleDebug`: BUILD SUCCESSFUL, 2.066 test, 0 gagal, 2 dilewati. Sebelum task ini 2.045.
- `assembleRelease`: BUILD SUCCESSFUL, APK arm64 17,5 MB.
- 14 perubahan sengaja pada logika baru: 12 langsung ketahuan. Dua lolos, lalu testnya diperkuat dan sekarang ketahuan.
- Kamera di Buat rute ditulis dengan test yang gagal lebih dulu. Test `:core` ditulis bersama kodenya, jadi dibuktikan dengan perubahan sengaja di atas.

Uji di emulator Android 17 memakai ride buatan di jalan Semarang dan daftar empat kota bertanda tangan uji. Kait dan kuncinya sudah dihapus.

| Kasus | Hasil |
|---|---|
| Tema gelap dan terang, Indonesia dan Inggris | Sesuai mockup |
| Layar 360 dp dengan huruf 130 %, dan layar mendatar | Terbaca, tidak ada yang terpotong |
| Sembilan badge dibuka sekaligus, satu tempat, dan Semarang tuntas | Nama, kota, dan kartu kemajuan benar |
| Kartu share Story dan Kotak | Benar setelah perbaikan ([BUGS](BUGS.md) nomor 2) |
| Tanpa daftar kota, seperti setelah restore tanpa internet | Badge tetap ada dengan gambar sepeda, di bagian "Lainnya" |
| "Buat rute" dari dekat dan dari jauh, tanpa peta unduhan | Empat titik dari dekat. Dari jauh tiga titik, titik awal diminta |
| Hapus ride dengan badge kota | Badgenya disebut |
| Emblem dengan bentuk rusak | Bentuk itu dilewati, tidak ada crash |

Build akhir: badge, kota, dan Buat rute dibuka lalu ditutup tiga kali sambil memutar layar. Tidak ada crash, pelanggaran StrictMode, atau kebocoran dari LeakCanary.

## 7. Keamanan
- **Input luar (1):** emblem dan warna datang dari daftar yang sudah diperiksa tanda tangannya. Bentuk yang bukan path dilewati. Kalau warna terang sebuah emblem terlalu gelap untuk tulisan, kartu share memakai putih.
- **Komponen (4):** tidak ada yang baru. `cityId` dan `spotId` hanya dicari di daftar; yang tidak dikenal membuka halaman kosong.
- **Privasi (8):** kartu share tidak memuat peta, posisi, atau nama ride.
- Poin lain: tidak ada izin, rahasia, jaringan, PendingIntent, atau dependency baru.

## 8. Penyimpangan dari rencana dan mockup
- Angka Gombel 1,1 km dan 10,4 %, mengikuti D-417.
- Tidak ada "Sedikit lagi" untuk kota (D-420).

## 9. Risiko & batas yang diketahui
- "Buat rute" belum dicoba dengan peta Jawa Tengah yang diunduh. Bukti di bagian 2 memakai data jalan yang sama, tapi bukan pencari rute app.
- Belum ada ride asli di delapan tempat itu, dan belum dicoba di HP sungguhan.
- Dengan huruf besar, tinggi dua kartu sebaris bisa berbeda kalau nama salah satunya dua baris.

## 10. Cara menguji
1. Halaman baru terisi setelah daftar kota diunggah ke situs.
2. Sebelum itu, lihat pratinjau `CityScreenPreview`, `CitiesScreenPreview`, dan `BadgeShareCardPreview` di Android Studio.
