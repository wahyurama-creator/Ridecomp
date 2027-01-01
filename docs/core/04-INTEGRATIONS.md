# 04 — Integrations Specification

Dokumen ini mencakup sensor BLE, format file FIT & GPX, peta, dan Strava.

---

## A. Sensor Bluetooth Low Energy (BLE)

Semua UUID adalah UUID 16-bit standar Bluetooth SIG (base `0000xxxx-0000-1000-8000-00805f9b34fb`). Semua angka multi-byte **little-endian**.

### A.1 Heart Rate Service — `0x180D`

**Karakteristik:** Heart Rate Measurement `0x2A37` (Notify)

| Byte | Field | Keterangan |
|---|---|---|
| 0 | Flags | bit0: 0 = HR uint8, 1 = HR uint16; bit1–2: sensor contact; bit3: Energy Expended ada; bit4: RR-Interval ada |
| 1 (atau 1–2) | Heart rate | bpm |
| berikut | Energy expended (uint16) | jika bit3 |
| berikut | RR-Interval (uint16, satuan 1/1024 dtk), bisa beberapa | jika bit4 |

Validasi: abaikan nilai < 30 atau > 240 bpm.

Kontak kulit: bit2 = sensor bisa melapor, bit1 = sedang menempel. Nilai saat "tidak menempel" dibuang, tetapi baru setelah sensor itu pernah melapor menempel. Sensor murah yang tandanya selalu salah tetap bisa dipakai (T38.3, D-360).

### A.2 Cycling Speed and Cadence Service — `0x1816`

**Karakteristik:** CSC Measurement `0x2A5B` (Notify). Juga CSC Feature `0x2A5C` (Read).

| Field | Tipe | Ada jika |
|---|---|---|
| Flags | uint8 | — bit0: Wheel Revolution Data; bit1: Crank Revolution Data |
| Cumulative Wheel Revolutions | uint32 | bit0 |
| Last Wheel Event Time | uint16, satuan 1/1024 dtk | bit0 |
| Cumulative Crank Revolutions | uint16 | bit1 |
| Last Crank Event Time | uint16, satuan 1/1024 dtk | bit1 |

**Perhitungan (pseudo):**
```
dRev  = (rev  - prevRev)  mod 2^N      // N=32 roda, 16 crank (tangani rollover)
dTime = (time - prevTime) mod 65536    // dalam 1/1024 dtk
if dTime == 0: tidak ada event baru → jika > 3 dtk tanpa event baru, nilai = 0
cadence_rpm = dRev / (dTime / 1024) * 60
speed_mps   = dRev * wheelCircumference_m / (dTime / 1024)
```
- Sensor magnet-less sering hanya mengirim salah satu (speed **atau** cadence); deteksi lewat flags.
- Lonjakan tidak masuk akal (cadence > 200 rpm, speed > 120 km/h) tidak punya nilai, begitu juga putaran pertama setelah berhenti lebih lama dari satu putaran jam sensor (64 detik). Hitungan mulai lagi dari paket itu. Kecepatan jatuh ke GPS selama tidak ada nilai (T38.3).
- Jarak dari sensor roda dihitung dari jumlah putaran, jadi paket yang hilang tidak menghilangkan jarak (`05-DATA-MODEL.md` §3.1, T38.5).

### A.3 Cycling Power Service — `0x1818`

**Karakteristik:** Cycling Power Measurement `0x2A63` (Notify). Juga Cycling Power Feature `0x2A65` (Read).

| Field | Tipe | Ada jika (flags uint16) |
|---|---|---|
| Flags | uint16 | — |
| Instantaneous Power | sint16, watt | selalu |
| Pedal Power Balance | uint8, satuan 1/2 % | bit0 |
| Accumulated Torque | uint16, 1/32 Nm | bit2 |
| Cumulative Wheel Revs + Last Wheel Event Time | uint32 + uint16 (**1/2048 dtk**) | bit4 |
| Cumulative Crank Revs + Last Crank Event Time | uint16 + uint16 (1/1024 dtk) | bit5 |
| Extreme Force Magnitudes | sint16 + sint16 | bit6 |
| Extreme Torque Magnitudes | sint16 + sint16 | bit7 |
| Extreme Angles | 3 byte | bit8 |
| Top Dead Spot Angle | uint16 | bit9 |
| Bottom Dead Spot Angle | uint16 | bit10 |
| Accumulated Energy | uint16, kJ | bit11 |

