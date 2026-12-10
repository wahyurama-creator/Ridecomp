# BUGS — T16.5

## BUG-sensors-screen-text-clip — Teks berimpitan di layar Sensor (§4 kartu "Hanya sensor Bluetooth…")
Status: open (pre-existing, di luar lingkup T16.5)
Ditemukan di: audit tap target 320 dp T16.5, saat memotret `sensors` dengan `scripts/screens/capture.sh` di HP uji (density override 320 dp).
Catatan: `SensorsScreen.kt` tidak disentuh task ini (`git diff --stat` dikonfirmasi kosong untuk file itu); direproduksi dua kali di capture yang sama, jadi bukan artefak alat tangkap layar. Perlu task perbaikan terpisah (bukan bagian BottomNav redesign).

## BUG-pre-ride-gps-waiting-text-overlap — Teks "Mencari sinyal GPS" berimpitan dengan lingkaran di 320 dp
Status: open (pre-existing, di luar lingkup T16.5)
Ditemukan di: audit yang sama, layar `pre_ride` saat GPS `Searching` di 320 dp.
Catatan: `GpsWaiting()` di `PreRideScreen.kt` tidak diubah task ini (diff hanya menambah parameter `onOpenSensors` + satu `LinkText` di `Checklist()`, bagian berbeda dari komposabel ini).
