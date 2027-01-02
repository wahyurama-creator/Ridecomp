# 12 — Spesifikasi Fitur Tambahan

Fitur-fitur ini dipilih pemilik proyek dengan referensi Garmin Edge, Wahoo, dan Strava, disesuaikan agar **berjalan offline, tanpa server, dan ringan di HP low-end**. Semua ambang di bawah adalah **nilai default yang bisa diatur** (KT-06) dan harus divalidasi lewat uji lapangan; ubah dengan persetujuan bila hasil uji menunjukkan nilai lain lebih baik.

| ID | Fitur | Fase | Detail |
|---|---|---|---|
| AP | Jeda & lanjut otomatis (auto-pause/resume) | 1 | §1 |
| RM | Pengingat minum & makan | 1 | §2 |
| BM | Mode baterai kritis otomatis | 1 | §3 |
| PR-F | Profil aktivitas (Road, Gravel, MTB, Indoor, Commute, Sepeda lipat) | 2 | §4 |
| INC | Deteksi insiden/jatuh + SMS darurat | 2 | §5 |
| CL | Info tanjakan otomatis (ala ClimbPro) | 3 | §6 |
| TW | Peringatan belokan | 3 | §7 |
| BE | Personal record & best efforts | 4 | §8 |
| SG | Segmen pribadi | 4 | §9 |
| TL | Beban latihan (fitness, kelelahan, form) | 4 | §10 |
| SC | Kartu share WA/IG | 4 | §11 |
| BK | Backup & restore data | 2 | §12 |
| AN | Analisa ride di detail (kecepatan, elevasi, HR, zona power Z1–Z7) | 11 | `phase/phase11-ux-analysis-maps/PHASE-PLAN.md` §5 (T11.1–T11.6) |
| UT | Usaha terbaik otomatis & bagian Hasil | 11 | `phase/phase11-ux-analysis-maps/PHASE-PLAN.md` §5 (T11.7–T11.8) |
| TM | Tema terang/gelap | 11 | `phase/phase11-ux-analysis-maps/PHASE-PLAN.md` §5 (T11.9–T11.10) |
| PO | Peta tanpa internet (cache, unduh rute/area) | 11 | `phase/phase11-ux-analysis-maps/PHASE-PLAN.md` §5 (T11.11–T11.14) |
| SW | Detak jantung dari smartwatch (broadcast HR, Wear OS, jam tangan eksperimental) | 12 | `phase/phase12-smartwatch-hr/PHASE-PLAN.md` §5 (T12.1–T12.5) |
| GP | Jeda GPS adaptif untuk ride panjang | 28 | §3.1 |
| CO | Coach latihan: tujuan, target harian, pengingat | 16 | §10.4 |
| WO | Workout terstruktur | 23 | `phase/phase23-structured-workout/PHASE-PLAN.md` |
| CU | Ramalan cuaca & peringatan hujan | 26 | `phase/phase26-weather/PHASE-PLAN.md` |
| PL | Jalur balik, peta semua ride, data ketinggian, peta 38 provinsi | 27 | `phase/phase27-advanced-maps/PHASE-PLAN.md` |
| GH | Ghost & bandingkan dua ride | 29 | `phase/phase29-advanced-analysis/PHASE-PLAN.md` |
| BR | Buat rute sendiri (daftar kasus lengkap) | 31 | `phase/phase31-route-builder/PHASE-PLAN.md` |

---

## 1. Jeda & lanjut otomatis (AP)

**Tujuan:** saat pengendara berhenti (lampu merah, warung, istirahat), rekaman otomatis dijeda sehingga waktu bergerak dan kecepatan rata-rata akurat, lalu otomatis lanjut saat bergerak lagi, tanpa menyentuh HP.

### 1.1 Perilaku
- Setting (per profil aktivitas, §4): **Aktif/Nonaktif** (default aktif), **ambang kecepatan** (default 2 km/h), **jeda setelah diam selama** (pilihan 3 / 5 / 10 / 30 detik; default 5 detik).
- **Auto-pause:** kecepatan < ambang **dan** tidak ada perpindahan berarti selama durasi yang dipilih → status `autoPaused`.
- **Auto-resume:** kecepatan > ambang + 1 km/h (histeresis) selama ≥ 2 detik **dan** perpindahan nyata → status `recording`.
- **Tanjakan curam yang sangat pelan** (T10.28, D-444): yang sudah ≥ 10 detik di bawah 6 km/h baru dijeda setelah 30 detik tanpa maju 10 m, berapa pun pilihan detiknya kalau lebih pendek. Dari jeda, maju terus 30 detik juga melanjutkan ride tanpa harus mencapai 3 km/h. Kalau HP-nya melaporkan 0 atau hampir 0 saat pelan, barometer yang naik terus jadi buktinya (D-446). Detik diam tetap dibuang seperti biasa, hanya labelnya yang muncul lebih lambat.
- **GPS meloncat saat diam** (D-445): kecepatan yang mustahil untuk sepeda yang baru berangkat butuh 30 detik dan 100 m sebelum ride lanjut.
- Hanya berlaku dari status `recording`/`autoPaused`. **Pause manual tidak pernah di-resume otomatis.**
- Saat `autoPaused`:
  - Layar ride menampilkan label besar **"JEDA OTOMATIS"** (warna `warn`), angka tetap terlihat.
  - Getar pendek saat masuk & keluar jeda (bisa dimatikan); bunyi opsional.
  - Waktu bergerak berhenti; waktu total tetap berjalan; jarak tidak bertambah.
