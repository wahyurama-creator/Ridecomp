---
Phase: phase39-event-aplikasi
Status: in-progress
Depends on: [T39.1](../T39.1-mockup-badge-event/REPORT.md)
Related: D-374, D-398, D-399, [BUGS](BUGS.md)
---

# Feature Report — T39.5: Mesin event

**Tanggal:** 2027-01-01
**Branch:** `feature/T39.5-mesin-event`
**Status:** Menunggu review pemilik

## 1. Ringkasan
App bisa mengambil event dari `ridecomp.ai.id`, memeriksanya, menyimpannya, dan tahu event mana yang berjalan hari ini. Belum ada tampilan, dan belum ada bagian app yang memanggilnya. Itu T39.6.

- **Paling sering sekali sehari,** hanya saat dipanggil Beranda nanti. Tidak saat merekam dan tidak kalau event dimatikan.
- **Gambar diunduh sekali,** mulai 14 hari sebelum event, lalu dihapus 7 hari sesudahnya.
- **Tanpa internet** event tetap mulai dan berakhir pukul 00.00 waktu HP.
- **Event yang salah dilewati,** yang lain tetap jalan.
- **Pemeriksa file:** `scripts/check-events.sh` membaca `site/events` dengan pembaca app sendiri dan menyebut apa yang salah. Ikut jalan di `./gradlew test` begitu foldernya ada.

Format dan batasnya: [04-INTEGRATIONS §F](../../../core/04-INTEGRATIONS.md).

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `AppEvent`, `problem()`, `webpSize` | Isi event, aturan yang membuatnya ditolak, ukuran gambar tanpa membukanya |
| | `EventBook` | Kapan bertanya ke situs, gambar mana yang diunduh dan dihapus |
| | `CheckEventsUseCase`, `ObserveEventsUseCase` | Dipakai T39.6 |
| Data (`:data`) | `EventRepositoryImpl` | Dua kunci setelan: `events.enabled`, `events.next_check_ms`. Skema tetap v21 |
| `:platform` | `HttpSiteSource` | Pengambil file dari situs, dipakai lagi untuk daftar kota di T39.10 |
| | `EventsJson`, `AndroidEventFiles` | Pembaca daftar, dan folder di `noBackupFilesDir` |
| | `readLimited`, `readTextLimited` | Baca dengan batas ukuran. Sebelumnya tersalin di kelas Strava, Drive, cuaca, dan cek pembaruan; keempatnya sekarang memakai yang ini |

## 3. Dependency baru
Tidak ada.

## 4. Resource & siklus hidup
Tidak ada GPS, BLE, wakelock, alarm, atau service. Satu koneksi HTTPS per file dengan batas waktu 10 dan 15 detik, ditutup di `finally`. Folder event paling besar sekitar 850 KB per event yang dekat.

## 5. Checklist kode
- Dependency rule, penamaan, waktu dari `Clock`, kerja berat di luar thread layar: ya.
- Tidak ada `!!`, magic number, catch kosong, atau `RULE-EXCEPTION` baru.

## 6. Hasil testing
- `./gradlew ktlintCheck detekt lint test koverVerify assembleDebug`: BUILD SUCCESSFUL, 1.951 test, 0 gagal, 2 dilewati. Sebelum task ini 1.912.
- Sembilan perubahan sengaja di `EventBook` dan use case-nya masing-masing membuat test yang tepat gagal.
- Daftar rusak: 3.000 percobaan acak dan potongan di berbagai panjang, tidak ada yang membuat pembaca gagal.

Uji emulator Android 17 memakai kait sementara di build debug, yang sudah dicabut dan tidak ikut di-commit:

| Kasus (nomor di rencana fase) | Hasil |
|---|---|
| Situs asli, belum ada event | Jawaban 404, tidak ada event |
| Ambil gambar sungguhan dari situs | 38.396 byte, SHA-256 sama dengan di repo. Dengan batas 1.000 byte ditolak |
| 15 hari sebelum mulai, lalu sehari sebelum (11) | Hanya daftar, lalu empat gambar |
| 8 Februari 00.00 (11) | Event tampil tanpa bertanya ke situs |
| 9 Maret, dua event (15) | Keduanya, yang berakhir lebih dulu di depan |
| 10 Maret 00.00 (11) | Event pertama hilang |
| 8 hari setelah berakhir | Gambarnya terhapus |
| Tanpa internet di tengah event (13) | Event tetap jalan. Coba lagi setelah satu jam, tidak sebelumnya |
| Daftar terpotong, HTML, atau 60.000 tingkat (14) | Daftar lama tetap dipakai, tidak crash |
| Gambar terpotong (14) | Event itu tidak tampil, besoknya tampil setelah filenya diperbaiki |
| Jenis tantangan asing (21) | Event itu dilewati |

Lewat unit test saja: event melewati Tahun Baru (12), event ditarik dari situs (16), ride yang mulai sebelum tengah malam (19), event dimatikan dan sedang merekam (20), HP penuh, dan backup yang dipulihkan.

Tidak ada crash atau pelanggaran StrictMode di log yang diperiksa.

## 7. Keamanan
- **Input luar (1):** daftar dan gambar. Ukuran, kedalaman, jumlah, panjang teks, karakter kontrol, tanggal, warna, target, nama file, SHA-256, dan dimensi dicek.
- **File (4):** hanya di internal storage, namanya dibuat app. Nama file dari situs hanya dipakai untuk alamat unduhan, setelah dicek.
- **Jaringan (6):** `https://ridecomp.ai.id` saja, tanpa redirect, tanpa data pengguna. Dicatat di SEC-NET-03 dan threat model.
- **Error (11):** hanya ke log.
- Poin lain: tidak ada komponen, izin, PendingIntent, SQL mentah, rahasia, atau dependency baru.
- Android Lint Security: 0 temuan.

## 8. Penyimpangan dari spesifikasi
- Gambar kartu adalah latar penuh, bukan bingkai transparan (D-399). Ini mengikuti mockup yang disetujui.
- Empat kelas jaringan lama ikut disentuh supaya baca-terbatas tidak tersalin lima kali. Perilakunya sama.

## 9. Risiko & batas yang diketahui
- Strava, Drive, cuaca, dan cek pembaruan belum dicoba ulang ke server aslinya setelah kodenya digabung. Yang jalan hanya unit test dan pengambilan dari situs dengan kode yang sama.
- Build release belum diuji, karena belum ada bagian app yang memakai mesin ini. Masuk T39.6 dan T39.9.
- Unduhan event sungguhan dari situs baru bisa diuji setelah filenya diunggah, atas izin pemilik.
- Kebijakan privasi di situs perlu menyebut `ridecomp.ai.id/events` sebelum rilis.
- Event yang dimatikan menyisakan gambarnya di HP, paling besar 850 KB, sampai dinyalakan lagi.

## 10. Cara menguji
1. Buat `site/events/events.json` dan gambarnya menurut 04-INTEGRATIONS §F.
2. Jalankan `scripts/check-events.sh`. Hasilnya `events OK`.
3. Ubah satu angka target menjadi 500, lalu jalankan lagi. Skrip menyebut event dan batasnya.
4. Di app belum ada yang terlihat sampai T39.6.
