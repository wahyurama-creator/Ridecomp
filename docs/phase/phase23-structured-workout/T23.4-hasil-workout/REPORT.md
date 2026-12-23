---
Phase: phase23-structured-workout
Status: review
Depends on: T23.3a (satu step = satu lap), T23.3b (panduan live)
Related: BUGS.md
---

# Feature Report — T23.4: Hasil workout vs rencana

**Tanggal:** 2026-12-23
**Branch:** `feature/T23.4-hasil-workout`
**Status:** Menunggu penerimaan pemilik

## 1. Ringkasan
Detail ride yang memakai workout kini punya kartu **"Hasil workout"** dengan persentase waktu di dalam target dan jumlah step
selesai. Kartu itu membuka halaman hasil (mockup 8.5): tabel per step berisi target, nilai sebenarnya, dan % pas (hijau pas,
kuning di atas, biru di bawah). Ride lama yang direkam dengan workout juga bisa dilihat.

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `LoadWorkoutResultUseCase`, `WorkoutResult`, `TargetSeconds` (baru) | Mencocokkan workout, lap, event, dan sampel per detik |
| Domain | `WorkoutGuide.stateOf` | Dipakai bersama, jadi penilaian sama dengan layar ride |
| Riwayat (`:feature-history`) | `WorkoutResultScreen`, `WorkoutResultViewModel` (baru), kartu di `ActivityDetailScreen` | – |
| Design system (`:ui-common`) | `AlertBanner` | Isi banner satu baris tepat di tengah (laporan pemilik) |
| App | `RideCompNavHost`, `UseCaseModule` | Rute `workout_result/{id}` |

## 3. Dependency baru
Tidak ada. Tidak ada izin baru, tidak ada perubahan database.

## 4. Resource & siklus hidup
Tidak ada resource baru. Sampel dibaca per halaman (`TRACK_CHUNK_SIZE`) di dispatcher default, hanya untuk ride yang punya workout.

## 5. Checklist kode
UI tanpa logika domain, tanpa `!!`, tanpa `@Suppress`, konstanta bernama, teks `id` + `en`, preview ada, tiap baris tabel dibaca
TalkBack sebagai satu kalimat.

## 6. Hasil testing
- `./gradlew ktlintCheck detekt lint test koverVerify :app:assembleDebug` → BUILD SUCCESSFUL pada kode final.
- Test baru: `WorkoutResultUseCasesTest`, `WorkoutResultViewModelTest`; tambahan di `AppModulesTest`.
- **Emulator** (AVD, GPS simulasi, build debug):
  - Ride sungguhan dari MULAI sampai simpan dengan auto-pause di tengah step: kartu langsung muncul setelah simpan, dan detik
    berdiri tidak dihitung.
  - Persentase dua ride lama sama dengan hitungan SQL terpisah (59% dan 79%).
  - Step dilewati, ride selesai di tengah step, dan step yang tidak dijalani; layar 427 dan 320 dp; tema terang dan gelap;
    bahasa Indonesia dan Inggris.
  - Target power, cadence, dan HR memakai data sensor buatan.
  - Banner "Sebentar lagi" tepat di tengah saat ride.
- `/code-review medium` satu ronde: 3 temuan kode, semua diperbaiki. Perbaikannya tidak direview ulang.
- **Belum diuji:** sensor sungguhan, HP fisik, build release, TalkBack.

## 7. Keamanan
Tidak ada input luar, komponen ter-export, jaringan, atau log lokasi baru. Id ride lewat navigasi internal; id tak dikenal
menampilkan pesan kosong. Poin §D lain: tidak ada perubahan.

## 8. Penyimpangan dari spesifikasi / RULE-EXCEPTION
Tidak ada RULE-EXCEPTION. Beda dari mockup 8.5 tercatat di D-218.

## 9. Risiko & bug yang diketahui
6 temuan diperbaiki, 1 catatan lama di luar task ini: [BUGS.md](BUGS.md).

## 10. Cara menguji (untuk pemilik proyek)
1. Jalankan ride dengan workout, lewati satu step, lalu selesai dan simpan.
2. Di detail ride, ketuk **Hasil workout**: step yang dilewati berlabel "Dilewati".
3. Buka ride tanpa workout: kartunya tidak ada.
