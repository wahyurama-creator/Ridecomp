---
Phase: phase39-event-aplikasi
Status: done
Depends on: [T39.5](../T39.5-mesin-event/REPORT.md), [T39.3](../T39.3-halaman-badge/REPORT.md), [T39.4](../T39.4-setelah-ride/REPORT.md)
Related: D-403, D-404, D-405, D-406, D-407, [BUGS](BUGS.md)
---

# Feature Report — T39.6a: Streak dan event di Beranda

**Tanggal:** 2027-01-01
**Branch:** `feature/T39.6a-event-beranda`
**Status:** Diterima pemilik 2027-01-01

## 1. Ringkasan
- **Kartu streak:** "Jaga 6 minggu beruntunmu" di Beranda, Sabtu dan Minggu saat minggu itu belum ada ride. Ditutup, kembali minggu berikutnya.
- **Kartu event:** medali, kemajuan, dan sisa hari. Ketuk untuk membuka penjelasan, hadiah, dan **Matikan event**. Ditutup, tidak kembali untuk event itu.
- **Tantangan:** jumlah ride, total km, atau satu ride sejauh X km, dari ride yang mulai di dalam tanggal event.
- **Badge event:** didapat begitu tantangan selesai, lewat layar buka medali yang sudah ada. Nama dan gambarnya disimpan bersama badge, jadi tetap ada setelah event berakhir dan ikut backup.
- **Halaman Badge:** rak "Event" di bawah, hanya kalau ada isinya.
- **Setelan → Pembaruan aplikasi:** sakelar "Event musiman". Mati berarti app tidak bertanya ke situs.
- App mulai bertanya ke `ridecomp.ai.id` saat Beranda dibuka, paling sering sekali sehari, tidak saat merekam.

Beranda tetap menampilkan satu kartu. Urutannya: ride belum disimpan, backup, versi baru, peta, streak, lalu event.

T39.6 dibagi dua. Kartu share event ada di T39.6b.

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `EventProgress` | Kemajuan tantangan dan ride yang menyelesaikannya |
| | `ObserveRideNudgesUseCase` dan dua use case penutup | Kartu apa yang pantas tampil. Tidak membaca apa pun saat merekam (D-389) |
| | `BadgeBook`, `BadgeOverview` | Badge event ditambahkan, rak Event, dan event ikut "Sedikit lagi" |
| | `EventBook`, `GetEventPictureUseCase`, dua use case sakelar | Event kosong saat dimatikan; gambar badge dibaca dari database dulu |
| Data (`:data`) | `BadgeRepositoryImpl`, `EventRepositoryImpl` | Nama dan gambar badge di kolom yang sudah ada. Dua kunci setelan: `badges.streak_closed`, `events.closed`. Skema tetap v21 |
| Presentation | `HomeNudgeCards`, `HomeViewModel` | Dua kartu dan lembar event |
| | `BadgeLabels`, `BadgeDetailSheet`, `AlmostThereCard` | Nama, kalimat, dan kemajuan badge event |
| | `AppUpdateScreen`, `AppUpdateViewModel` | Sakelar |
| `:ui-common` | `EventPicture` | Gambar event, dibuka di luar thread layar, empat terakhir disimpan di memori |

## 3. Dependency baru
Tidak ada. Izin juga tidak bertambah.

## 4. Resource & siklus hidup
Tidak ada GPS, BLE, wakelock, alarm, atau service baru. Gambar yang sudah dibuka dibatasi empat buah. Gambar di atas 1.080 piksel ditolak sebelum dibuka.

## 5. Checklist kode
- Dependency rule, penamaan, waktu dari `Clock`, kerja berat di luar thread layar: ya.
- Tidak ada `!!`, magic number, catch kosong, atau `RULE-EXCEPTION` baru.

## 6. Hasil testing
- `./gradlew ktlintCheck detekt lint test koverVerify assembleDebug`: BUILD SUCCESSFUL, 1.993 test, 0 gagal, 2 dilewati. Sebelum task ini 1.958.
- `BadgeRepositoryTest` di emulator: 10 dari 10 lulus.
- 34 perubahan sengaja di aturan event, kartu, dan rak badge. 30 membuat test yang tepat gagal dan satu tidak bisa dikompilasi. Tiga lolos: satu celah test yang sudah ditutup, satu kode berlebih yang sudah dihapus, dan satu yang tidak mengubah hasil karena database mengabaikan badge yang sama.

