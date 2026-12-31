# Mengukur POWER EST (T38.1)

`get_rides.py` mengambil ride yang punya power meter asli dari [GoldenCheetah OpenData](https://osf.io/6hfpz/) (CC0 1.0, anonim, tanpa lokasi). Test `PowerEstimateBenchmarkTest` di `:core` menjalankan ride itu lewat kode kecepatan, kemiringan, dan POWER EST milik app, lalu membandingkannya dengan power asli.

```sh
# 1. Ambil ride. Pilihannya selalu sama karena memakai seed tetap. Simpan di luar repo.
python3 scripts/power/get_rides.py ~/RideComp-power
# 2. Ukur. Hasil: ~/RideComp-power/report.txt dan rides.csv (satu baris per ride)
RIDECOMP_POWER_RIDES=~/RideComp-power ./gradlew :core:test --tests '*PowerEstimateBenchmarkTest' --rerun
```

- `tune/` dipakai untuk memperbaiki rumus. `check/` berisi pengendara lain dan hanya untuk menguji hasil akhir.
- Tanpa `RIDECOMP_POWER_RIDES`, pengukuran dilewati dan hanya pemeriksaan diri yang jalan.
- Berat sepeda, jenis ban, dan posisi badan tidak ada di data, jadi dipakai nilai bawaan app. Angin juga tidak ada.
- Pengendara yang power-nya mustahil dilewati: di tanjakan, tenaga yang tercatat lebih kecil dari tenaga untuk mengangkat badan dan sepeda. Pemeriksaannya tidak memakai rumus POWER EST. Test: `python3 scripts/power/test_get_rides.py`.
- Unduhannya beberapa ratus MB dan memakan waktu beberapa menit. Berkas arsip langsung dihapus.
