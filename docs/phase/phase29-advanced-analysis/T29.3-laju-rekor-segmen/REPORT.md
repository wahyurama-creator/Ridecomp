---
Phase: phase29-advanced-analysis
Status: done
Depends on: T29.1a (timeline rute)
Related: T4.3 (segmen live), T29.2 (waktu segmen di perbandingan), BUGS.md
---

# Feature Report — T29.3: Laju rekor sebenarnya di segmen live

**Tanggal:** 2026-12-24
**Branch:** `feature/T29.3-segment-pace`
**Status:** Di-merge atas delegasi pemilik 2026-12-24, belum dicek pemilik

## 1. Ringkasan
Saat melewati segmen pribadi, selisih terhadap rekor sekarang memakai waktu rekor di titik yang sama, bukan rata-ratanya.
Contoh: bila rekor dibuat pelan di tanjakan lalu kencang di turunan, pengendara tidak lagi tampak tertinggal di tanjakan
padahal ia lebih cepat dari rekornya. Tidak ada perubahan tampilan.

## 2. Perubahan per lapisan
| Lapisan | File/kelas | Keterangan |
|---|---|---|
| Domain (`:core`) | `SegmentPaceBuilder` | Menyusun waktu rekor di tiap jarak segmen |
| Domain | `LoadSegmentPaceUseCase` | Membaca rekaman ride rekor, per halaman |
| Domain | `LiveSegmentTracker`, `LiveSegmentFollower` | Memakai laju rekor, atau rata-rata bila tidak ada |
| Platform | `RideReferenceLoader` | Pemuatan ghost dan laju rekor, dipindah dari `RecordingService` |
| App | Koin | Wiring |

Spesifikasi §9.3 diperbarui. Keputusan baru: D-233, D-234.

## 3. Dependency baru
Tidak ada. Tidak ada izin, tabel, atau migrasi baru.

## 4. Resource & siklus hidup
Tidak ada resource baru. Rekaman dibaca di latar setelah ride mulai, di dispatcher default, dan batal bersama service.
Titik disimpan paling rapat tiap `TIMELINE_STEP_M` di sepanjang segmen.

## 5. Hasil testing
- `./gradlew ktlintCheck detekt lint test koverVerify :app:assembleDebug`: BUILD SUCCESSFUL, exit 0 pada kode final.
- Test baru: tiga di `LiveSegmentTrackerTest` (rekor tidak rata, laju datang di tengah segmen, segmen putar), satu di
  `SegmentUseCasesTest` (rekor dengan berhenti 30 detik, tanpa rekor, rekor berganti, rekor dengan jalan memutar).
- Emulator API 37: rekor 1:25 dibuat tidak rata (9 m/s lalu 22 m/s). Ride berikutnya stabil 12 m/s menampilkan −0:13 pada
  detik ke-37 dan −0:10 pada 1:00, lalu hasil akhir +0:04. Dengan cara lama selisih pada detik ke-37 sekitar 0.
- **Belum diuji di perangkat:** segmen putar, ride yang pulih setelah app mati, waktu baca di HP low-end dengan banyak
  segmen, build release.
- `/code-review medium`: tiga ronde, 6 temuan, semuanya diperbaiki. Perbaikan ronde ketiga (batas 200 m, laju dipakai begitu terbaca) diuji
  lewat unit test dan diperiksa `/code-review low` tanpa temuan.

## 6. Keamanan
Tidak ada input luar, komponen, atau jaringan baru. Log hanya memuat pesan gagal, tanpa lokasi atau nama segmen.

## 7. Penyimpangan dari spesifikasi / RULE-EXCEPTION
Tidak ada.

## 8. Risiko & bug yang diketahui
Temuan review ada di [BUGS.md](BUGS.md). Bila pengendara masuk segmen sebelum lajunya selesai dibaca, selisih
memakai laju rata-rata dulu lalu melompat sekali ke nilai yang benar (D-234). Bila jarak tempuh rekor beda lebih dari
10% atau 200 m dari panjang segmen, laju rata-rata dipakai. Di bawah itu, tempatnya bisa bergeser paling jauh 200 m.