- Saat kecepatan di bawah ambang, detiknya ditahan dulu (paling banyak 60). Jadi jeda: dibuang. Jalan lagi: direkam semua. Saat mulai bergerak dari jeda, detiknya ditahan sampai lanjut otomatis terkonfirmasi, lalu direkam, dan event `auto_resume` memakai waktu mulai jalan (D-366).
  - Notifikasi foreground menampilkan "Jeda otomatis".
- **Diam lama:** jika `autoPaused` > 15 menit (setting), tampilkan pertanyaan "Selesai ride?" (Simpan / Lanjutkan). **Tidak pernah menghentikan ride otomatis.** GPS diturunkan ke interval 5 detik (BAT-03) sampai bergerak lagi.

### 1.2 Sumber deteksi
| Kondisi | Sumber kecepatan | Catatan |
|---|---|---|
| Sensor roda (CSC) aktif | Sensor roda | Paling akurat & responsif: roda berhenti = 0 dalam ≤ 3 dtk |
| Tanpa sensor roda | GPS | Wajib cek perpindahan: jarak dari titik jeda > max(akurasi GPS, 10 m) sebelum resume, agar **GPS drift saat diam tidak memicu resume palsu** |
| Indoor (§4) | Sensor roda saja | Tanpa GPS |

Cadence **tidak** dipakai untuk resume (pengendara bisa mengayuh di tempat atau trackstand).

### 1.3 Data
- Event `auto_pause` / `auto_resume` dicatat; di FIT ditulis sebagai event timer stop/start.
- Uji: lampu merah, diam dengan GPS drift, tanjakan sangat pelan (2–5 km/h tidak boleh kehilangan tanjakan), istirahat di tengah tanjakan, GPS yang meloncat saat diam, dorong sepeda.

---

## 2. Pengingat minum & makan (RM)

- Setting per profil: **Minum** tiap X menit (default 20), **Makan** tiap Y menit (default 45), masing-masing bisa nonaktif; opsi berbasis jarak (tiap N km) sebagai alternatif.
- Dihitung berdasarkan **waktu bergerak** (tidak berjalan saat jeda).
- Saat waktunya: banner atas (ikon botol/makanan) + getar 2x + bunyi opsional; layar dinyalakan sejenak bila mode redup.
- Banner punya tombol **"Sudah"** (reset hitungan) dan **"Tunda 5 menit"**; tanpa respons → hilang setelah 10 detik dan diingatkan lagi 5 menit kemudian (maks 2x).
- Ringkasan ride menampilkan jumlah pengingat yang dikonfirmasi (opsional).
- Tidak memakai AlarmManager; pengingat dihitung di pipeline perekaman (BAT-05).

---

## 3. Mode baterai kritis otomatis (BM)

Tujuan utama: **ride tidak pernah hilang karena HP mati**.

| Level baterai HP | Mode | Tindakan |
|---|---|---|
| ≤ 20% (setting) | **Hemat** | Banner + getar sekali. Mode layar dipaksa "Redup otomatis" (jika sebelumnya "Selalu nyala"). Peta beralih ke mode breadcrumb. Pengumuman di notifikasi |
| ≤ 10% | **Kritis** | Layar dipaksa mode "Mati" (data di notifikasi). GPS tetap 1 Hz saat bergerak (kualitas rekaman diutamakan), 5 dtk saat jeda. Barometer & sensor non-esensial dimatikan |
| ≤ 5% | **Darurat** | Checkpoint penuh ke DB + **buat file FIT sementara** dari data sejauh ini, sehingga bila HP mati, ride tetap bisa dipulihkan/diekspor. Rekaman tetap berjalan |
| Sedang mengisi daya | — | Mode kembali ke pilihan pengguna |