- Parser harus melewati field opsional sesuai urutan di atas untuk sampai ke data crank.
- Cadence dari power meter dihitung dari crank data (bit5) dengan rumus seperti A.2.
- Bila power meter dan CSC sama-sama memberi cadence, prioritaskan sesuai pengaturan (default: power meter).
- Watt sedikit di bawah 0 (pedal terdorong mundur) menjadi 0 W dan data crank tetap dipakai. Di luar ±3.000 W seluruh paket dibuang. Aturan watt yang sama untuk trainer FTMS (T38.3).
- **Kalibrasi nol (T38.6, D-372):** Cycling Power Control Point `0x2A66` (tulis, jawabannya indication). Perintah `0x0C` tanpa isi. Jawaban `0x20 0x0C <hasil> <sint16>`: hasil 1 = selesai, dengan angka nol dari alat (`0xFFFF` = tidak diberitahukan); 1 dengan satu byte saja, atau 4 = engkol bergerak atau posisinya salah; 2 dan 3 = alat tidak mengenal perintah ini. Tanpa `0x2A66` = tidak didukung. Paling lama 30 detik seluruhnya, lalu sambungan ditutup. Tidak bisa dipakai saat merekam. Trainer FTMS punya cara sendiri dan tidak ikut.
- Pedal balance (bit1 = referensi kiri/kanan) disimpan bila ada (opsional untuk ditampilkan).

### A.4 Battery Service — `0x180F`
Battery Level `0x2A19` (Read/Notify), uint8 0–100%. Baca saat connect dan tiap 10 menit. Peringatan bila < 15%.

### A.5 Perilaku koneksi
- Scan dengan filter service UUID (`0x180D`, `0x1816`, `0x1818`), timeout 15 detik.
- Simpan `remoteId` sensor yang dipairing; auto-connect di pre-ride.
- Satu perangkat bisa menyediakan beberapa service (mis. power meter + CSC); daftarkan semua yang relevan.
- Setiap nilai membawa alamat perangkatnya. Penghitung putaran, status sambungan, dan baterai disimpan per perangkat (T38.3). Kalau dua perangkat memberi nilai yang sama, yang pertama terdengar dipakai dan yang lain menggantikan selama yang pertama diam. Satu perangkat putus sudah cukup untuk memunculkan peringatan.
- Sebelum disimpan, sensor disambungkan sebentar supaya pesepeda melihat angkanya (T38.3f). Paling lama 20 detik untuk tersambung dan 60 detik seluruhnya, lalu dilepas. Selama itu RideComp hanya mendengar: beban smart trainer tidak diubah, karena bisa jadi milik orang lain. Jam GloryFit tetap harus diminta mulai mengukur (§A.5a).
- Daftar hasil scan memuat paling banyak 20 perangkat. Kalau penuh, perangkat yang lebih kuat menggantikan yang paling lemah.
- Tidak ada ANT+.

### A.5a Jam tangan tanpa standar — Aolon GTR 3 / GloryFit (T12.5a, eksperimental)
Hasil pengamatan lalu lintas BLE jam tangan milik pemilik (HCI snoop log + uji nRF Connect, 2026-11-21, D-135). Clean-room: hanya dari rekaman perangkat sendiri, tanpa kode pihak ketiga. Bisa berubah dengan pembaruan firmware/aplikasi.

| Item | Nilai |
|---|---|
| Iklan | Nama `Aolon GTR3(ID-XXXX)`, tanpa UUID layanan standar |
| Layanan | `0x55FF` (perintah), juga `0x56FF` & `0xFF12` (tidak dipakai) |
| Karakteristik | `0x33F1` READ/WRITE (perintah, write dengan respons) · `0x33F2` NOTIFY (jawaban & data) |
| Keamanan | Tanpa bonding, tanpa kunci/akun; perintah pembuka aplikasi bawaan **tidak** diperlukan |
| Mulai olahraga | `FD 11 02 01` → dibalas gema `FD 11 02 01` lalu `E5 11` |
| Detak jantung | Notifikasi `FD 02 <bpm> 00×11` (14 byte); `bpm` uint8. Nilai pertama `0` (pemanasan sensor, ±15 dtk) → dibuang |
| Frekuensi | **Hanya saat nilai berubah**: median 2,7–4,2 dtk, terlama 19,8 dtk saat HR stabil |
| Penghitung waktu (aplikasi bawaan, tiap 1 dtk) | `FD 44 02 01 <jam> <menit> <detik> 00×6` (13 byte); tidak wajib (aliran HR tetap jalan 4 menit tanpanya) |
| Berhenti | `FD 00 02 01` → `E5 00 00 <bpm rata-rata>` dan rekaman `F7 03 …` |
| Lain | Hanya satu koneksi: aplikasi bawaan (GloryFit) harus terputus. Uji 7,5 menit berakhir dengan **Connection Timeout (0x08)** 5 dtk setelah paket HR terakhir |

