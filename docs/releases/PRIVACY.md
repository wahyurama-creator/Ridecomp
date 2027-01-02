# Kebijakan Privasi RideComp / RideComp Privacy Policy

**Berlaku sejak / Effective:** 2 Januari 2027 · versi aplikasi 0.12.0 dan sesudahnya / app version 0.12.0 and later

## Bahasa Indonesia

RideComp adalah cycling computer yang bekerja di HP Anda. Kami tidak punya akun pengguna, server data, iklan, atau analitik.

**Data yang disimpan di HP Anda saja:** ride (lokasi GPS per detik, kecepatan, jarak, ketinggian, dan catatan yang Anda tulis), data sensor (detak jantung, cadence, power), profil (berat badan, tahun lahir, HR max, FTP, jenis kelamin bila diisi), sepeda & komponennya, rute yang Anda impor atau buat sendiri, rencana latihan dan workout, kontak darurat. Semua ada di penyimpanan internal app; tidak ikut backup cloud bawaan Android. Anda bisa membuat backup terenkripsi sendiri dari Setelan → Backup.

**Data yang keluar dari HP — hanya bila Anda memakai fiturnya:**
- **Peta online (OpenFreeMap):** saat peta tampil dan ada internet, HP meminta potongan peta dari `tiles.openfreemap.org`; server itu melihat area peta yang diminta (perkiraan lokasi) dan alamat IP Anda. Bisa diatur ke *Hanya Wi‑Fi* atau *Mati* di Setelan → Peta. OpenFreeMap tidak memakai akun maupun cookie.
- **Unduhan peta dan data tanjakan per provinsi:** hanya saat Anda mengetuk unduh, file diambil dari GitHub Releases RideComp. GitHub melihat alamat IP Anda dan file provinsi yang diunduh, bukan lokasi Anda. Membuat rute dan mencari jalan kembali ke rute dihitung di HP.
- **Strava (opsional):** bila Anda menghubungkan Strava, ride yang Anda pilih (atau ride baru bila upload otomatis aktif) dikirim langsung dari HP ke Strava sebagai file FIT. Penukaran token login melewati server token RideComp (Cloudflare Worker) yang tidak menyimpan atau mencatat apa pun. Token disimpan terenkripsi di HP dan dihapus saat Anda memutuskan Strava.
- **Backup Google Drive (opsional, mati secara bawaan, mulai versi setelah 0.12.0):** bila Anda menghubungkan akun Google, backup ride yang sudah dikunci diunggah ke Google Drive Anda sendiri. Rinciannya ada di bagian "Data akun Google" di bawah.
- **SMS darurat (opsional):** bila fitur Keselamatan aktif dan insiden terdeteksi (dengan hitung mundur yang bisa dibatalkan) atau Anda menekan SOS, HP mengirim SMS berisi lokasi terakhir ke kontak darurat yang Anda pilih, melalui operator seluler Anda.
- **Cek pembaruan (sejak 0.9.1):** saat aplikasi dibuka, paling sering sekali sehari, HP bertanya ke `api.github.com` apakah ada versi RideComp baru. Yang terlihat oleh GitHub hanya alamat IP Anda; tidak ada data ride atau profil yang dikirim. Bisa dimatikan di Setelan → Pembaruan aplikasi.
- **Event musiman dan badge daerah (mulai versi setelah 0.14.0):** saat aplikasi dibuka, HP bertanya ke `ridecomp.ai.id` apakah ada event seperti Ramadan, paling sering sekali sehari, lalu mengunduh gambarnya. Daftar kota untuk badge daerah ditanyakan paling sering seminggu sekali, dan selalu diunduh utuh, jadi situs itu tidak tahu kota mana yang Anda datangi. Yang terlihat hanya alamat IP Anda. Tantangan dan badge dihitung di HP, dan tidak ada data ride atau profil yang dikirim. Bisa dimatikan di Setelan → Pembaruan aplikasi → Event musiman.
- **Ramalan cuaca (opsional, mati secara bawaan):** bila dinyalakan, saat Anda menyiapkan ride atau membuka Latihan, dan sekitar sekali per jam selama ride, HP meminta ramalan dari `api.open-meteo.com`. Yang terkirim hanya lokasi yang dibulatkan ke ±1 km; Open-Meteo juga melihat alamat IP Anda. Ramalan terakhir disimpan di HP dan dihapus saat fitur dimatikan di Setelan → Layar & baterai → Ramalan cuaca.
- **Berbagi:** file FIT/GPX dan kartu gambar hanya dibagikan ke app yang Anda pilih sendiri. Kartu peta memperlihatkan lokasi ride; 500 m awal & akhir disembunyikan secara default.

