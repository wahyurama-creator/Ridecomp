# Status Fase 23 — Workout terstruktur

Rencana: [PHASE-PLAN.md](PHASE-PLAN.md) · Indeks: [../../MEMORY.md](../../MEMORY.md) · Aturan: [../../core/](../../core)

Format: `- [x]` done · `- [ ]` pending · `- [⏸]` blocked/ditunda.

- [x] T23.0 Mockup UI editor workout + panduan live (canvas baris 8, 8.1–8.5, D-191–D-194). · Status: disetujui pemilik 2026-12-22
- [x] T23.1 Model data workout terstruktur (`:core`), Room ke T23.2 (opsi A). · Status: diterima pemilik 2026-12-22 — [Report](T23.1-model-workout/REPORT.md)
- [x] T23.2a Room `workouts` v13→v14 + JSON + repository (D-196–D-199). · Status: diterima pemilik 2026-12-22, merge ke `main` — [Report](T23.2a-room-workout/REPORT.md)
- [x] T23.2b UI daftar/editor/sheet workout di `:feature-training`, drag-reorder. · Status: diterima pemilik 2026-12-22, merge ke `development` — [Report](T23.2b-editor-workout/REPORT.md) · [Bugs](T23.2b-editor-workout/BUGS.md)
- [x] T23.3a Mesin workout live: transisi step, peringatan, pulih setelah crash, DB v15 (D-207–D-211). · Status: diterima pemilik 2026-12-23, merge ke `development` — [Report](T23.3a-mesin-workout/REPORT.md) · [Bugs](T23.3a-mesin-workout/BUGS.md)
- [x] T23.3b UI panduan live di layar ride, tombol "Mulai ride dengan workout ini", pilihan di layar pra-ride (D-213–D-215). · Status: diterima pemilik 2026-12-23, merge ke `development` — [Report](T23.3b-panduan-live/REPORT.md) · [Bugs](T23.3b-panduan-live/BUGS.md)
- [x] T23.4 Ringkasan hasil workout vs rencana (D-217, D-218). · Status: diterima pemilik 2026-12-23, merge ke `development` — [Report](T23.4-hasil-workout/REPORT.md) · [Bugs](T23.4-hasil-workout/BUGS.md)

## Phase Gate (2026-12-23)
- [x] Semua task punya Feature Report yang diterima; dokumen diperbarui.
- [x] Build release (R8) berhasil: APK 15,0 MB (arm64) dan 12,0 MB (armv7), di bawah batas 20 MB.
- [x] Laporan lisensi dibuat; tidak ada dependency yang berubah sejak `main`.
- [x] Merged manifest release: tidak ada izin atau komponen ter-export baru dari Fase 23; cleartext mati.
- [x] Scan CVE dengan OSV (alternatif di SUP-06, `NVD_API_KEY` tidak ada): tidak ada temuan di kode yang masuk APK. 28 temuan di tooling build, 16 di antaranya High/Critical — [hasil](../../reports/security/phase23-osv-scan.txt).
- [x] Secret scan (gitleaks) atas 57 commit sejak `main`: tidak ada temuan.
- [x] Scan CVE (`dependencyCheckAggregate`): **lulus** 2026-12-23 dengan `NVD_API_KEY`. 28 temuan CVSS>7 awal,
  semua false positive (build-tool/classpath yang tidak masuk APK, atau CPE `androidx.sqlite` salah match ke
  SQLite engine generik) — di-suppress dengan justifikasi per entri di `gradle/dependency-check-suppressions.xml`
  (D-250). Sekalian perbaiki 7 artifact gagal dependency verification (efek upgrade Gradle wrapper 9.9.2) di
  `gradle/verification-metadata.xml`.
- [x] Tinjauan threat model: entri baru "Workout terstruktur (Fase 23, DB v14→v15)" ditambah di
  `core/11-SECURITY-RULES.md` §E (D-250) — tanpa komponen/IPC/izin baru, data tetap di DB internal.
- [x] Perbarui tooling build yang punya temuan High/Critical (SUP-10): [T10.19](../phase10-beta-release/T10.19-persiapan-rilis/REPORT.md).
- [x] Cek update dependency, MobSF (diganti `mobsfscan`): [T10.19](../phase10-beta-release/T10.19-persiapan-rilis/REPORT.md).
- [x] Uji di HP fisik: **sebagian**, 2026-12-23, realme RMX3830 (Android 15), build debug `development` (`./gradlew :app:installDebug`).
  Dicek: app jalan tanpa crash (logcat bersih, tidak ada FATAL EXCEPTION), card "Latihan hari ini" tampil di Home,
  editor/daftar workout (`T23.2b`) tampil normal, pilih template "4×4 menit Z4 HR" → "Mulai ride dengan workout ini" →
  mesin workout live (`T23.3a`/`T23.3b`) jalan nyata: step 1/10 "Pemanasan" dengan countdown, info step berikutnya
  benar, GPS mencoba akuisisi asli (indoor → "Sinyal GPS hilang" wajar), foreground service `RecordingService`
  terdaftar saat rekam dan hilang lagi setelah "Buang ride", wakelock `RideComp:recording` ACQ saat mulai dan REL
  saat berhenti (R1 terpenuhi). **Belum dicek:** sensor BLE HR/cadence sungguhan (R2 belum ketes — tidak ada sensor
  fisik tersedia saat ini), ride dengan GPS fix di luar ruangan, rekaman sampai selesai & tersimpan ke riwayat.