- Level dibaca dari `BatteryManager` (sticky broadcast `ACTION_BATTERY_CHANGED` dibaca saat tick, bukan receiver permanen) maksimal tiap 30 detik.
- Pengguna dapat menonaktifkan mode Hemat (bukan Kritis/Darurat checkpoint).
- Setiap perubahan mode dicatat sebagai event.

### 3.1 Ride panjang (jeda GPS adaptif, Fase 28)
- Setting **"Ride panjang"**: Mati (default) / 6 / 10 / 16 / 24 jam, yaitu perkiraan lama ride.
- Laju baterai diukur dari ride yang sedang berjalan, minimal 20 menit. Daya tahan = (persen − 10) ÷ laju; dibandingkan
  dengan sisa waktu ride (minimal 1 jam).
- Daya tahan kurang dari sisa waktu → jeda GPS naik satu tingkat (1 → 3 → 5 detik; paling lama 3 detik bila mengikuti
  rute). Lebih dari 1,3× sisa waktu → turun satu tingkat. HP diisi → langsung 1 detik. Jeda ride ≥ 5 menit tidak ikut
  diukur.
- Rekaman tetap satu titik per detik: posisi dan jarak di antara dua fix dibagi rata sebelum disimpan. Kecepatan maksimum
  dari satu fix harus didukung jarak yang ditempuh sejak fix sebelumnya.
- Perubahan diumumkan 15 detik di layar ride, jedanya tetap terlihat di bar status, dan dicatat sebagai event. Berlaku
  juga di mode Kritis; tanpa setting ini GPS tetap 1 Hz di semua mode.
- Akibatnya jejak di tikungan lebih kasar, waktu segmen bisa meleset beberapa detik, dan segmen live yang dilewati di atas
  ±36 km/jam pada jeda 5 detik bisa tidak muncul; disebutkan di setting. Geseran pendek di antrean (berhenti di dua fix
  berurutan, kurang dari 3× akurasi) tidak dihitung sebagai jarak.

---

## 4. Profil aktivitas (PR-F)

Profil bawaan: **Road**, **Gravel**, **MTB**, **Indoor**, **Commute**, **Sepeda lipat** (skema v10, D-102). Pengguna bisa mengubah dan menduplikasi profil.

Setiap profil menyimpan: halaman data (konfigurasi `05-DATA-MODEL.md` §2), setting auto-pause (§1), pengingat (§2), auto-lap, mode layar default, permukaan (Crr) & posisi (CdA) untuk estimated power, sensor yang dipakai, dan `sport/sub_sport` FIT.

| Profil | Khusus |
|---|---|
| Road | Default; Crr road |
| Gravel | Crr gravel; ambang auto-pause sama |
| MTB | Crr lebih tinggi; halaman data menonjolkan elevasi & HR |
| Indoor | **GPS mati**; speed & jarak dari sensor roda; auto-pause dari sensor roda; FIT tanpa posisi, sub_sport indoor |
| Commute | Halaman data sederhana (speed, jarak, jam); bisa ditandai commute saat upload Strava (Fase 5) |
| Sepeda lipat | Posisi tegak, permukaan jalan, halaman data umum; sepeda baru berjenis ini mulai dengan roda 20x1.75 (1.515 mm); daftar roda memuat 16"/20" (305, 349, 406, 451). FIT sub_sport generic (D-102) |

- Profil dipilih di **Pre-ride check**; profil terakhir menjadi default.
- Nilai enum FIT `sport`/`sub_sport` diverifikasi agent terhadap FIT SDK Profile.

---

## 5. Deteksi insiden/jatuh + SMS darurat (INC)

> **Penting:** fitur ini membantu, tetapi **tidak menjamin** deteksi semua kecelakaan, dan bisa memberi alarm palsu. Disampaikan dengan jelas di layar setup. Bergantung pada sinyal seluler & pulsa SMS.

### 5.1 Setup
- Layar **Keselamatan**: aktif/nonaktif (default nonaktif sampai kontak diisi), 1–3 **kontak darurat** (dipilih lewat contact picker sistem `ACTION_PICK`, tanpa izin `READ_CONTACTS`, atau diketik manual), nama pengendara untuk isi SMS.
- Tombol **"Kirim SMS uji"** ke kontak (pesan berlabel UJI) agar pengguna yakin berfungsi.
- Izin `SEND_SMS` diminta hanya saat fitur diaktifkan, dengan penjelasan.