Konsekuensi untuk RideComp (T12.5b): nilai HR terakhir ditahan dan dikirim ulang tiap detik selama paket terakhir masih baru (karena sampel dianggap usang setelah 3 dtk); penghitung waktu dikirim tiap detik seperti aplikasi bawaan; sambung ulang mengirim `FD 11` lagi; `FD 00` saat ride selesai.

### A.6 Unit test wajib
Siapkan byte array contoh untuk: HR uint8, HR uint16 + RR; CSC wheel-only, crank-only, keduanya; rollover uint16 crank time & uint32 wheel revs; CP power-only, CP dengan pedal balance + crank data, CP dengan wheel (1/2048) + crank.

---

## B. Format file FIT (export utama)

FIT (Flexible and Interoperable Data Transfer) adalah format biner dari Garmin, diterima Strava. Gunakan FIT SDK Profile sebagai acuan; Garmin FIT SDK (Java) di balik interface `FitWriter`, atau encoder Kotlin murni di `:core` (pilihan diajukan ke pemilik proyek; lihat `03-ARCHITECTURE.md` §1).

### B.1 Urutan pesan dalam file Activity
```
file_id        (type = activity, manufacturer = development(255), product, time_created, serial_number)
device_info    (opsional; info app & sensor)
event          (timer, start)
record ×N      (1 per detik)
event          (timer, stop_all) / (timer, start)   ← tiap pause/resume
lap ×M
session        (sport = cycling)
activity       (num_sessions = 1, total_timer_time, timestamp, local_timestamp)
```

### B.2 Field `record`
| Field | Satuan FIT | Konversi |
|---|---|---|
| timestamp | detik sejak FIT epoch (1989-12-31T00:00:00Z) | `unix_seconds - 631065600` |
| position_lat / position_long | semicircles (sint32) | `deg * (2^31 / 180)` |
| enhanced_altitude | meter | — |
| distance | meter (kumulatif) | — |
| enhanced_speed | m/s | — |
| heart_rate | bpm | null jika tidak ada |
| cadence | rpm | null jika tidak ada |
| power | watt | **hanya dari power meter sungguhan** |
| temperature | °C | jika tersedia |

Field tanpa nilai → ditulis sebagai "invalid" (tidak ditulis 0).

### B.3 Aturan penting
- **Estimated power TIDAK ditulis ke field `power`.** Strava menganggap field ini data power meter sungguhan dan menghitung estimasinya sendiri bila field kosong.
- `session` dan `lap` berisi total & rata-rata (total_timer_time = waktu bergerak, total_elapsed_time = waktu total, total_distance, total_ascent, avg/max speed/HR/cadence/power, normalized_power bila ada power meter).
- Periksa CRC header & file.
- Validasi: file hasil export harus terbaca oleh FIT SDK `FitCSVTool` atau parser FIT lain (lihat `07-TEST-PLAN.md`).

### B.4 Penamaan file
`RideComp_YYYYMMDD_HHMM.fit` (waktu lokal mulai ride). Disimpan di direktori app; export via share sheet atau "Simpan ke Download" (Storage Access Framework).

---

## C. GPX

### C.1 Import rute
- Dukung `<trk>/<trkseg>/<trkpt>` dan `<rte>/<rtept>`; gabungkan semua segmen.
- Ambil `ele` bila ada. Waypoint `<wpt>` disimpan sebagai titik penanda (opsional ditampilkan).
- Sederhanakan titik (Douglas-Peucker, toleransi ~5 m) untuk tampilan peta; simpan versi asli untuk perhitungan jarak.
- Batas: ukuran file ≤ 20 MB dan ≤ 50.000 titik. Rute buatan sendiri dibatasi di bawah itu, jadi GPX yang dibagikan selalu bisa di-import lagi. Parser **wajib** menonaktifkan DOCTYPE/entity eksternal dan memvalidasi nilai (lihat `11-SECURITY-RULES.md` SEC-IN-01..04).
- Sumber GPX: export rute dari Strava/Komoot/RideWithGPS di situs mereka, atau share dari teman.