Uji emulator Android 17 memakai dua event contoh yang ditandatangani kunci asli, jam yang digeser, dan kait sementara yang sudah dicabut. Event contoh bertanda tangan sudah dihapus.

| Kasus (nomor di rencana fase) | Hasil |
|---|---|
| Sabtu 13 Februari tanpa ride, streak 36 | Urutan kartu benar: backup, peta, streak, lalu event, satu per satu setelah ditutup |
| Kartu streak ditutup, lalu Sabtu berikutnya | Kembali |
| Sabtu dengan ride di minggu itu | Tidak ada kartu streak |
| Kartu event ditutup | Hilang sampai event itu berakhir |
| 2 dari 5 ride | Kartu dan lembar sama dengan mockup |
| Ride kelima direkam di app dengan GPS tiruan | Medali "5 ride Ramadan", bisa dibagikan, kartu di Beranda hilang |
| 9 Maret, Ramadan dan Lebaran (15) | Lebaran tampil setelah Ramadan ditutup atau selesai |
| 17 Maret, sehari setelah Lebaran (11) | Kartu hilang |
| Dimatikan dari lembar dan dari Setelan (20) | Kartu hilang, badge yang sudah didapat tetap ada dengan gambarnya. Dinyalakan lagi, kartu kembali |
| Tema gelap dan terang, bahasa Inggris, mendatar, lebar 320 dp, huruf 200 % | Terbaca, isi lembar bisa digulir |
| Build release (R8): pemasangan baru, lalu satu ride saat Lebaran | Kartu, streak, "Ride pertama", dan "Ride Lebaran" tampil dengan gambarnya |

Lewat unit test saja: ride dihapus setelah badge event didapat (5), event ditarik dari situs (16), ride yang mulai sebelum tengah malam (19), event yang baru terunduh setelah ridenya selesai, dan kartu saat merekam.

Kasus 6 (pulihkan backup) tidak dijalankan dari awal sampai akhir. Yang diuji: nama dan gambar badge tersimpan di database, dan backup menyalin seluruh database.

Tidak ada crash. StrictMode bersih di Beranda.

## 7. Keamanan
- **Input luar (1):** daftar event tetap lewat tanda tangan (D-400). Gambar badge dari backup yang dipulihkan dicek ukurannya sebelum dibuka, dan badge event tanpa nama dilewati.
- **Jaringan (6):** `https://ridecomp.ai.id` saja, mulai dipanggil di task ini. SEC-NET-03, `docs/releases/PRIVACY.md`, dan README sudah menyebutnya. Kebijakan privasi di situs belum diubah; itu dilakukan saat rilis dengan izin pemilik.
- **Data pengguna (8, 12):** tidak ada yang dikirim. Tantangan dihitung di HP.
- Poin lain: tidak ada komponen, izin, PendingIntent, SQL mentah, rahasia, atau dependency baru.
- Android Lint Security: 0 temuan.

## 8. Penyimpangan dari spesifikasi
- Hadiah di lembar event tertulis "badge khusus". Mockup menulis "badge dan kartu khusus"; kartunya baru ada di T39.6b, lalu tulisannya ikut berubah.

## 9. Risiko & batas yang diketahui
- Badge event tidak hilang kalau ridenya dihapus, sesuai rencana fase. Artinya ride bisa dihapus setelah badge didapat.
- Kartu memakai tanggal saat Beranda terakhir membaca data. App yang dibiarkan terbuka melewati tengah malam baru berubah setelah ada perubahan data atau Beranda dibuka lagi.
- Event sungguhan dari situs belum bisa dicoba sampai filenya diunggah (T39.8, izin pemilik).
- Belum dicoba di HP sungguhan.

## 10. Cara menguji
1. Buka Setelan → Pembaruan aplikasi. Sakelar "Event musiman" menyala.
2. Hari Sabtu tanpa ride minggu itu, dengan streak 1 minggu atau lebih: kartu streak muncul di Beranda.
3. Event baru terlihat setelah `events.signed` ada di situs (T39.8).