### 5.2 Algoritma deteksi (dijalankan hanya saat recording)
```
Prasyarat: kecepatan sebelum kejadian ≥ 8 km/h (rata-rata 5 dtk terakhir)
1. Impact: magnitudo akselerasi |a| ≥ 3.5 g (≈ 34 m/s²) pada sampel akselerometer
2. Konfirmasi diam: dalam 15 dtk setelah impact,
      kecepatan GPS/roda < 2 km/h  DAN
      variansi |a| rendah (HP relatif diam, tidak sedang dikayuh)
3. Bila 1 & 2 terpenuhi → status INCIDENT_SUSPECTED
```
- Akselerometer `TYPE_ACCELEROMETER` dengan laju sedang (≈ 50 Hz, `SENSOR_DELAY_GAME`); buffer berbatas (ring buffer ~5 detik, MEM-05).
- Semua ambang adalah konstanta yang dapat dikonfigurasi dan **harus dikalibrasi lewat uji** (lubang jalan, polisi tidur, HP jatuh dari holder saat berhenti, rem mendadak).

### 5.3 Alur setelah terdeteksi
1. **Layar hitung mundur 30 detik** layar penuh (menyalakan layar, alarm keras + getar terus): "Apakah kamu baik-baik saja?" dengan tombol besar **"SAYA BAIK-BAIK SAJA"** (batalkan) dan **"KIRIM SEKARANG"**.
2. Tidak dibatalkan → kirim SMS ke semua kontak:
   `RideComp: [Nama] mungkin mengalami kecelakaan saat bersepeda pada [jam]. Lokasi terakhir: https://maps.google.com/?q=<lat>,<lon> (akurasi ±X m). Pesan otomatis.`
3. Kirim **update lokasi** sekali lagi setelah 5 menit bila posisi berubah atau belum ada pembatalan; **maksimum 3 SMS per insiden** per kontak.
4. Pengguna dapat menekan **"Saya aman"** setelahnya → SMS "Saya aman" ke kontak yang sama.
5. **Tombol SOS manual:** tekan lama 3 detik pada tombol di layar pause → langsung ke langkah 1 (hitung mundur 5 detik).
6. Rekaman ride tetap berjalan; semua kejadian dicatat sebagai event (`incident_detected`, `incident_cancelled`, `sos_sent`, `sms_failed`).
- Gagal kirim (tanpa sinyal/pulsa) → coba ulang tiap 60 detik maks 5x, tampilkan status di layar.
- Catatan distribusi: izin SMS dibatasi kebijakan Google Play. Untuk APK sideload tidak masalah; bila kelak masuk Play Store, alur ini perlu ditinjau ulang (ajukan pilihan saat itu).

---

## 6. Info tanjakan otomatis (CL, ala ClimbPro)

Hanya untuk ride dengan **rute GPX yang memiliki elevasi** (jika tidak ada elevasi: fitur disembunyikan + info di detail rute).

### 6.1 Deteksi tanjakan (saat import rute, disimpan di DB)
```
1. Resample elevasi rute tiap 20 m, smoothing moving average 100 m
2. Kandidat = bagian menanjak kontinu; gabungkan bila dipisah turunan
   < 10 m elevasi atau < 200 m jarak
3. Tanjakan valid bila: panjang ≥ 500 m DAN gain ≥ 20 m DAN grade rata-rata ≥ 3%
4. Simpan: urutan, jarak mulai/akhir, panjang, gain, grade rata-rata & maks,
   profil grade per 100 m
```
(Ambang default ini milik RideComp, bukan klaim kesamaan dengan algoritma Garmin.)

### 6.2 Saat ride
- **Daftar tanjakan** di detail rute & halaman tanjakan: "Tanjakan 2 dari 4 · 2,1 km · 6,3% · ↑ 132 m".
- **Peringatan 500 m sebelum tanjakan:** banner "Tanjakan dimulai 500 m lagi · 2,1 km · 6%".
- **Halaman tanjakan** (menggantikan halaman tanjakan biasa saat berada di tanjakan): sisa jarak, sisa gain, grade saat ini, grade rata-rata sisa, profil tanjakan berwarna per pita grade dengan posisi saat ini.
- Pita grade: 0–3%, 3–6%, 6–9%, 9–12%, >12%. Warna dibedakan juga oleh **kecerahan** (tidak hanya hue) dan angka grade ditulis pada profil (aksesibilitas).
- Di luar tanjakan: tampil "Tanjakan berikutnya: 3,4 km lagi".

---

## 7. Peringatan belokan (TW)

Turn-by-turn ringan **tanpa routing engine**: belokan dihitung dari geometri rute GPX saat import.