### C.2 Export GPX aktivitas
Sebagai alternatif FIT: track dengan `time`, `ele`, dan extension Garmin TrackPointExtension (hr, cad). Power di GPX tidak standar, jadi FIT tetap format utama.

### C.3 Logika mengikuti rute (Fase 3)
- Cari segmen rute terdekat dari posisi saat ini (cari di jendela sekitar indeks terakhir untuk efisiensi; pencarian global hanya saat tersesat).
- **Off-route:** jarak ke rute > 50 m selama ≥ 10 detik → peringatan (getar + suara + banner merah). **Back on route:** < 30 m selama 5 detik → notifikasi kembali.
- Jarak tersisa = panjang rute − jarak sepanjang rute pada titik proyeksi.
- Rute berputar/bersilangan: utamakan kandidat segmen yang indeksnya maju dari posisi terakhir.

---

## D. Peta

- Rendering: MapLibre (vector tiles, data OpenStreetMap).
- **Kewajiban lisensi:** tampilkan atribusi "© OpenStreetMap contributors" (dan penyedia tile) di peta.
- **Jangan** mengunduh massal dari `tile.openstreetmap.org`; kebijakan penggunaannya melarang hal itu.
- Sumber tile untuk offline. Agent harus menyajikan pilihan ini ke pemilik proyek dan memverifikasi ketentuan terbaru penyedia sebelum implementasi:
  1. **File region lokal (disarankan untuk offline):** file vektor (mis. PMTiles/MBTiles) untuk wilayah tertentu (mis. Jawa Tengah) yang dibuat dari ekstrak OSM, lalu disalin ke HP atau diunduh sekali. Tanpa ketergantungan server saat ride.
  2. **Penyedia tile vektor gratis** yang secara eksplisit mengizinkan cache/offline (cek ToS-nya), memakai offline region manager MapLibre.
- Mode breadcrumb (tanpa tile) selalu tersedia sebagai cadangan.
- **Yang dipakai sekarang:** peta online dari OpenFreeMap (D-90) dengan cache MapLibre, dan peta offline berupa satu file PMTiles per provinsi (38 provinsi, T27.4) yang diunduh dari GitHub Releases proyek ini. Indeks file ada di dalam APK, isinya dicek dengan SHA-256.
- **Data ketinggian (T27.3):** file `.rcel` per provinsi dari Copernicus GLO-30 (D-247), juga dari GitHub Releases. Atribusinya wajib tampil persis seperti di `strings.xml` (`elevation_source`).
- **Tinggi permukaan laut (T38.3c):** EGM96 dari NGA dan NASA (domain publik), tiap setengah derajat, 260 KB di dalam APK. Dibuat dari paket GeographicLib dengan [make_geoid.py](../../scripts/geoid/make_geoid.py). Tidak wajib atribusi.
- **Nama tempat (T27.7):** file `places-<id>.pmtiles` per provinsi dari OpenStreetMap dan Overture Maps, juga dari GitHub Releases ([cara membuat](../../scripts/places/README.md)). Peta yang membuka file ini wajib menambah "Overture Maps Foundation" di atribusinya. Lisensi Overture (CDLA-Permissive-2.0, Apache-2.0, CC0) dan NOTICE Foursquare ada di halaman Lisensi.
- **Jalan untuk jalur balik dan buat rute** dibaca dari file PMTiles yang sama, tanpa internet dan tanpa routing server (D-261, D-266).

### D.2 Ramalan cuaca (Fase 26)
Open-Meteo (`api.open-meteo.com`, D-244), mati secara bawaan. Lokasi dibulatkan ke 0,01° sebelum dikirim. Atribusi CC BY 4.0 wajib tampil.

---

## E. Strava

### E.1 Jalur utama: upload manual (gratis, Fase 1)
1. Setelah ride disimpan, pengguna menekan **Export FIT** lalu menyimpan/membagikan file.
2. Di aplikasi ditampilkan panduan: buka situs web Strava → menu upload aktivitas → pilih file FIT → simpan.
3. Agent: cek alur upload terbaru di HP (browser mobile, mungkin perlu "Situs desktop") dan tulis panduan di layar bantuan sesuai hasil uji.

### E.2 Modul opsional: upload otomatis via Strava API (Fase 5)

