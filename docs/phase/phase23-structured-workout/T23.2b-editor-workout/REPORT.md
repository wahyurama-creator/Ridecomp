---
Phase: phase23-structured-workout
Status: in-progress
Depends on: T23.1 (model domain), T23.2a (repository Room)
Related: T23.3 (tombol "Mulai ride dengan workout ini"), BUGS.md
---

# Feature Report — T23.2b: UI daftar & editor workout

**Tanggal:** 2026-12-22
**Branch:** `feature/T23.2b-workout-editor`
**Status:** Menunggu review pemilik

## 1. Ringkasan
Tab Latihan punya kartu "Workout" yang membuka daftar workout sendiri + 3 template (mockup 8.1). Workout bisa dibuat,
disalin dari template, diedit, diurutkan dengan tahan & geser, diberi blok ulangi, dan dihapus (8.2). Tiap step diatur
di bottom sheet: jenis, waktu/jarak, target, dan chip zona (8.3). Pada hari interval, kartu saran coach menawarkan
template 4×4. Menjalankan workout saat ride baru ada di T23.3.

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `WorkoutLibraryUseCases`, `WorkoutEditing`, `WorkoutConfig`, `StepTarget.zone` | Simpan/hapus/saran, operasi urutan & blok, batas nilai |
| Data (`:data`) | – | Tidak berubah |
| Platform (`:platform`) | – | Tidak berubah |
| Design system (`:ui-common`) | `ReorderableColumn`, `reorderTarget`, `dashedBorder`, `ic_drag_handle`, dimens | Drag tanpa library (D-196) |
| Presentation (`:feature-training`) | `WorkoutsUi`, `WorkoutEditorUi`, `WorkoutStepSheet`, 2 ViewModel, `StepDraft`, `WorkoutText` | Layar 8.1–8.3, teks `id` + `en` |
| App | `UseCaseModule`, `RideCompNavHost` | DI dan rute |

## 3. Dependency baru
Tidak ada.

## 4. Resource & siklus hidup
Tidak ada resource berat (GPS, BLE, wakelock, service). Flow dikumpulkan di `viewModelScope`.

## 5. Checklist kode
UDF, use case per aksi, tanpa `!!`, tanpa `@Suppress` baru, teks di `strings.xml` dua bahasa, target sentuh ≥ 56 dp,
preview normal/kosong/error. Drag punya padanan aksi TalkBack.

## 6. Hasil testing
- `./gradlew ktlintCheck detekt lint test koverVerify :app:assembleDebug` → BUILD SUCCESSFUL, exit 0 pada kode final
  setelah perbaikan code review ronde 2 (`koverVerify` menjaga coverage `:core` ≥ 80%).
- Test baru: `WorkoutLibraryUseCasesTest`, `WorkoutEditingTest` (`:core`), `StepDraftTest`, `WorkoutViewModelsTest`
  (`:feature-training`), `ReorderTargetTest` (`:ui-common`).
- **Emulator** (AVD Pixel 10 Pro, API 37, APK debug): template → salinan, drag step, drag blok, drag dalam blok, ubah
  ulangan, tambah blok, tambah step jarak 0,125 km, target power, chip zona, masuk/keluar blok, FTP diubah saat editor terbuka, simpan, tutup paksa lalu data
  utuh, edit ulang, dialog buang, hapus, ketuk dua kali. Tampilan dicek pada tema gelap & terang, `id` & `en`, dan layar
  360×640 dp. Log crash kosong; tidak ada pelanggaran StrictMode atau laporan kebocoran LeakCanary di logcat.
- Setelah ronde 2, APK final diuji ulang singkat di emulator: daftar, total, drag blok, chip zona, pesan batas.
- **Belum diuji:** HP fisik low-end (HP dipakai pemilik untuk proyek lain; sementara emulator saja), build release, TalkBack menyala, kartu saran coach di perangkat (hanya unit test),
  dan perubahan jumlah item saat drag (BUGS #8). `scripts/check-status-sync.py` tidak bisa jalan (Python tidak
  terpasang di laptop ini); logikanya dijalankan lewat Node dan hasilnya OK. `check-docs-links.sh` OK.

## 7. Keamanan
Input baru hanya angka/teks ketikan: panjang dibatasi, rentang divalidasi di `StepDraft` dan `ValidateWorkoutUseCase`.
Argumen navigasi (id, nama template) internal; nilai tak dikenal diabaikan. Poin §D lain (manifest, data sensitif di log,
file, PendingIntent, jaringan, SQL, rahasia, izin, dependency, SMS/share, fitur debug): tidak ada perubahan.

## 8. Penyimpangan dari spesifikasi / RULE-EXCEPTION
Tidak ada RULE-EXCEPTION. Beda dari mockup (D-202): warna step memakai warna zona aplikasi, tombol ≥ 56 dp.

## 9. Risiko & bug yang diketahui
18 temuan di [BUGS.md](BUGS.md) (uji emulator + code review 2 ronde), 17 diperbaiki, 1 wontfix (daftar tidak bergulir otomatis saat drag). Editan yang belum
disimpan hilang bila proses aplikasi dimatikan sistem. Teks jarak di daftar dibulatkan 2 desimal (125 m tampil 0,13 km);
nilai tersimpannya tetap tepat.

## 10. Cara menguji (untuk pemilik proyek)
1. Tab **Latihan** → kartu **Workout** → buka template 4×4, ubah nama, **Simpan**.
2. Buka lagi, tahan & geser step dan blok; ketuk step untuk ubah durasi/target.
3. Isi FTP/HR maks di profil, lalu cek chip zona di target Power/HR.
4. Tutup dengan perubahan → muncul konfirmasi. Hapus workout dari bagian bawah editor.