### 7.1 Deteksi (saat import)
```
Untuk setiap titik rute (setelah simplifikasi & resample 10 m):
  bearingMasuk  = arah dari titik 30 m sebelumnya ke titik ini
  bearingKeluar = arah dari titik ini ke titik 30 m sesudahnya
  sudut = selisih bertanda (−180..180)
|sudut| ≥ 45°  → belok (kiri/kanan)
|sudut| ≥ 100° → belok tajam
|sudut| ≥ 150° → putar balik
Gabungkan belokan dalam 30 m; abaikan belokan di 50 m pertama/terakhir rute.
```
- Waypoint/cue dari GPX (mis. `<wpt>` dengan nama/sym belokan) dipakai bila ada dan lebih diutamakan.
- Disimpan sebagai `route_turns`.

### 7.2 Saat ride
- Peringatan pada jarak **≈ 150 m** dan **≈ 30 m** sebelum belokan (disesuaikan kecepatan: lebih awal bila > 30 km/h).
- Banner atas: panah besar + teks "Belok kiri tajam · 150 m" + getar (pola beda untuk kiri/kanan opsional).
- Field data baru: **"Belokan berikutnya"** (arah + jarak).
- Peringatan belokan tidak menyebut nama jalan (butuh routing). Nama jalan bisa dibaca di peta ride, sesuai "Detail peta" (T27.7):

  | Detail peta | Nama yang tampil |
  |---|---|
  | Nama daerah | Kota, kecamatan, desa |
  | Ringan | Ditambah jalan besar, jalan kecil saat peta diperbesar, bengkel (sepeda, motor, mobil), tambal ban, minimarket, SPBU, tempat ibadah, rumah sakit |
  | Sedang | Ditambah semua nama jalan, warung, kafe, sekolah, hotel, bank, taman |
  | Lengkap | Ditambah toko lain, kantor, jasa |

  Aturan lengkap: [rancangan T27.7](../phase/phase27-advanced-maps/T27.7-nama-tempat-peta/DESIGN.md).
- Saat keluar jalur, peringatan belokan dihentikan sampai kembali ke rute (off-route tetap prioritas).

---

## 8. Personal record & best efforts (BE)

Dihitung **setelah ride disimpan** (di background coroutine, bukan saat ride), dari `track_points`.

| Jenis | Durasi/jarak |
|---|---|
| Jarak tercepat | 1 km, 5 km, 10 km, 20 km, 40 km, 100 km (yang tercapai) |
| Kecepatan terbaik per durasi (T11.8) | 30 dtk, 1 mnt, 3 mnt, 5 mnt, 20 mnt (jarak ÷ waktu bergerak) |
| Power terbaik (power meter saja) | 5 dtk, 30 dtk (T11.8), 1 mnt, 3 mnt (T11.8), 5 mnt, 20 mnt, 60 mnt |
| Lainnya | Ride terjauh, tanjakan total terbanyak, kecepatan rata-rata tertinggi (min. 20 km) |

- Algoritma jendela geser (two-pointer) atas jarak kumulatif / waktu bergerak; **pause tidak dihitung** dalam jendela waktu.
- Jarak yang ditempuh tanpa sinyal GPS masuk sekaligus saat sinyal kembali. Untuk rekor, jarak itu dibagi rata ke detik-detik yang hilang (T38.3d). Kalau rekaman bolong lebih dari 5 detik (jeda, atau HP tidak mencatat), waktu bergeraknya = jarak di bolongan itu ÷ kecepatan rata-rata ride, minimal 1 detik dan paling lama sepanjang bolongnya. Jadi istirahat tidak menambah waktu, dan bolongan tidak pernah membuat rekor.
- Aturan rekor berubah = versi analisis naik, lalu rekor semua ride dihitung ulang sekali saat app dibuka, dari ride terlama (D-125, D-359).
- Hasil disimpan di `best_efforts`; PR baru ditandai dan muncul di ringkasan ride ("PR baru: 10 km tercepat 21:14").
- Layar **Rekor**: daftar PR per kategori dengan tanggal & tautan ke aktivitas, dipisah per profil aktivitas (Indoor tidak dicampur dengan outdoor).
- Estimated power **tidak** masuk PR power.

---

## 9. Segmen pribadi (SG)

Alternatif offline untuk Strava segments (segmen resmi Strava tidak tersedia untuk aplikasi kecil via API).

### 9.1 Membuat segmen
- Dari **detail aktivitas**: pilih titik mulai & akhir di grafik/peta → beri nama.
- Dari **tanjakan rute** (§6): tombol "Jadikan segmen".
- Dari **usaha terbaik** jarak/kecepatan di kartu Hasil (T11.8): "Simpan sebagai segmen" membuka editor pada jalur usaha itu, nama awal "Sprint 20 Nov" (tanggal ride). Power dan rekor seluruh ride tidak bisa (panjang jalur tidak disimpan / tanpa jendela).
- Panjang 200 m – 50 km. Disimpan sebagai polyline yang disederhanakan.