**Prasyarat (kebijakan Strava sejak Juni 2026):** membuat aplikasi Strava API memerlukan **langganan Strava**. Aplikasi baru berada di mode *single-player* (hanya akun pemilik), dan cukup untuk pemakaian pribadi. Pengguna mendaftarkan app di halaman pengaturan API Strava, lalu memasukkan Client ID & Client Secret ke RideComp.

**Alur:**
1. OAuth 2.0 Authorization Code dengan scope `activity:write` (redirect ke custom scheme app; konfigurasi "Authorization Callback Domain" sesuai dokumentasi Strava).
2. Tukar code → access token + refresh token. Simpan terenkripsi (Android Keystore, lihat `03-ARCHITECTURE.md` §1). **Access token kedaluwarsa tiap 6 jam** → refresh otomatis sebelum request.
3. Upload: `POST /uploads` (multipart) dengan `file` (FIT), `data_type=fit`, `external_id` (unik, mis. UUID aktivitas), `name`, `description` opsional.
4. Polling status: `GET /uploads/{id}` hingga `activity_id` terisi atau `error` (interval 2–5 dtk, maks ~1 menit). Duplikat → tandai sebagai sudah ter-upload.
5. Antrian: jika offline, simpan di antrian dan coba lagi saat ada internet (manual retry dari riwayat).
6. Hormati header rate limit (`X-RateLimit-*`).
7. Ride yang dilanjutkan setelah terkirim (T37.4, D-342, D-352): API Strava tidak bisa mengganti isi aktivitas, dan izin `activity:write` tidak cukup untuk memeriksa apakah yang lama sudah dihapus. App menandai versi di Strava sebagai versi lama, tidak mengirim ulang sendiri, dan menunggu **Upload lagi**. Duplikat dari aktivitas yang sama berarti yang lama belum dihapus. Kiriman yang antre ditahan selama ride berjalan, lalu versi lengkapnya terkirim setelah disimpan.

**Perubahan yang sudah dijadwalkan Strava (wajib diikuti):**
- Token otorisasi dikirim lewat header `Authorization: Bearer <token>` (jangan lewat query string).
- Base URL baru `https://api-v3.strava.com` tersedia mulai 4 Januari 2027; migrasi wajib sebelum 1 Juni 2027. Simpan base URL sebagai konfigurasi.
- Disconnect memakai `POST /oauth/revoke` (pengganti `oauth/deauthorize` yang pensiun 1 Juni 2027).
- Sebelum mengimplementasikan, agent **wajib** membaca dokumentasi & changelog developer Strava terbaru dan melaporkan perbedaan dengan spesifikasi ini.

**Hasil pemeriksaan T5.0 (2026-11-17, dokumentasi & changelog developers.strava.com):**
| Topik | Spesifikasi lama | Temuan | Keputusan |
|---|---|---|---|
| Halaman otorisasi Android | Custom Tabs | `https://www.strava.com/oauth/mobile/authorize` membuka **aplikasi Strava** bila terpasang (versi ≥ 75), jika tidak membuka browser | Dibuka dengan `Intent.ACTION_VIEW` (browser eksternal/app Strava, SEC-AUTH-01) — tanpa dependency Custom Tabs (DEP-02) |
| PKCE | "bila didukung" | **Tidak didukung**; `client_secret` wajib saat tukar code dan refresh | `state` acak 256-bit + redirect cocok persis; code tanpa secret tidak berguna (risiko sisa didokumentasikan, SEC-AUTH-04) |
| Redirect | custom scheme | Host redirect harus sama dengan *Authorization Callback Domain*; `localhost` selalu diizinkan | Callback Domain = `localhost`; redirect `ridecomp://localhost/strava-auth` |
| Refresh token | — | **Rotasi**: refresh token lama langsung tidak berlaku; access token 6 jam, refresh mengembalikan token yang sama bila sisa > 1 jam; respons berisi `scope` yang disetujui | Token baru disimpan sebelum dipakai; refresh bila sisa < 5 menit; satu refresh pada satu waktu (mutex); scope tanpa `activity:write` ditolak |
| Upload | `POST /uploads` | Multipart `file`, `data_type=fit`, `name`, `description`, `trainer`, `commute`, `external_id`, `sport_type` | Kirim `name`, `external_id` (UUID ride), `sport_type=Ride` |
| Polling | 2–5 dtk, ~1 menit | Maks 1 kali/detik; status teks "still being processed" / "ready" / "error" / "deleted"; duplikat: `error` berisi "duplicate of activity <id>" | Interval 2 dtk, maks 60 dtk lalu dilanjutkan pada proses antrian berikutnya; duplikat → tersambung ke aktivitas yang ada |
| Revoke | `POST /oauth/revoke` | `https://www.strava.com/oauth/revoke`, HTTP Basic `client_id:client_secret`, `token` + `token_type_hint`; `/oauth/deauthorize` pensiun 1 Jun 2027 | Revoke refresh token, token lokal dihapus walau revoke gagal (offline) |
| Base URL | dapat dikonfigurasi | `https://api-v3.strava.com` mulai 4 Jan 2027, wajib sebelum 1 Jun 2027; header `Authorization: Bearer` didukung | Base URL dipilih menurut tanggal (`StravaConfig`), OAuth tetap di `www.strava.com` |

