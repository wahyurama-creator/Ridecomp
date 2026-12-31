# Rencana Fase 37 — Lanjutkan ride

Status & checklist: [STATUS.md](STATUS.md) · Indeks: [../../MEMORY.md](../../MEMORY.md)

**Judul di roadmap:** Fase 37 — Lanjutkan ride

**Hasil/tujuan:** Ride yang tidak sengaja diakhiri bisa dilanjutkan tanpa kehilangan data.
**Status saat dokumen ini dibuat:** ⬜ Belum mulai. Urutan fase disetujui pemilik 2026-12-28 (D-314). Dua keputusan awal diambil pemilik 2026-12-31 (D-342, D-343). Mockup T37.1 disetujui pemilik 2026-12-31 (D-344, D-345).

**Terkait:** pemulihan setelah app mati ([03-ARCHITECTURE](../../core/03-ARCHITECTURE.md) §4.5), [upload Strava](../phase05-strava/PHASE-PLAN.md).


## Keadaan sekarang
- App ter-kill: sudah tertangani. Data ditulis tiap 5 detik. Saat app dibuka muncul Lanjutkan, Simpan, Buang. Kalau sistem menghidupkan lagi service, rekaman lanjut sendiri.
- SELESAI ditekan: `RideStateMachine` hanya mengizinkan Simpan atau Buang dari keadaan selesai. Layar ringkasan juga hanya punya dua tombol itu.
- Sudah disimpan: tidak ada jalan kembali.

## Yang dilihat pengguna
1. **Layar ringkasan:** tombol ketiga, **Lanjutkan ride**, tanpa dialog. Ride langsung merekam lagi.
2. **Detail ride:** menu titik tiga berisi **Lanjutkan ride ini**, dengan satu konfirmasi. Hanya untuk ride yang direkam di RideComp, ride terakhir, paling lama 12 jam setelah disimpan, dan saat tidak ada ride lain yang berjalan. Halaman ini belum punya titik tiga, jadi tombolnya baru dan hanya muncul saat syaratnya terpenuhi.

