# Status — Fase 21: Bantuan saat ride

- [ ] T21.0 — Update mockup Figcraft (dibuat di canvas live "RideComp — Alur Desain Aplikasi" + design system RideComp, D-184; **belum direview visual oleh pemilik**)
- [x] T21.1 — Alert makan/minum (kode di-merge ke `main`; code review lulus (1 bug diperbaiki); semua test/lint lulus; UI diuji di perangkat fisik tanpa crash/leak; alert jarak dibuktikan terpicu di perangkat fisik lewat simulasi GPS (`adb cmd location`), banner "Waktunya minum" muncul tepat di 3,05 km sesuai setelan — pemilik memilih simulasi sebagai pengganti rekam ride beneran di jalan) [Report](T21.1-alert-makan-minum/REPORT.md)
- [x] T21.2 — ETA & jam sunset (kode di-merge ke `main`; 2 field baru di kategori Navigasi: "Jam tiba" dan "Matahari terbenam"; `SunCalculator` offline baru di `:core`; code review lulus (1 bug diperbaiki, lihat BUGS.md); semua test/lint lulus; diuji di perangkat fisik dengan GPS palsu — field Matahari terbenam tampil 18:05 sesuai ekspektasi Jakarta Desember; LeakCanary & StrictMode bersih) [Report](T21.2-eta-sunset/REPORT.md)
- [x] T21.3 — Pengingat lampu (depends on T21.2; alert sekali per ride dekat/setelah matahari terbenam atau dini hari sebelum subuh, opt-in; `SunCalculator.sunriseUtc` baru; code review 4 ronde, 7 bug diperbaiki (lihat BUGS.md); semua test/lint lulus; diuji di perangkat fisik dengan GPS palsu — banner "Nyalakan lampu" muncul & bisa di-"Sudah"-kan, tidak muncul lagi sepanjang ride, logcat bersih; halaman "Ride, layar & baterai" sekalian dirombak jadi 5 kartu berjudul atas permintaan pemilik, §11 report) [Report](T21.3-pengingat-lampu/REPORT.md)
- [ ] T21.4 — Tile Quick Settings mulai ride

Rencana: [PHASE-PLAN.md](PHASE-PLAN.md).