### 9.2 Pencocokan (setelah ride disimpan)
```
1. Cari titik track yang lewat ≤ 25 m dari START segmen, lalu ≤ 25 m dari END (searah)
2. Validasi jalur: ≥ 90% titik segmen berjarak ≤ 30 m dari track di antara keduanya
3. Arah harus sama (arah sebaliknya bukan effort)
4. Effort = waktu dari START ke END (interpolasi), + avg speed/HR/power
```
- Effort tersimpan di `segment_efforts`; PR per segmen ditandai.
- Layar **Segmen**: daftar segmen, PR, 5 effort terbaik, tren.

### 9.3 Live segment (saat ride)
- Saat mendekati START segmen (≤ 50 m) di arah benar: banner "Segmen: Tanjakan Kampung · mulai".
- Selama segmen: halaman/field **"Segmen"**: waktu berjalan, jarak tersisa, **selisih vs PR** (+/− detik, dibanding waktu rekor di titik yang sama menurut laju rekor yang sebenarnya, waktu berhenti ikut dihitung; bila rekamannya tidak terbaca, laju rekor dianggap rata — D-233).
- Selesai: banner hasil "1:42 · PR baru!" atau "+0:08 dari PR".
- Hanya mengecek segmen di sekitar posisi (indeks spasial/bounding box sederhana) agar ringan.

---

## 10. Beban latihan & kebugaran (TL)

> Semua nilai adalah **estimasi untuk tren latihan**, bukan nilai medis. Disampaikan dengan label yang jelas.

### 10.1 Beban per ride (pilih otomatis sesuai data tersedia)
1. **Power meter + FTP:** Training load ala TSS:
   `IF = NP / FTP` · `load = (durasi_detik × NP × IF) / (FTP × 3600) × 100`
2. **HR (tanpa power):** TRIMP (Banister):
   `HRr = (HRavg − HRrest) / (HRmax − HRrest)` ·
   pria: `load = menit × HRr × 0.64 × e^(1.92 × HRr)` · wanita: `0.86 × e^(1.67 × HRr)`
   (bila jenis kelamin tidak diisi: pakai rata-rata kedua koefisien, ditandai).
   Lebih akurat bila dihitung per menit lalu dijumlahkan.
3. Tanpa HR & power: beban tidak dihitung (tidak memakai estimated power untuk beban).
- **Sensor hanya ada di sebagian ride (D-366):** kalau datanya ada di minimal separuh waktu bergerak, sisanya diisi rata-rata ride itu. Kurang dari itu, hanya waktu yang ada datanya yang dihitung. Power didahulukan kalau datanya cukup, lalu HR, lalu yang datanya paling banyak.
- Metode dicatat (`load_method`) agar tren tidak mencampur metode secara diam-diam; UI menampilkan metode.

### 10.2 Tren harian
```
loadHarian = jumlah beban ride pada hari itu (0 bila tidak ride)
Fitness  (CTL) = CTL_kemarin + (loadHarian − CTL_kemarin) / 42
Kelelahan(ATL) = ATL_kemarin + (loadHarian − ATL_kemarin) / 7
Form     (TSB) = CTL_kemarin − ATL_kemarin
```
- Layar **Latihan**: grafik Fitness/Kelelahan/Form 6–12 minggu (Canvas, downsampled), ringkasan minggu ini (jarak, waktu, beban, jumlah ride), distribusi waktu per zona HR/power minggu ini.
- Dihitung ulang secara inkremental saat ride disimpan/dihapus.

### 10.3 Profil aktivitas
Lihat §4; beban dari semua profil digabung (Indoor ikut dihitung).

### 10.4 Coach: objektif, rencana harian & pengingat (Fase 16)
Satu **objektif latihan** aktif per profil aktivitas (`training_goals`, §1 05-DATA-MODEL): **bangun ketahanan**, **naikin performa**, **turun berat badan/bakar kalori**, atau **persiapan event** (dengan tanggal target). Mengganti objektif menimpa baris (tanpa riwayat).

Selama profil punya objektif aktif, **`GenerateDailyPlanUseCase`** menghasilkan rencana hari ini & besok (preview) — jenis hari (`rest|easy|tempo|interval`) + durasi target + alasan (`PlanReason`) — dari CTL/ATL/TSB (§10.1–10.2) + rata-rata durasi histori 4 minggu + objektif, disimpan ke `daily_plans`. Rencana besok memakai Form setelah ride hari ini (CTL − ATL hari ini). Dipicu ulang dari trigger recompute training load yang sudah ada (ride disimpan/dihapus), **bukan** proses terjadwal baru (BAT-05).