Mockup: [canvas](https://claude.ai/artifact/GSm1MNP3FiXQEaFHB8zfra) · [ringkasan](mockup/01-ringkasan.png) · [detail ride](mockup/02-detail-ride.png) · [Strava](mockup/03-strava.png) · [ride yang dibuka lagi](mockup/04-ride-dibuka-lagi.png)

Waktu di antara selesai dan lanjut dihitung berhenti. Jarak tidak ditarik lurus dari titik terakhir ke titik baru.

## Cara kerja
Kedua pintu memakai jalur pemulihan yang sudah ada (`RecordingSession.resume`). Jalur itu sudah mengembalikan total, sensor, lap terakhir, dan langkah workout. Tidak ada jalur kedua.

- Dari ringkasan: service menulis sisa data, memulihkan ride yang sama sebagai PAUSED, lalu menjalankan perintah Lanjutkan yang biasa (D-346). Kalau menulis atau membaca gagal, ride tetap di ringkasan dan muncul pesan.
- Dari detail ride: status ride diubah dari FINISHED ke PAUSED, lalu dipulihkan dan dilanjutkan dengan cara yang sama. Kalau app mati setelah itu, kartu pemulihan yang lama tetap bekerja.
- Saat dibuka lagi, tanjakan kembali ke angka GPS, tanda analisis dihapus, dan file FIT lama dihapus. Setelah disimpan lagi, semuanya dihitung dari awal (D-347).
- `ended_at` tidak dihapus saat ride dibuka lagi. Ride belum selesai yang punya `ended_at` berarti ride lama yang dibuka lagi, tanpa mengubah skema DB. Skema baru naik di T37.4 (v19) untuk angka yang terkirim ke Strava (D-353).

**Alternatif yang ditolak:** membuat ride baru lalu menggabungkannya. Butuh penggabung lap, event, dan total, dan hasil akhirnya sama.

## Bahaya utama
**Buang pada ride yang dibuka lagi akan menghapus seluruh ride lama.** Karena itu Buang tidak ditampilkan untuk ride seperti ini, baik di ringkasan, layar jeda, maupun kartu pemulihan, dan `:core` ikut menolaknya. Yang tersedia hanya Lanjutkan dan Simpan. Menghapus tetap bisa dari Riwayat.

## Ride yang sudah di Strava
API Strava tidak bisa mengganti isi aktivitas yang sudah terkirim.

| Pilihan | Kelebihan | Kekurangan |
|---|---|---|
| **A. Tetap boleh dilanjutkan (dipilih, D-342)** | Berguna juga untuk pengguna upload otomatis | Pengguna harus menghapus aktivitas lama di Strava sendiri, lalu kirim ulang |
| B. Tidak boleh kalau sudah terkirim | Paling sederhana | Dengan upload otomatis, fitur ini hampir tidak pernah tersedia |

Dengan A, app memberi tahu sebelum melanjutkan dan menampilkan langkahnya setelah disimpan. Kiriman yang masih antre ditahan sampai ride disimpan lagi (D-352).

Upload otomatis harus ditahan untuk ride ini sampai pengguna menekan Upload lagi. Kalau dikirim selagi aktivitas lama masih ada, Strava menjawab duplikat, dan app sekarang mencatat duplikat sebagai "sudah di Strava" (`StravaUploadState.DUPLICATE`), padahal isinya versi lama. App tidak bisa memeriksa sendiri apakah yang lama sudah dihapus, karena izinnya hanya `activity:write`.

## Daftar task
- [x] T37.1 Mockup: ringkasan dengan tiga tombol, menu detail ride, konfirmasi, dan pemberitahuan Strava. Butuh persetujuan pemilik.
- [x] T37.2 Lanjutkan dari ringkasan.
- [x] T37.3 Lanjutkan ride yang sudah disimpan: syarat 12 jam, larangan Buang, dan hitung ulang data turunan (rekor, segmen, beban latihan, jarak komponen sepeda, file FIT).
- [x] T37.4 Aturan Strava sesuai pilihan pemilik.
- [ ] T37.5 Uji menyeluruh, laporan, dan panduan pengguna.

## Kasus yang harus benar
| # | Kasus | Yang terjadi |
|---|---|---|
| 1 | Selesai, 10 menit kemudian lanjut dari tempat lain | Waktu bergerak dan jarak tidak bertambah selama jeda. |
| 2 | Selesai lalu lanjut di tengah lap | Lap yang sama berlanjut, tidak terpotong. |
| 3 | Selesai lalu lanjut saat workout | Langkah workout tetap. |
| 4 | Lanjut, lalu app dimatikan paksa | Kartu pemulihan muncul, data lama dan baru utuh. |
| 5 | Ride lama dibuka lagi | Buang tidak ada di mana pun. |
| 6 | Ride lama dibuka lagi lalu langsung disimpan | Jarak dan tanjakan sama. Waktu bergerak bisa bertambah beberapa detik, waktu total bertambah selama jeda (D-348). |
| 7 | Ride dilanjutkan dan memecahkan rekor | Rekor, segmen, dan beban latihan dihitung sekali, tidak dobel. |
| 8 | Lebih dari 12 jam, atau bukan ride terakhir | Menu tidak muncul. |
| 9 | Jam HP dimundurkan | Menu tidak muncul, app tidak crash. |
| 10 | Upload Strava sedang antre | Kiriman lama tidak terkirim setengah jadi. |
| 11 | Backup dibuat saat ride lama sedang dibuka | Ride tidak hilang dari backup. |
| 12 | GPS dan sensor setelah lanjut | Menyala lagi. Setelah simpan, semuanya mati. |
| 13 | Sistem mematikan app di latar saat merekam (T37.4 #7) | Rekaman pulih sendiri tanpa crash. Kalau Android menolak, ride menunggu di kartu Beranda. |

## Di luar lingkup
Menggabungkan dua ride yang sudah disimpan, memotong ride, melanjutkan ride yang lebih lama dari 12 jam.

## Keputusan pemilik
1. Tombol di ringkasan: B bertumpuk (D-344, [mockup](mockup/01-ringkasan.png)).
2. Kartu Strava setelah disimpan lagi: A perbandingan (D-345, [mockup](mockup/03-strava.png)). Jarak dan waktu lama disimpan saat ride dikirim (D-353).
3. Strava pilihan A (D-342), batas 12 jam dan hanya ride rekaman RideComp (D-343).

Kartu kuning di Beranda untuk ride yang belum disimpan diganti dengan gaya kartu "Ride terakhir", juga untuk ride biasa (masukan pemilik 2026-12-31, [mockup](mockup/04-ride-dibuka-lagi.png)).

"View on Strava" membuka halaman aktivitas itu di strava.com, memakai tautan yang sudah ada di app (`StravaConfig.ACTIVITY_URL_PREFIX`). Browser atau app Strava yang terbuka ditentukan oleh HP.

## DoD
- Semua kasus di atas punya unit test atau bukti uji, dicatat per nomor di laporan task.
- `./gradlew ktlintCheck detekt lint test koverVerify` lulus.
- Kasus 1, 4, 5, dan 12 diuji di perangkat atau emulator dengan build release.