**Data akun Google.** Bagian ini berlaku hanya bila Anda menghubungkan Google Drive di RideComp:
- **Data yang diakses:** alamat email akun, sisa ruang Drive, serta file dan folder yang dibuat atau dibuka lewat RideComp (izin `drive.file`). RideComp tidak bisa melihat file Anda yang lain di Drive.
- **Pemakaian:** membuat, menampilkan, mengunduh, dan merapikan backup ride Anda, serta menunjukkan akun mana yang terhubung. Tidak ada pemakaian lain.
- **Penyimpanan:** backup disimpan di folder "RideComp Backup" di Drive Anda. Di HP hanya disimpan email akun, status backup, dan kunci backup. Kami tidak punya server yang menerima data ini. Token akses Google hanya ada di memori HP dan tidak disimpan.
- **Berbagi:** data dari Google tidak dikirim, dijual, atau diberikan kepada kami maupun pihak lain. Tidak dipakai untuk iklan, penilaian kredit, atau pialang data. Data dari Google Workspace API tidak dipakai untuk mengembangkan, memperbaiki, atau melatih model AI/ML.
- **Perlindungan:** backup dienkripsi di HP (AES-256-GCM) dengan kata sandi yang Anda buat, sebelum dikirim lewat HTTPS. Google dan kami tidak bisa membaca isinya. Google tetap melihat nama dan ukuran file, waktu, jumlah ride, nama HP, tanda acak yang membedakan HP Anda dari HP lain di akun yang sama, dan alamat IP Anda. Kunci backup di HP dilindungi Android Keystore.
- **Masa simpan dan penghapusan:** untuk setiap HP disimpan lima backup terakhir, ditambah satu dengan ride terbanyak; yang lebih lama dihapus otomatis. Memutuskan akun di Setelan menghapus email, status, dan kunci dari HP serta menghentikan backup. File di Drive tetap ada sampai Anda menghapus folder "RideComp Backup". Izin bisa dicabut kapan saja di https://myaccount.google.com/connections.
- **Limited Use:** pemakaian informasi dari Google API oleh RideComp mematuhi [Google API Services User Data Policy](https://developers.google.com/terms/api-services-user-data-policy), termasuk ketentuan Limited Use.

**Izin:** lokasi (merekam ride), Bluetooth (sensor & smart trainer), notifikasi (ride berjalan, pengingat streak dan latihan), SMS (hanya fitur darurat), Telepon (hanya di Android 8.0, karena sistemnya mewajibkan izin itu untuk mengirim SMS darurat), internet & status jaringan (peta online, unduhan peta dan data tanjakan, Strava, backup Google Drive, cek pembaruan, event musiman dan badge daerah, ramalan cuaca), mulai saat HP dinyalakan (memasang lagi pengingat streak dan latihan; RideComp tidak berjalan di latar sesudahnya), pengecualian optimasi baterai (agar HP tidak menghentikan rekaman).

**Menghapus data:** hapus ride di Riwayat, atau hapus data/aplikasi dari setelan Android — semuanya hilang dari HP. Backup di Google Drive dihapus dari Drive Anda sendiri.

**Perubahan:** bila kebijakan ini berubah, tanggal di atas diperbarui. Perubahan cara RideComp memakai data Google juga diberitahukan di aplikasi.

**Pertanyaan:** hubungi pengembang RideComp di https://github.com/wahyurama-creator/Ridecomp/issues.

## English

RideComp is a cycling computer that works on your phone. There are no user accounts, data servers, ads or analytics.

**Stored only on your phone:** rides (GPS position every second, speed, distance, altitude, and notes you write), sensor data (heart rate, cadence, power), your profile (weight, birth year, HR max, FTP, sex if entered), bikes and their parts, routes you import or draw, training plans and workouts, emergency contacts. Everything is in the app's internal storage and excluded from Android's built-in cloud backup. You can make your own encrypted backup in Settings → Backup.

**What leaves the phone — only when you use the feature:**
- **Online map (OpenFreeMap):** while a map is shown and there is internet, the phone requests map tiles from `tiles.openfreemap.org`; that server sees the map area requested (an approximate location) and your IP address. Set it to *Wi‑Fi only* or *Off* in Settings → Maps. OpenFreeMap uses no accounts or cookies.
- **Province map and climb data downloads:** only when you tap download, the file comes from RideComp's GitHub Releases. GitHub sees your IP address and which province file you download, not your location. Drawing routes and finding the way back to a route happen on the phone.
- **Strava (optional):** when you connect Strava, the rides you choose (or new rides when auto-upload is on) are sent directly from the phone to Strava as FIT files. Login tokens are exchanged through RideComp's token server (a Cloudflare Worker) that stores and logs nothing. Tokens are kept encrypted on the phone and deleted when you disconnect.
- **Google Drive backup (optional, off by default, in versions after 0.12.0):** when you connect a Google account, a locked backup of your rides is uploaded to your own Google Drive. See "Google user data" below.
- **Emergency SMS (optional):** when Safety is on and an incident is detected (with a cancellable countdown) or you press SOS, the phone sends an SMS with your last location to the contacts you chose, through your mobile carrier.
- **Update check (since 0.9.1):** when the app is opened, at most once a day, the phone asks `api.github.com` whether a newer RideComp exists. GitHub only sees your IP address; no ride or profile data is sent. Turn it off in Settings → App updates.
- **Seasonal events and city badges (in versions after 0.14.0):** when the app is opened, the phone asks `ridecomp.ai.id` whether there is an event such as Ramadan, at most once a day, and downloads its pictures. The list of cities for the city badges is asked for at most once a week and always downloaded whole, so that site does not know which city you ride in. It only sees your IP address. Challenges and badges are counted on the phone; no ride or profile data is sent. Turn it off in Settings → App updates → Seasonal events.
- **Weather forecast (optional, off by default):** when switched on, the phone asks `api.open-meteo.com` for a forecast while you prepare a ride or open Training, and about once an hour while you ride. Only your location rounded to ±1 km is sent; Open-Meteo also sees your IP address. The last forecast is kept on the phone and removed when you switch it off in Settings → Screen & battery → Weather forecast.
- **Sharing:** FIT/GPX files and image cards go only to the app you pick. Map cards show where you rode; the first and last 500 m are hidden by default.

**Google user data.** This section applies only if you connect Google Drive in RideComp:
- **Data accessed:** the account's email address, the free space in Drive, and the files and folders created or opened with RideComp (the `drive.file` permission). RideComp cannot see your other Drive files.
- **Use:** to create, list, download and tidy up your ride backups, and to show which account is connected. It is used for nothing else.
- **Storage:** backups are kept in the "RideComp Backup" folder in your Drive. The phone keeps only the account email, the backup status and the backup key. We have no server that receives this data. The Google access token stays in the phone's memory and is not saved.
- **Sharing:** data from Google is not transferred, sold or disclosed to us or to any third party. It is not used for advertising, credit checks or data brokers. Google Workspace APIs are not used to develop, improve, or train generalized or non-personalized AI and/or ML models.
- **Protection:** backups are encrypted on the phone (AES-256-GCM) with a password you choose, before they are sent over HTTPS. Neither Google nor we can read them. Google still sees the file name and size, the time, the number of rides, the phone name, a random mark that tells your phones apart, and your IP address. The backup key on the phone is protected by the Android Keystore.
- **Retention and deletion:** for each phone the last five backups are kept, plus the one with the most rides; older ones are deleted automatically. Disconnecting in Settings removes the email, status and key from the phone and stops the backups. Files in Drive stay until you delete the "RideComp Backup" folder. You can remove access at any time at https://myaccount.google.com/connections.
- **Limited Use:** RideComp's use and transfer of information received from Google APIs adheres to the [Google API Services User Data Policy](https://developers.google.com/terms/api-services-user-data-policy), including the Limited Use requirements.

**Permissions:** location (recording rides), Bluetooth (sensors and smart trainers), notifications (ride in progress, streak and training reminders), SMS (emergency feature only), Phone (Android 8.0 only, because that version requires it to send the emergency SMS), internet and network state (online map, map and climb data downloads, Strava, Google Drive backup, update check, seasonal events and city badges, weather forecast), start at boot (to set the streak and training reminders again; RideComp does not keep running afterwards), battery optimisation exemption (so the phone does not stop a recording).

**Deleting data:** delete rides in History, or clear the app's data / uninstall it in Android settings — everything is removed from the phone. Google Drive backups are deleted from your own Drive.

**Changes:** when this policy changes, the date above is updated. Changes to how RideComp uses Google data are also announced in the app.

**Questions:** contact the RideComp developer at https://github.com/wahyurama-creator/Ridecomp/issues.
