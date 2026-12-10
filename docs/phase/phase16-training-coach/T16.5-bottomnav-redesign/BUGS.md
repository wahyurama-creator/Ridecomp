# BUGS — T16.5

## BUG-sensors-screen-text-clip — Teks berimpitan di layar Sensor (§4 kartu "Hanya sensor Bluetooth…")
Status: open (pre-existing, di luar lingkup T16.5)
Ditemukan di: audit tap target 320 dp T16.5, saat memotret `sensors` dengan `scripts/screens/capture.sh` di HP uji (density override 320 dp).
Catatan: `SensorsScreen.kt` tidak disentuh task ini (`git diff --stat` dikonfirmasi kosong untuk file itu); direproduksi dua kali di capture yang sama, jadi bukan artefak alat tangkap layar. Perlu task perbaikan terpisah (bukan bagian BottomNav redesign).

## BUG-pre-ride-gps-waiting-text-overlap — Teks "Mencari sinyal GPS" berimpitan dengan lingkaran di 320 dp
Status: open (pre-existing, di luar lingkup T16.5)
Ditemukan di: audit yang sama, layar `pre_ride` saat GPS `Searching` di 320 dp.
Catatan: `GpsWaiting()` di `PreRideScreen.kt` tidak diubah task ini (diff hanya menambah parameter `onOpenSensors` + satu `LinkText` di `Checklist()`, bagian berbeda dari komposabel ini).

## BUG-fab-content-overlap — Konten paling bawah ketutup FAB Ride di semua layar BottomNav
Status: fixed (T16.10)
Ditemukan di: uji manual sebagai user awam (sesi 2026-12-10), setelah T16.5 merge — Home, Latihan (T16.6), dan Setelan semua kena; item/teks paling bawah list tertutup separuh oleh kapsul FAB "Ride" dan tidak bisa discroll lepas karena memang item terakhir.
Akar masalah: `NavFabCapsule` di `RideCompBottomNav` (`ui-common/component/Navigation.kt`) dinaikkan dengan `Modifier.offset(y = -bottomNavFabRise)` — `offset()` menggeser posisi gambar tanpa menambah ukuran layout yang dilaporkan, jadi `Scaffold.innerPadding` di `RideCompApp.kt` tidak pernah menghitung bagian kapsul yang menonjol di atas bar.
Perbaikan: `RideCompApp.kt` menambah padding bawah ekstra sebesar `RideCompDimens.bottomNavFabRise` pada konten `NavHost` saat BottomNav tampil (satu titik perbaikan untuk semua layar, bukan per-layar). Diverifikasi ulang di perangkat fisik (gelap & terang): Home, Latihan, Setelan — baris/kartu terakhir kini tampil penuh di atas FAB.

## BUG-fab-capsule-grey-block — Kapsul `surfaceAlt` di belakang FAB Ride terlihat sebagai blok abu-abu
Status: fixed (T16.10, D-167)
Ditemukan di: review visual pemilik setelah perbaikan BUG-fab-content-overlap di atas (sesi 2026-12-10), gelap & terang.
Catatan: ini perubahan desain atas permintaan langsung pemilik, bukan bug fungsional — kapsul `surfaceAlt` di belakang lingkaran FAB (dimaksudkan T16.5 untuk menyatu dengan warna bar) kontras lebih terlihat dari perkiraan desain awal. Dihapus; FAB kini hanya lingkaran oranye + label, tanpa backdrop.
