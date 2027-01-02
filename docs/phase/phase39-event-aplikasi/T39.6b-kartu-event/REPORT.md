---
Phase: phase39-event-aplikasi
Status: done
Depends on: [T39.5](../T39.5-mesin-event/REPORT.md), [T39.6a](../T39.6a-event-beranda/REPORT.md)
Related: D-409 sampai D-412, [bugs](BUGS.md), [mockup T39.1](../T39.1-mockup-badge-event/REPORT.md)
---

# Feature Report — T39.6b: Kartu share event

**Tanggal:** 2027-01-01
**Branch:** `feature/T39.6b-kartu-event`
**Status:** Diterima pemilik 2027-01-01

## 1. Ringkasan
Selama event berjalan dan tujuh hari sesudahnya, galeri "Pilih gayamu" punya kategori **Event** di urutan pertama. Ada tiga desain per event:

- **Ramadan:** latar event, judul, tanggal, rute, jarak, dan tiga angka.
- **Ramadan angka:** sama, tanpa rute. Ride tanpa GPS tetap punya desain ini.
- **Ramadan selesai:** medali dan jumlah semua ride event sampai ride yang menyelesaikan tantangannya. Sebelum itu kartunya redup dengan tulisan "3 ride lagi" dan tidak bisa dibuka.

Kartu hanya ada di ride yang dimulai di hari event. Kalau dua event berjalan, keduanya tampil. Sesudah event berakhir, kartu "selesai" yang tidak tercapai tidak tampil lagi. Judul, warna, latar, dan tagar datang dari file event, jadi event baru langsung punya kartu tanpa rilis.

Lembar event di Beranda sekarang menulis "Hadiah: badge dan kartu khusus", sama dengan mockup.

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `ShareDesigns` | Kategori `EVENT`, tiga desain, elemen `MEDAL`. Total 39 desain |
| | `ShareEvent`, `ObserveShareEventsUseCase` | Event mana yang berlaku untuk ride ini, sisa tantangan, dan jumlahnya |
| Presentation | `EventDesigns` | Tata letak tiga desain untuk Story dan Kotak |
| | `ShareCardViewModel` | Kartu galeri sekarang pasangan desain dan event, supaya dua event punya editan sendiri-sendiri |
| | `ShareGallery`, `ShareEditor`, `SharePage` | Kartu terkunci, tab yang sesuai, dan pemuatan gambar |
| `:ui-common` | `EventPicture` | Jenis `STORY` dan `SQUARE`. Ikon gembok baru |

## 3. Dependency baru
Tidak ada. Izin dan skema database juga tidak berubah.

## 4. Resource & siklus hidup
Gambar Story 8 MB setelah dibuka, jadi tidak disimpan di cache. Hanya gambar yang dibutuhkan kartu di layar yang dimuat, lalu dilepas saat halaman ditutup. Di emulator, app memakai 156 MB di galeri tanpa event, 188 MB dengan dua event, dan 163 MB setelah satu kartu dibuka.

Tidak ada GPS, jaringan, alarm, atau pekerjaan latar baru.

## 5. Checklist kode
- Dependency rule, penamaan, waktu dari `TrainingCalendar`, dan gambar di luar thread layar: ya.
- `EventDesigns.kt` memakai pengecualian angka tata letak yang sudah disetujui untuk kartu share (KT-06, D-303).

## 6. Hasil testing
- `./gradlew ktlintCheck detekt lint test koverVerify assembleDebug`: BUILD SUCCESSFUL, 2.004 test, 0 gagal, 2 dilewati. Sebelum task ini 1.993.
- `CardRenderTest` di emulator: 8 dari 8 lulus. Tidak ada elemen keluar kartu di 39 desain, termasuk judul event 40 huruf.
- `CardGesturesTest`: 2 test gagal karena Espresso belum mendukung Android 17. Temuan lama ([T39.3](../T39.3-halaman-badge/BUGS.md) nomor 2), bukan dari task ini.
- 13 perubahan sengaja di aturan event dan galeri, semuanya membuat test yang tepat gagal.

Uji emulator Android 17 memakai latar dari mockup T39.1, jam yang digeser, kait sementara yang sudah dicabut, dan kunci tanda tangan khusus uji yang sudah dihapus. Kunci asli tidak dipakai.

| Kasus (nomor di rencana fase) | Hasil |
|---|---|
| 9 Februari, 2 dari 5 ride | Dua kartu terbuka, kartu ketiga "3 ride lagi" |
| 9 Maret, Ramadan dan Lebaran (15) | Enam kartu, Ramadan di depan. "5 ride Ramadan" berisi 92,0 km dari lima ride, selesai 12 Februari |
| Editor terbuka saat lewat tengah malam (17) | Kartu tetap ada dan bisa disimpan |
| Gaya disimpan dari kartu event, dibuka di ride lain sesudah event (18) | Tampil di kartu biasa |
| Ride di luar hari event | Tidak ada kategori Event |
| Event dimatikan (20) | Tidak ada kategori Event |
| Ride tanpa GPS | Hanya "angka" dan "selesai" |
| Simpan ke galeri HP | 1080×1920, sama dengan di layar |
| Bahasa Inggris, lebar 360 dp, huruf 130 %, tantangan km | Terbaca |
| Build release (R8), tanpa event | Galeri, editor, dan simpan berjalan |

Tidak ada crash.

Masa tampil tujuh hari sesudah event (D-412) ditambahkan setelah uji emulator ini. Itu diuji lewat unit test saja.

## 7. Keamanan
- **Input luar (1):** gambar sudah diperiksa saat diunduh (tanda tangan, SHA-256, ukuran). Sebelum dibuka, sisi terpanjangnya dicek lagi: 1.920 untuk Story, 1.080 untuk lainnya.
- **Privasi (8):** "Sembunyikan awal & akhir rute" berlaku juga untuk kartu event.
- Poin lain: tidak ada komponen, izin, PendingIntent, SQL, jaringan, rahasia, atau dependency baru.
- Android Lint Security: 0 temuan.

## 8. Penyimpangan dari spesifikasi
- Urutan angka mengikuti desain lain: tanjakan, waktu, rata-rata. Mockup menulis waktu lebih dulu. Urutannya bisa diubah di tab Data.
- Kotak memakai tiga angka, mockup dua.

## 9. Risiko & batas yang diketahui
- Kartu hilang tujuh hari setelah event berakhir, bersama gambarnya.
- Latar Ramadan di mockup punya bintang dan kubah yang menyentuh tulisan ([BUGS](BUGS.md) nomor 1). Diperbaiki di T39.8b.
- Kartu event di build release belum dicoba dengan event sungguhan, karena filenya belum ada di situs.
- Belum dicoba di HP sungguhan.

## 10. Cara menguji
1. Event baru terlihat setelah `events.signed` ada di situs (T39.8b).
2. Buka satu ride dari hari event → **Bagikan sebagai gambar** → **Event**.
