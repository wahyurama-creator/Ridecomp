# Rencana Fase 39 — Badge dan event

Status & checklist: [STATUS.md](STATUS.md) · Indeks: [../../MEMORY.md](../../MEMORY.md)

**Judul di roadmap:** Fase 39 — Badge dan event (sebelumnya "Event aplikasi", diperluas pemilik 2027-01-01)

**Hasil/tujuan:** Pengendara punya alasan untuk gowes lagi dan membuka RideComp: badge yang dikoleksi, perjalanan virtual Sabang–Merauke, misi mingguan, dan event musiman. Event baru muncul tanpa rilis.
**Status saat dokumen ini dibuat:** ⬜ Belum mulai. Disetujui pemilik 2027-01-01. Mockup disetujui 2027-01-01: [canvas](https://claude.ai/artifact/5Z6KQsMVqDBhEcWxFrATqi) · [T39.1](T39.1-mockup-badge-event/REPORT.md).

**Terkait:** [kartu share Fase 34](../phase34-redesign-kartu-share/PHASE-PLAN.md), [tantangan bulanan T22.4](../phase22-post-ride/PHASE-PLAN.md), cek pembaruan (D-103), urutan pemberitahuan Beranda (D-307), urutan fase (D-314).

## Yang diputuskan pemilik
Rincian: [D-374 sampai D-384](../../reports/decisions/phase39-badge-event.md).

1. Event baru tidak boleh butuh rilis. Daftarnya diunggah ke `ridecomp.ai.id`.
2. Badge yang bisa dikoleksi seperti Duolingo, dengan enam ide tambahan: nama khas Indonesia, "Sedikit lagi", jatah libur, badge momen, badge sepeda, badge rahasia.
3. Paspor Nusantara, misi mingguan, dan buka medali masuk fase ini. Peta Kabut dan maskot dikerjakan di fase sendiri sesudahnya.
4. Streak mingguan dibuat menonjol, dengan tempat sendiri di Beranda, setelah ride, dan di widget.
5. Badge daerah: tiap kota punya set badge sendiri dari tanjakan dan tempat yang dikenal pesepeda.

## Pilihan cara
| Bagian | Dipilih | Yang lain | Alasan |
|---|---|---|---|
| Sumber event | File di GitHub Pages, dibaca paling sering sekali sehari | Ditanam di APK | Pemilik minta tanpa rilis |
| | | Firebase Remote Config | Dilarang DEP-03 |
| Mengatur event | Pemilik minta ke agent, agent membuat file, skrip memeriksa, pemilik menyetujui unggahan | Halaman form di laptop; dashboard online | Event sekitar enam kali setahun. Dashboard butuh server dan akun yang harus dijaga. Form bisa menyusul tanpa mengubah app |
| Badge | Disimpan di database begitu didapat | Dihitung ulang dari ride setiap kali | Badge tidak boleh hilang karena rumus berubah. D-369 misalnya mengubah angka tanjakan |
| Cara menghitung | Satu hitungan penuh dari ringkasan semua ride, aman diulang. Jalan saat app dibuka, setelah analisis ride selesai, dan setelah ride dihapus | Langkah baru di analisis per ride (`AnalysisStep`) | Beruntun, paspor, dan total butuh semua ride sekaligus. Analisis per ride juga membaca ulang seluruh jejak GPS ride lama, padahal yang dibutuhkan hanya ringkasan dan posisi awal |

## Aturan umum
- **Ride yang dihitung:** ride RideComp yang sudah disimpan, minimal 1 km atau 10 menit bergerak. Ride indoor ikut dihitung. Hari dan minggunya ditentukan jam mulai ride, dengan zona waktu HP saat dihitung. Zona waktu ride tidak tersimpan, jadi ride dari zona lain bisa bergeser sehari; ini diterima.
- **Angka total memakai semua ride,** termasuk yang pendek: total tanjakan, Paspor, badge sepeda, dan badge bulanan. Dengan begitu angkanya sama dengan total di Riwayat dan kartu tantangan bulanan. Batas 1 km atau 10 menit berlaku untuk jumlah ride, streak, momen, dan rahasia (D-382).
- **Jarak dinilai seperti yang tampil,** dua angka di belakang koma. Ride yang tertulis 10,00 km dapat badge 10 km.
- **Ride lama ikut dihitung.** Setelah update, pengguna melihat satu ringkasan "Kamu sudah punya 14 badge". Medalinya tidak perlu dibuka satu per satu. Hal yang sama berlaku setelah memulihkan backup lama.
- **Badge tidak hilang** karena update, rumus baru, atau event berakhir. Satu pengecualian: ride dihapus, misalnya rekaman yang tidak sengaja jalan di mobil.
- **Saat ride dihapus,** syarat dihitung sebelum dan sesudahnya. Hanya badge yang tadinya terpenuhi lalu tidak lagi yang hilang, termasuk stempel paspor. Posisi sepeda di paspor ikut mundur. Misi dan event yang sudah selesai dicatat tersendiri dan tidak dihitung ulang.
- **Saat ride dilanjutkan (Fase 37),** badge yang sudah ada tetap. Hitungan berikutnya menunggu ride disimpan lagi.
- **Tidak ada di layar ride.** Tidak ada badge, misi, atau event yang muncul saat merekam.
- **Satu-satunya notifikasi** adalah pengingat streak (D-390). Tidak ada papan peringkat, XP, level, dan badge kecepatan.
- Semua dihitung di HP dan ikut backup, karena tersimpan di database.

## Badge
| Kelompok | Tingkat (usulan awal) |
|---|---|
| Ride terjauh | 10, 25, 50, 100, 150, 200 km |
| Total tanjakan | Monas 132 m, Bromo 2.329 m, Semeru 3.676 m, Puncak Jaya 4.884 m, Everest 8.849 m |
| Jumlah ride | 1, 10, 50, 100, 250, 500 |
| Beruntun | 4, 12, 26, 52 minggu |
| Bulanan | Satu badge per bulan dari tantangan yang sudah ada: 1 tercapai perunggu, 2 perak, 3 emas |
| Misi selesai | 1, 5, 10, 25, 50 |
| Momen | Ride Subuh, Ride Malam, ride 1 Januari, setahun sejak ride pertama |
| Sepeda | 1.000 km dengan sepeda yang sama, satu badge per sepeda |
| Rahasia | Ride 42 km (42,0–42,4), tiga ride dalam sehari, jarak kembar 11,1 / 22,2 / 33,3 km |
| Event | Satu badge per event, gambarnya ikut file event |

- Angka di badge dan Paspor selalu km dan meter, juga untuk pengguna mil (D-385).
- Lembar hapus ride menyebut badge yang akan ikut hilang (D-387).
- Kelompok bertingkat memakai perunggu, perak, lalu emas. Badge rahasia tampil sebagai "???".
- **Ride Subuh** dimulai dalam dua jam sebelum matahari terbit. **Ride Malam** dimulai antara matahari terbenam dan tengah malam. Keduanya minimal 5 km dan butuh posisi GPS di awal ride.
- **Beruntun** dihitung per minggu, Senin sampai Minggu, minimal satu ride. Satu minggu kosong per bulan dimaafkan tanpa menambah hitungan; bulannya mengikuti hari Senin minggu itu. Dua minggu kosong berturut-turut selalu memutus. Minggu yang sedang berjalan belum bisa memutus.
- **Sedikit lagi:** setelah ride disimpan, tampil satu target terdekat menurut persentase, paling sedikit 70 % tercapai. Kalau tidak ada, tidak tampil apa-apa.

## Streak mingguan
Aturan hitungnya sama dengan **Beruntun** di atas. Tempat tampilnya (D-377):

- **Beranda:** api dan angka di pojok kanan atas. Oranye kalau minggu ini sudah ada ride, abu-abu kalau belum. Kalau streak 0, tidak tampil.
- **Lembar streak,** dibuka dari angka itu atau dari kartu di halaman Badge: hari yang sudah ride minggu ini, jarak ke badge beruntun berikutnya, streak terpanjang, dan sisa libur bulan ini.
- **Setelah ride:** ride pertama yang dihitung tiap minggu memunculkan layar streak. Ride berikutnya di minggu yang sama tidak. Kalau ada badge baru juga, streak tampil dulu, lalu medali.
- **Sabtu dan Minggu:** kalau streak masih ada dan minggu ini belum ada ride, Beranda menampilkan kartu "Jaga 6 minggu beruntunmu". Prioritasnya satu tingkat di atas kartu event, di bawah pemulihan ride, backup, pembaruan, dan peta. Bisa ditutup sampai minggu berikutnya.
- **Widget:** tanpa rencana latihan, widget menampilkan streak dan hari yang sudah ride. Sabtu dan Minggu tanpa ride: "Jaga 6 minggu" dengan tombol Mulai. Kalau ada rencana latihan, isinya tetap dan streak hanya angka kecil di pojok. Saat merekam atau streak 0, widget tidak berubah (D-379).
- **Notifikasi HP (T39.12, D-390):** paling banyak satu per minggu, Sabtu sore, hanya kalau streak masih berjalan dan minggu ini belum ada ride. Isinya mengikuti keadaan: kalau jatah libur bulan itu masih ada, streak tidak putus dan notifikasinya bilang begitu. Kalau sudah terpakai, notifikasinya bilang streak akan hilang dan mulai dari nol. Bisa dimatikan. Sabtu sekitar 16.00 (D-396), awalnya menyala, hanya untuk streak 2 minggu atau lebih, sakelarnya di lembar streak, dan alarmnya dipasang lagi setelah HP di-restart (D-395, [mockup](mockup/11-notifikasi-streak.png)).

## Badge daerah
Tiap kota punya set badge sendiri (D-380). Emblemnya berbentuk perisai, seperti plat di kepala rangka sepeda, supaya beda dari medali gir.

- **Tanjakan:** didapat kalau dinaiki dari bawah sampai puncak dalam satu ride. Boleh berhenti. Waktu tidak dinilai dan turunannya tidak dihitung, supaya tidak mendorong ngebut. Pencocokannya memakai `SegmentMatcher` yang sudah ada.
- **Tempat:** didapat kalau ride melewatinya dalam radius tertentu, 100 sampai 170 m di Semarang (D-418).
- **Garis tanjakan** mulai setelah semua jalan masuk bergabung, dan jalur ride boleh meleset 40 m (D-417).
- **Ride lama** dilihat semuanya dulu, baru badge kota dibagikan, supaya jatuh ke ride pertama di tempat itu (D-415).
- **Kota tuntas:** badge emas kalau semua badge kota itu sudah didapat. Kalau kota itu mendapat tempat baru, badge tuntas yang sudah ada tetap.
- **Daftar kota dan tempat** ditaruh di situs seperti event, jadi kota baru tidak butuh rilis. App mengunduh daftar lengkap dan mencocokkan di HP; lokasi pengguna tidak dikirim. Setelah daftar bertambah, ride lama yang lewat di dekat tempat baru dicek lagi. Daftar ditanyakan seminggu sekali, ikut sakelar event (D-416).
- **Badge yang belum didapat** punya tombol "Buat rute" ke tempatnya.
- **Semarang dulu:** Gombel, Sigar Bencah, Trangkil, Gedong Songo, Simpang Lima, Tugu Muda, Kota Lama, Goa Kreo. Daftarnya dibenarkan pemilik 2027-01-01. Kota lain menyusul lewat situs.
- **Emblem** ditulis di daftar sebagai bentuk dan lima warna, tanpa file gambar (D-413).
- Titik lokasi dan jalur tanjakan dicek ke OpenStreetMap dan data ketinggian, tidak disalin dari aplikasi lain. Tempat harus boleh dilewati sepeda: tidak di jalan tol atau lahan tertutup.

## Paspor Nusantara
- Total jarak semua ride menjalankan sepeda virtual di rute tetap dari Sabang ke Merauke. Ini menggantikan badge total jarak.
- Jarak antarkota memakai garis lurus. Rute final: 63 stempel, 12.603 km. Medan di km 490.
- Rutenya melewati semua pulau besar, termasuk Kalimantan. Stempel pertama Banda Aceh di km 38. Jarak antarstempel paling jauh 311 km (Sorong–Manokwari). Daftarnya di `PassportRoute` dan tidak boleh diubah setelah rilis, karena stempel akan datang di jarak yang lain (D-383).
- Gambar petanya sederhana dan ditanam di app, tanpa peta online.
- Setelah Merauke, pengguna mendapat badge emas dan paspor berhenti di sana.

## Misi mingguan
- Tiap Senin tersedia tiga misi dan pengguna memilih satu. Tidak memilih juga tidak apa-apa. Pilihan tidak bisa diganti sampai Senin berikutnya.
- Jenisnya: satu ride sejauh X km, total X km seminggu, jumlah ride, total tanjakan, dan Ride Subuh. Tiga yang tampil selalu berbeda jenis.
- Target mengikuti delapan minggu terakhir, sekitar 10 % di atas kebiasaan, dibulatkan dan dibatasi. Pengguna baru mendapat target ringan.
- Ride sejak Senin ikut dihitung walau misi baru dipilih hari Rabu.

## Buka medali
- Setelah ride disimpan dan ada badge baru, medali tampil tertutup. Diketuk, HP bergetar sebentar, lalu medali terbuka. Bisa dilewati, dan bisa dibuka nanti dari halaman Badge.
- Lebih dari tiga badge sekaligus ditampilkan bersama. Animasinya pendek dan mengikuti setelan "hapus animasi" di HP.
- Tiap badge dan stempel bisa dijadikan kartu share, satu desain untuk Story dan Kotak.

## Event
Satu event berisi id, tanggal mulai dan selesai, judul dan teks (Indonesia dan Inggris), warna, tagar, gambar Story, Kotak, banner, dan badge, serta tantangan. Gambar kartunya latar penuh (D-399). Format dan batasnya: [04-INTEGRATIONS §F](../../core/04-INTEGRATIONS.md).

- **File:** satu `events.json` dengan nomor versi format, diunggah sebagai `events.signed` yang ditandatangani (D-400), gambar di folder yang sama. Tanggal ditulis tanpa zona waktu, misalnya `2027-02-08`, dan dibaca menurut waktu HP. Batas pastinya ditetapkan di T39.5, dipakai bersama oleh app dan skrip pemeriksa.
- **Ride yang dihitung** hanya yang mulai di dalam tanggal event.

- **Beranda:** satu kartu event dengan sisa hari. Prioritasnya paling rendah (D-307) dan bisa ditutup. Ketuk untuk membuka penjelasannya. Setelah tantangannya selesai, kartunya hilang dan memberi tempat ke event berikutnya (D-403).
- **Kartu share:** kategori **Event** di urutan pertama selama event berjalan dan tujuh hari sesudahnya (D-412), untuk ride yang dimulai di hari event (D-409). Isinya dua tata letak khusus, dengan rute dan tanpa rute, dan satu yang terbuka setelah tantangan selesai (D-411). Bingkai tidak dipasang di 36 desain lama.
- **Tantangan:** total jarak, jumlah ride, atau satu ride sejauh X km. Kalau selesai, badge event didapat dan bingkai "Selesai" terbuka.
- **Setelan → Pembaruan aplikasi:** tombol untuk mematikan event. Kalau mati, tidak ada permintaan jaringan.
- App mengecek saat Beranda dibuka, paling sering sekali sehari, dan tidak saat merekam (BAT-05, BAT-07). Setelah terunduh, event jalan tanpa internet dan tetap berakhir sesuai tanggal. Kalau file event tidak ada di HP, misalnya setelah memulihkan backup, app mengecek lagi tanpa menunggu sehari.
- Event yang sudah lewat disimpan tujuh hari tanpa ditampilkan. Dengan begitu ride yang disimpan terlambat tetap dihitung.

### Kalender usulan 2027
| Event | Waktu | Tantangan |
|---|---|---|
| Ramadan | 8 Februari – 9 Maret | 5 ride |
| Lebaran | 9–16 Maret | Satu ride, mulai dari 1 km |
| Hari Sepeda Sedunia | 3 Juni | Satu ride hari itu |
| Kemerdekaan | 1–17 Agustus | Total 78 km |
| Hari Pahlawan | 10 November | Satu ride 10 km |
| NATARU | 20 Desember – 1 Januari | Total 100 km |

Awal Ramadan dan Lebaran versi pemerintah baru pasti setelah sidang isbat. Tanggalnya bisa diperbaiki di situs tanpa rilis. Fase ini hanya membuat dua event pertama; sisanya dibuat dekat waktunya.

## Keamanan
- Isi file event adalah input luar. Ukuran file, jumlah event, panjang teks, tanggal, warna, dan target dibatasi. Event yang tidak lolos dilewati, yang lain tetap jalan (SEC-IN, SEC-NET-04).
- Hanya `https://ridecomp.ai.id/events/`. Ukuran, dimensi, dan SHA-256 gambar dicek sebelum gambar dibuka. Nama file di HP dibuat sendiri oleh app (SEC-IN-04).
- Teks tampil sebagai teks biasa, tanpa tautan yang bisa diketuk.
- Daftar event ditandatangani di Mac pemilik dan `gh-pages` hanya bisa diubah admin (D-400, D-401). Orang yang menguasai situs paling jauh bisa menahan event baru.
- Tidak ada izin baru. `INTERNET` sudah ada, dan pengambilnya ditaruh di `:platform` di samping cek pembaruan.
- `ridecomp.ai.id` dicatat di SEC-NET-03, `04-INTEGRATIONS.md`, threat model, dan kebijakan privasi. Tidak ada data pengguna yang dikirim. Server situs tetap melihat alamat IP, seperti kunjungan web biasa.
- Jumlah peserta tidak bisa dihitung karena tidak ada pelacakan. Gantinya tagar di kartu.

## Data
Satu tabel baru untuk badge yang didapat: id, waktu didapat, ride penyebabnya bila ada, waktu dibuka, dan untuk event juga judul serta gambar badge (paling besar 100 KB). Gambar badge disimpan di database supaya ikut backup dan tetap ada setelah dihapus dari situs. Bingkai hanya file sementara dan tidak ikut backup. Skema naik ke v21 dengan migrasi biasa, lalu v22 untuk tempat yang dicapai tiap ride (D-414). Misi yang dipilih, event terunduh, dan waktu cek terakhir disimpan di tempat setelan atau file internal, diputuskan di T39.2, T39.5, dan T39.6.

## Daftar task
- [x] T39.1 Mockup: streak mingguan, halaman Badge, Paspor, misi, buka medali, "Sedikit lagi", kartu event, kategori Event, serta bingkai dan badge Ramadan dan Lebaran. ([Report](T39.1-mockup-badge-event/REPORT.md))
- [x] T39.2 Mesin badge: aturan, beruntun, paspor, tabel v21, dan ride lama. ([Report](T39.2-mesin-badge/REPORT.md))
- [x] T39.3 Halaman Badge dan Paspor, serta angka streak di Beranda dan lembarnya. ([Report](T39.3-halaman-badge/REPORT.md))
- [x] T39.4 Layar streak setelah ride, buka medali, "Sedikit lagi", dan kartu share badge. ([Report](T39.4-setelah-ride/REPORT.md))
- [x] T39.12 Notifikasi HP kalau minggu ini belum ride dan streak masih berjalan (D-390). ([Report](T39.12-notifikasi-streak/REPORT.md))
- [x] T39.5 Event: pembaca, pengambil, penyimpan, tanda tangan, dan pemeriksa file di `scripts/`. ([Report](T39.5-mesin-event/REPORT.md))
- [x] T39.6a Kartu pengingat streak dan kartu event di Beranda, tantangan, badge event, dan sakelar di Setelan. ([Report](T39.6a-event-beranda/REPORT.md))
- [x] T39.6b Kategori Event di kartu share: dua desain selama event berjalan, desain ketiga setelah tantangan selesai. ([Report](T39.6b-kartu-event/REPORT.md))
- [x] T39.10a Mesin badge daerah: daftar kota bertanda tangan, pencocokan dengan ride, skema v22, dan isi Semarang. ([Report](T39.10a-mesin-daerah/REPORT.md))
- [x] T39.10b Tampilan badge daerah: halaman kota, medali setelah ride, "Buat rute", kartu share, dan badge Semarang tuntas. ([Report](T39.10b-tampilan-daerah/REPORT.md))
- [x] T39.10c Template, skrip, dan panduan menambah kota; garis tanjakan dicari sendiri. ([Report](T39.10c-template-kota/REPORT.md))
- [x] T39.7 Misi mingguan: satu misi dari tiga pilihan, dengan target dari kebiasaan pengguna. ([Report](T39.7-misi-mingguan/REPORT.md))
- [x] T39.11 Streak di widget, tiga ukuran. ([Report](T39.11-streak-widget/REPORT.md))
- [x] T39.8a Template, skrip, dan panduan membuat event. ([Report](T39.8a-template-event/REPORT.md))
- [x] T39.8b Isi event Ramadan dan Lebaran. ([Report](T39.8b-ramadan-lebaran/REPORT.md))
- [x] T39.9 Uji menyeluruh, perbaikan kecil, laporan, dan panduan pengguna. ([Report](T39.9-uji-menyeluruh/REPORT.md))

**Tenggat:** rilis sebelum 8 Februari, atas perintah pemilik. Kalau mepet, yang ditunda berurutan: streak di widget, badge rahasia dan badge sepeda, kartu share badge, lalu misi mingguan. Urutan pengerjaan mengikuti daftar di atas: badge daerah setelah event karena memakai pengunduh yang sama, lalu misi, lalu widget.

## Kasus yang harus benar
| # | Kasus | Yang terjadi |
|---|---|---|
| 1 | Update dengan ratusan ride lama | Semua dihitung di belakang, satu ringkasan, app tetap lancar. |
| 2 | App ditutup saat menghitung | Dilanjutkan saat dibuka lagi, tanpa badge ganda. |
| 3 | Satu ride memenuhi beberapa badge | Semua didapat, tampil bersama. |
| 4 | Ride dilanjutkan setelah disimpan (Fase 37) | Badge lama tetap, lalu dihitung ulang dari ride utuh setelah disimpan lagi, tanpa badge ganda. |
| 5 | Ride dihapus | Hanya badge yang syaratnya jadi tidak terpenuhi karena ride itu yang hilang. Badge event dan misi tetap. |
| 6 | Pulihkan backup di HP baru | Badge, stempel, dan gambar badge event kembali. |
| 7 | Minggu kosong di akhir bulan dan awal bulan berikutnya | Dua berturut-turut, beruntun putus. |
| 8 | Beruntun melewati Tahun Baru | Tetap tersambung. |
| 9 | Ride tanpa GPS atau di lokasi tanpa matahari terbit | Tidak dihitung untuk Ride Subuh dan Malam, tidak crash. |
| 10 | Misi dipilih hari Rabu, syarat sudah terpenuhi sejak Senin | Langsung selesai. |
| 11 | Sehari sebelum mulai, hari pertama, hari terakhir, sehari setelahnya | Event muncul dan hilang pukul 00.00 waktu HP. |
| 12 | Event lewat Tahun Baru | Tanggal benar. |
| 13 | HP offline setelah event terunduh | Event tetap jalan dan tetap berakhir. |
| 14 | File rusak, terlalu besar, atau hash gambar salah | Event itu tidak tampil, app normal. |
| 15 | Dua event bersamaan | Beranda menampilkan yang berakhir lebih dulu, kartu share menampilkan keduanya. |
| 16 | Event dibatalkan dari server | Hilang setelah pengecekan berikutnya. Badge yang sudah didapat tetap ada. |
| 17 | Editor kartu terbuka saat event berakhir | Tidak crash, kartu masih bisa disimpan. |
| 18 | Gayaku memakai bingkai yang sudah berakhir | Kembali ke desain biasa. |
| 19 | Ride mulai sebelum tengah malam hari terakhir | Dihitung, berdasarkan jam mulai. |
| 20 | Event dimatikan di Setelan, atau sedang merekam | Tidak ada permintaan jaringan. |
| 21 | Jenis tantangan yang belum dikenal app | Event itu dilewati. |
| 22 | Dua ride dalam satu minggu, atau ride dilanjutkan lalu disimpan lagi | Layar streak hanya sekali, di ride pertama yang dihitung. |
| 23 | Sabtu tanpa ride, streak 0 | Tidak ada kartu pengingat dan tidak ada angka di Beranda. |
| 24 | Ride pertama minggu ini kurang dari 1 km dan 10 menit | Tidak dihitung: api tetap abu-abu, layar streak tidak muncul. |
| 25 | Tanjakan dituruni, atau dinaiki dari tengah | Badge tidak didapat. |
| 26 | Daftar kota bertambah setelah ride lama | Ride lama dicek lagi, badge lama tidak ganda. |

## Risiko
- **Jam HP bisa diubah** untuk membuka event. Dibiarkan, karena hadiahnya hanya gambar.
- **Gambar** event dan badge harus buatan sendiri atau berlisensi bebas.
- **`gh-pages` juga memuat `CNAME` dan file Search Console.** Jangan terhapus saat menambah event.
- **Kebijakan privasi** ikut berubah, padahal verifikasi merek Google sedang ditinjau. Perubahannya harus tayang sebelum rilisnya keluar, atas izin pemilik.
- **Ukuran APK:** gambar badge digambar dengan kode atau vektor, bukan foto.

## Di luar lingkup
Peta Kabut, maskot, badge provinsi, hadiah badge emas, rekap Senin (semuanya masuk bank ide di roadmap). Hadiah fisik, papan peringkat, notifikasi selain pengingat streak, event buatan pengguna, dan dashboard event.

## DoD
- Semua kasus di atas punya unit test atau bukti uji, dicatat per nomor di laporan task.
- `./gradlew ktlintCheck detekt lint test koverVerify` lulus.
- Update dari 0.14.0 dengan ride lama diuji: badge lama muncul dan tidak ada data hilang.
- Satu event uji muncul dan hilang di build release dengan jam HP diubah.
- Halaman Badge tetap lancar di build release dengan 500 ride.
- Selama merekam, badge dan event tidak membaca database, jaringan, atau sensor tambahan (D-389).
- Mengunggah ke `gh-pages` hanya atas izin pemilik.