**Perubahan D-82 (2026-11-17, permintaan pemilik):** pengguna tidak lagi membuat app API sendiri. RideComp memakai satu app Strava milik pemilik; Client Secret disimpan di **server token** kecil (`server/strava-token-server`, Cloudflare Worker) yang meneruskan tukar code, refresh, dan revoke ke Strava. App hanya memuat Client ID dan alamat server (konfigurasi build `ridecomp.strava.clientId` / `ridecomp.strava.tokenServerUrl`); tanpa keduanya Strava disembunyikan. Agar akun selain pemilik bisa terhubung, pemilik mengajukan kenaikan kapasitas atlet ke Strava.

**Domain yang dihubungi (SEC-NET-03):** `www.strava.com` (OAuth), alamat server token RideComp (`*.workers.dev`), `www.strava.com/api/v3` hingga 3 Jan 2027 lalu `api-v3.strava.com`. Tidak ada domain lain; izin `INTERNET` diaktifkan kembali hanya untuk modul ini.

---

## F. Event musiman dari situs (Fase 39, D-374)

Satu daftar `https://ridecomp.ai.id/events/events.signed` dan gambarnya di folder yang sama. Cara membuatnya:

1. Isi template di `site/event-sumber/` lalu jalankan `scripts/event.py buat` ([panduan](../../site/event-sumber/README.md), D-408). Skrip menulis `site/events/events.json` dan gambar WebP-nya.
2. `scripts/sign-site.sh events`, yang dipanggil skrip itu, menandatanganinya jadi `events.signed`, lalu memeriksa semuanya dengan pembaca yang sama dengan app (`EventsJson`). Hanya bisa di Mac pemilik, karena kuncinya di sana (SEC-BLD-05).
3. `scripts/event.py unggah` menaruh `events.signed` dan gambarnya di `gh-pages`, atas izin pemilik. `events.json` tidak perlu ikut.

**Tanda tangan (D-400).** Baris pertama `events.signed` berisi nomor urut (detik saat ditandatangani) dan tanda tangan ECDSA P-256 dengan SHA-256 dalam Base64, sisanya isi `events.json` apa adanya. Yang ditandatangani: `events/events.signed`, baris baru, nomor urut, baris baru, lalu isinya. App memeriksanya dengan `SiteConfig.PUBLIC_KEY` sebelum membaca isinya, juga setiap kali membaca salinan di HP. Daftar dengan nomor urut lebih kecil dari yang tersimpan ditolak. Gambar terlindungi lewat SHA-256 di dalam daftar.

Isi `events.json`:

```json
{"format": 1, "events": [{
  "id": "ramadan-2027", "start": "2027-02-08", "end": "2027-03-09",
  "name": {"id": "Ramadan", "en": "Ramadan"},
  "title": {"id": "Ramadan 1448 H", "en": "Ramadan 1448 H"},
  "description": {"id": "Selesaikan 5 ride selama Ramadan.", "en": "Finish 5 rides during Ramadan."},
  "cardTitle": {"id": "Gowes Ramadan", "en": "Ramadan ride"},
  "badge": {"id": "5 ride Ramadan", "en": "5 Ramadan rides"},
  "colors": {"title": "#FFF1C9", "accent": "#FFDF8A", "muted": "#C9BDEB"},
  "hashtag": "#RideCompRamadan",
  "challenge": {"kind": "rides", "target": 5},
  "images": {"story": {"file": "ramadan-2027-story.webp", "sha256": "…"}, "square": {}, "banner": {}, "badge": {}}
}]}
```