**`ReviewTrainingDayUseCase`** membandingkan rencana vs ride aktual tercatat pada tanggal yang sama (on-demand, tanpa tabel baru): status kepatuhan `ON_TARGET|LIGHTER|HEAVIER` + `ReviewInsight` (kunci alasan satu-kalimat). Layar **Latihan** (BottomNav, menggantikan #20 lama) menampilkan kartu Hari ini/Besok/Review + pengaturan objektif, plus grafik Fitness/Kelelahan/Form & rekor (pindahan dari Riwayat). Home menampilkan kartu ringkas "Latihan hari ini" (atau ajakan atur objektif bila belum ada).

**Pengingat harian** (opt-in, default mati): toggle + jam di layar Latihan, tersimpan di `settings` (`training.reminder_enabled`, `training.reminder_hour`, `training.reminder_minute`). Saat ON, alarm lokal (`AlarmManager.setAndAllowWhileIdle`, D-165) dijadwalkan sekali sehari via `AlarmManagerTrainingReminderScheduler`; saat berbunyi (`TrainingReminderReceiver`), notifikasi menampilkan ringkasan rencana hari itu lalu menjadwalkan ulang untuk esok. Murni lokal (tanpa push/server, tanpa WorkManager/dependency baru). Lihat tabel resource §1 09-RELIABILITY-RULES. Setelah HP di-restart, `BootReceiver` memasangnya lagi (T39.12).

---

## 11. Kartu share WA/IG (SC)

Diperbarui di Fase 34. Keputusan: `docs/reports/decisions/phase34-kartu-share.md` (D-296 sampai D-303).

- Dari ringkasan atau detail aktivitas: **Bagikan sebagai gambar** → galeri "Pilih gayamu" → halaman atur.
- Format: **Story 1080×1920** dan **Kotak 1080×1080**, PNG.
- **39 desain** dalam enam kategori: Event 3, Kartu 8, Kaca 4, Transparan 20 (4 baru dan 16 stiker lama), Foto 2, Peta 2. Desain yang datanya tidak ada di ride tidak muncul.
- **Event** (D-409 sampai D-412) ada di urutan pertama selama event berjalan dan tujuh hari sesudahnya, untuk ride yang dimulai di hari event. Kalau dua event berjalan, keduanya tampil. Latar, judul, warna, dan tagar datang dari file event (04-INTEGRATIONS §F). Desain "selesai" terkunci sampai tantangannya selesai.
- **Halaman atur:** tumpukan kartu yang bisa dilempar, tab Foto, Elemen, Teks, Warna, Kaca, Sudut, Data, Ukuran, dan Gayaku, serta Urungkan dan Ulangi (50 langkah per desain, satu geseran jari satu langkah).
- **Logo RideComp selalu tampil.** Posisinya boleh digeser, tidak boleh disembunyikan. Atribusi peta selalu tampil dan tidak bisa digeser.
- **Foto pengguna** lewat Photo Picker, tanpa izin baru. Tanpa foto, stiker berlatar transparan.
- **Gayaku:** paling banyak 20 gaya. Foto dan judul tidak ikut disimpan.
- **Privasi (wajib):** "Sembunyikan awal & akhir rute" (500 m pertama dan terakhir) aktif sejak awal. Tidak ada koordinat atau teks lokasi di gambar. Hanya kategori Peta yang memperlihatkan lokasi asli, dengan catatan di layar. Estimated power tidak pernah tampil.
- Pratinjau, gambar kecil, dan hasil memakai kode gambar yang sama, di luar thread utama (D-302). Kaca memakai buram buatan sendiri (D-301), jadi sama di semua versi Android.
- **Simpan:** Android 10 ke atas langsung ke galeri (`Pictures/RideComp`), Android 8 dan 9 lewat pemilih lokasi. **Bagikan:** share sheet lewat **FileProvider** (SEC-PLT-04), file di cache dihapus saat app dibuka berikutnya. Tanpa SDK media sosial.

---

## 12. Backup & restore data (BK) — Fase 2 (MVP)

**Alasan:** semua data hanya ada di HP. Tanpa backup, HP hilang/rusak/di-reset (atau keystore rilis hilang sehingga app harus di-uninstall) = seluruh riwayat, rekor, segmen, dan tren latihan hilang.

### 12.1 Isi file backup
Satu file `RideComp_backup_YYYYMMDD_HHMM.rcbackup` (arsip ZIP):
```
manifest.json   app_version, db_schema_version, created_at, jumlah aktivitas/rute/segmen,
                encrypted (bool), SHA-256 setiap entri
db/ridecomp.db  snapshot database yang konsisten (mis. `VACUUM INTO` atau checkpoint WAL lalu salin)
fit/*.fit       file FIT aktivitas (bisa dibuat ulang dari DB; tetap disertakan agar backup berguna di luar app)
routes/*.gpx    file GPX asli rute
```
**Tidak disertakan:** token/secret Strava, Client Secret, dan **kontak darurat** (data pribadi pihak ketiga; diisi ulang setelah restore, SEC-SMS-05). Peta offline tidak disertakan (bisa diunduh ulang; ukurannya besar).

### 12.2 Enkripsi
File backup berisi lokasi (alamat rumah tersirat) dan data HR, dan biasanya disimpan di Google Drive/WhatsApp. Maka:
- Opsi **"Lindungi dengan kata sandi"** (rekomendasi: aktif). Enkripsi standar terautentikasi (mis. AES-256-GCM, kunci diturunkan dari kata sandi dengan KDF yang kuat seperti PBKDF2/scrypt/Argon2 dengan salt acak). **Agent mengajukan pilihan library & parameter ke pemilik** dan tidak membuat algoritma kripto sendiri.
- Peringatan jelas: kata sandi lupa = backup tidak bisa dibuka.

### 12.3 Membuat backup
- Layar **Backup & restore** (Pengaturan). Tombol **"Buat backup"** → pilih lokasi via Storage Access Framework (`ACTION_CREATE_DOCUMENT`) atau **share sheet** (Drive, WhatsApp "Pesan untuk diri sendiri", dll.).
- Proses di `Dispatchers.IO`, ditulis secara **streaming** (tidak memuat seluruh DB/FIT ke memori), dengan progres. Tidak boleh saat ride sedang direkam.
- Tetap berjalan kalau halamannya ditinggal. Halaman yang dibuka lagi menunjukkan backup yang masih berjalan atau hasilnya (T10.24, D-438).
- Ride dimulai → backup berhenti. File yang tidak selesai dihapus, atau pengguna diminta menghapusnya kalau lokasinya menolak. File yang belum disentuh dan sudah ada isinya tidak dihapus.
- Ruang kosong dicek sebelum mulai: 2 kali ukuran database ditambah 20 MB (D-440).
- Batas: app yang dimatikan di tengah backup bisa meninggalkan file rusak. Tidak ada foreground service.
- Mencatat tanggal backup terakhir, hanya untuk backup yang selesai.

### 12.4 Pengingat backup (tanpa kerja background)
Saat app dibuka (bukan lewat AlarmManager/WorkManager, BAT-05): jika backup terakhir > 30 hari **dan** ada ≥ 5 aktivitas baru sejak itu → kartu di Home "Backup terakhir 34 hari lalu · Buat sekarang". Bisa ditutup; muncul lagi 7 hari kemudian.

### 12.5 Restore
1. Pilih file (`ACTION_OPEN_DOCUMENT`) → baca `manifest.json` → tampilkan ringkasan (tanggal, jumlah aktivitas, versi). Minta kata sandi bila terenkripsi.
2. Validasi: checksum setiap entri; `db_schema_version` ≤ versi app (lebih lama → dimigrasi dengan migrasi Room yang sama; lebih baru → tolak dengan pesan "Perbarui RideComp dulu").
3. **Mode: ganti semua data** (merge tidak didukung di MVP). Konfirmasi 2 langkah. Sebelum mengganti, app otomatis membuat **backup darurat lokal** dari data saat ini (agar restore yang salah bisa dibatalkan).
4. Restore ke folder sementara → validasi DB (buka & cek integritas) → baru tukar dengan data aktif secara atomik. Gagal di langkah mana pun → data lama utuh.
5. Setelah restore: profil, sensor tersimpan, rute, segmen, rekor, tren pulih; app memberi tahu bahwa **kontak darurat** perlu diisi ulang.
- Tidak bisa restore saat ride sedang direkam.

### 12.7 Backup otomatis ke Google Drive (Fase 30)
Rancangan lengkap: [../phase/phase30-gdrive-backup/DESIGN.md](../phase/phase30-gdrive-backup/DESIGN.md). Isi dan enkripsi sama dengan §12.1 dan §12.2, kata sandi wajib. Berjalan saat app terbuka dan tidak sedang ride, bawaan hanya lewat Wi-Fi. Saat terhubung, pengingat §12.4 diganti kartu "belum di-backup" setelah 7 hari dan satu kali cek kata sandi setelah 30 hari.

### 12.6 Keamanan arsip (wajib)
- Cegah **zip-slip**: setiap nama entri divalidasi; hanya path yang diharapkan (`manifest.json`, `db/…`, `fit/…`, `routes/…`) dan tanpa `..`/path absolut.
- Batas ukuran total & per entri (cegah zip bomb); jumlah entri maksimum.
- File dari luar diperlakukan sebagai input tidak tepercaya (SEC-IN-*).
