---
Phase: phase39-event-aplikasi
Status: done
Depends on: [T39.1](../T39.1-mockup-badge-event/REPORT.md)
Related: D-374, D-382, D-383, D-384, [T37.3](../../phase37-lanjutkan-ride/STATUS.md)
---

# Feature Report — T39.2: Mesin badge

**Tanggal:** 2027-01-01
**Branch:** `feature/T39.2-mesin-badge`
**Status:** Diterima pemilik 2027-01-01

## 1. Ringkasan
App sekarang menghitung dan menyimpan badge. Belum ada yang terlihat di layar; halamannya dibuat di T39.3 dan T39.4.

- Badge yang dihitung: ride terjauh, total tanjakan, jumlah ride, streak mingguan, bulanan, momen, sepeda, rahasia, dan Paspor Nusantara. Misi, event, dan badge daerah menyusul di task-nya sendiri.
- Ride lama ikut dihitung saat app pertama dibuka setelah update. Badgenya langsung ditandai sudah dibuka, dengan tanggal ride yang memberinya.
- Badge dari ride baru menunggu dibuka.
- Badge menetap walau rumus berubah. Hanya menghapus ride yang bisa menghilangkan badge, dan hanya badge yang butuh ride itu.
- Rute Paspor final: 63 stempel dari Banda Aceh sampai Merauke, 12.603 km.

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `BadgeRules`, `BadgeConfig`, `BadgeGroup` | Semua aturan, satu fungsi murni atas semua ride |
| | `WeekStreak` | Streak berjalan, terpanjang, minggu ini sudah ride, dan sisa libur |
| | `PassportRoute` | 64 kota dengan jarak dari Sabang |
| | `BadgeBook` | Menambah badge baru dan membereskan badge saat ride dihapus. Satu kunci, jadi keduanya tidak bertabrakan |
| | `ProcessSavedRidesUseCase` | Analisis ride, lalu badge |
| | `DeleteActivityUseCase` | Ikut membereskan badge |
| Data (`:data`) | `BadgeEntity`, `BadgeDao`, `BadgeRepositoryImpl`, migrasi 20→21 | Tabel `badges`. Tabel lain tidak disentuh |
| App | `AppViewModel` | Badge dihitung saat app dibuka, setelah ride disimpan atau dihapus, dan sebelum backup Drive |

## 3. Dependency baru
Tidak ada.

## 4. Resource & siklus hidup
Tidak ada resource baru. Hitungan jalan hanya selama app terbuka, di `Dispatchers.Default`, dan membaca ringkasan ride tanpa jejak GPS lengkap.

## 5. Checklist kode
Dependency rule, penamaan, konstanta, KDoc, dispatcher diinjeksi: ya. Tidak ada `!!`, catch kosong, atau scope baru. String dan preview: N/A, belum ada tampilan.

## 6. Hasil testing
- `./gradlew ktlintCheck detekt lint test koverVerify :app:assembleDebug`: BUILD SUCCESSFUL, 1.837 test, 0 gagal, 2 dilewati.
- 44 test baru di `:core` dan satu untuk SQL migrasi. Test hapus ride diperluas dengan badge. Test aturan dijalankan dulu tanpa isinya: 30 dari 34 gagal. Empat sisanya menjaga keadaan kosong.
- Test "hapus ride saat badge sedang dihitung" dicoba dengan kuncinya dilepas dan gagal, jadi kunci itu memang perlu.

Uji emulator (Android 17, build debug):

| Kasus | Hasil |
|---|---|
| Migrasi, tabel badge, dan backup (`:data` androidTest) | 27 test lulus |
| Membaca 500 ride dari database | 118 ms |
| Update dari 0.13.1 (skema v18) dengan 62 ride buatan | Skema v21, 62 ride utuh, 51 badge dan stempel. Semuanya sama dengan hitungan terpisah di Python, termasuk ride penyebabnya |
| App dibuka lagi | Tidak ada yang berubah |
| Hapus ride ketiga di hari yang sama lewat layar | Hanya badge "tiga ride sehari" yang hilang, dan tetap hilang setelah dibuka lagi |
| Rekam ride 1,29 km sebagai ride kesepuluh | Tiga badge baru, belum dibuka: 10 ride, Tahun Baru, setahun sejak ride pertama |
| Log | Tidak ada crash atau pelanggaran StrictMode |

- Badge tersimpan sekitar 3 detik setelah layar pertama tampil.
- Posisi 64 kota dicocokkan ke OpenStreetMap: selisih paling jauh 8 km.

## 7. Keamanan
Tidak ada izin, komponen, jaringan, atau input luar baru. Posisi awal ride dipakai di HP untuk menghitung matahari terbit dan tidak masuk log. Badge ikut backup karena tersimpan di database yang sama.

## 8. Penyimpangan dari spesifikasi
- Batas 1 km atau 10 menit tidak berlaku untuk angka total dan badge bulanan (D-382). Kalau berlaku, kartu tantangan bulanan bisa menulis 8 dari 8 sementara badgenya tidak datang.
- Jumlah stempel 63, lebih banyak dari 38 kota di mockup, supaya jarak antarstempel paling jauh 311 km (D-383).

`05-DATA-MODEL` §1 dan rencana fase diperbarui.

## 9. Risiko & batas yang diketahui
- Target badge dan rute Paspor tidak boleh diubah setelah rilis. Id-nya tersimpan di HP dan backup pengguna.
- Zona waktu ride tidak tersimpan. Ride dari zona lain bisa bergeser sehari dalam hitungan streak dan momen, seperti disepakati di rencana.
- Lembar konfirmasi hapus ride belum menyebut badge yang ikut hilang. Dibuat di [T39.3](../T39.3-halaman-badge/REPORT.md).
- Kolom `title` dan `image` sudah ada di tabel tapi baru dipakai badge event di T39.6.
- Waktu baca 118 ms diukur di emulator laptop. HP low-end lebih lambat, tapi hitungannya di belakang dan tidak menahan layar.

## 10. Cara menguji
Belum ada tampilan, jadi belum ada yang bisa dicoba di HP. Hasilnya mulai terlihat di T39.3.