| Bagian | Batas |
|---|---|
| File | `events.signed` paling besar 64 KB, paling banyak 20 event, `format` harus 1 |
| `id` | 3–40 karakter `a-z 0-9 -`, tidak ganda. Jangan diubah setelah tayang |
| `start`, `end` | `2027-02-08`, menurut jam HP, hari terakhir ikut. Paling lama 60 hari |
| Teks | Satu baris, Indonesia dan Inggris. `name` 20 karakter, `description` 240, yang lain 40 |
| `cardSubtitle` | Boleh tidak ada. Tanpa ini kartu menampilkan tanggal ride |
| `challenge.kind` | `rides` 1–60, `total_km` 1–2.000, `longest_km` 1–300 (satu ride sejauh itu) |
| Gambar | WebP, latar penuh. `story` 1080×1920 dan `square` 1080×1080 (300 KB), `banner` 1080×450 (150 KB), `badge` 512×512 (100 KB) |

Event yang tidak lolos dilewati, yang lain tetap jalan. Jenis tantangan baru atau `format` baru tidak merusak app lama: event atau seluruh daftarnya diabaikan. Menghapus event dari daftar menghilangkannya dari HP di pengecekan berikutnya.

App mengecek paling sering sekali sehari, atau satu jam setelah gagal. Gambar diunduh mulai 14 hari sebelum event dan dihapus 7 hari sesudahnya, disimpan di `noBackupFilesDir/events` dengan nama SHA-256-nya.

### Daftar kota (T39.10a, D-380)

`https://ridecomp.ai.id/cities/cities.signed`, dengan tanda tangan yang sama seperti event. Yang ditandatangani diawali `cities/cities.signed`, jadi kedua daftar tidak bisa ditukar. Cara membuatnya:

1. Isi template di `site/kota-sumber/<id>/`, lalu jalankan `scripts/kota.py buat` ([panduan](../../site/kota-sumber/README.md), D-423). Skrip mencari garis tanjakannya di OpenStreetMap (`overpass-api.de`) dan menghitung naiknya dari Copernicus GLO-30. Keduanya hanya dihubungi dari Mac pemilik, tidak dari app.
2. Hasilnya `site/cities/cities.json` dan `cities.signed`, ditandatangani `scripts/sign-site.sh cities` dan diperiksa dengan pembaca app (`CitiesJson`).
3. `scripts/kota.py unggah` menaruh `cities.signed` di `gh-pages`, atas izin pemilik.

```json
{"format": 1, "cities": [{"id": "semarang", "name": "Semarang", "spots": [{
  "id": "gombel", "name": "Gombel", "area": "Banyumanik",
  "title": {"id": "Tanjakan Gombel", "en": "Gombel climb"},
  "climb": {"line": [[-7.03365, 110.41785], [-7.04177, 110.42222]], "gainM": 115},
  "emblem": {
    "colors": {"sky": "#F2894A", "ground": "#8A3B1C", "ink": "#3B1508", "light": "#FFE2B8", "accent": "#C95A26"},
    "shapes": [{"path": "M16 62L64 31L84 42V50Z", "color": "ground"}, {"path": "M42 82L48 70", "color": "light", "stroke": 2.2}]
  }
}]}]}
```

| Bagian | Batas |
|---|---|
| File | Paling besar 1 MB, paling banyak 200 kota dan 20 tempat per kota, `format` harus 1 |
| `id` | 3–40 karakter `a-z 0-9 -`, tidak ganda. Jangan diubah setelah tayang, karena jadi id badge |
| Teks | Satu baris. `name` 24 karakter, `title` dan `area` 48 |
| `climb` | `line` dari bawah ke puncak, 2–400 titik, 200 m sampai 30 km, rata-rata paling curam 30 % |
| `place` | Pengganti `climb` untuk tempat: `lat`, `lon`, dan `radiusM` 50–500 |
| `emblem` | Kelima warna, 1–24 bentuk. Path SVG di bidang 100×100, paling panjang 1.500 karakter. Dengan `stroke` bentuknya garis, tanpa itu diisi |

`source` di daftar menyebut OpenStreetMap (ODbL) dan Copernicus; app tidak membacanya. Kota yang tidak lolos dilewati, yang lain tetap jalan. App bertanya paling sering seminggu sekali, atau satu jam setelah gagal (D-416). Daftarnya disimpan di `noBackupFilesDir/cities`.
