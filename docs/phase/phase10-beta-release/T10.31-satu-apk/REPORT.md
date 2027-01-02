---
Phase: phase10-beta-release
Status: done
Depends on: T30.9
Related: D-447, D-448, D-449, [BUGS](BUGS.md)
---

# Feature Report — T10.31: Satu APK, panduan pasang, dan pembuka landing page baru

**Tanggal:** 2027-01-02
**Branch:** `feature/T10.31-satu-apk`
**Status:** Menunggu persetujuan pemilik

## 1. Ringkasan
Seorang pengguna gagal memasang APK. Penyebab yang paling mungkin: HP 32-bit mendapat file 64-bit. Yang berubah:

- **Satu file untuk semua HP.** APK universal (arm64-v8a dan armeabi-v7a, 25,6 MB) ditawarkan di tombol utama. File per jenis HP tetap ada sebagai tautan kecil (D-447).
- **Halaman "Cara pasang"** di `ridecomp.ai.id/pasang/`. HP kecil memutar enam langkahnya berulang, sekitar 30 detik. Bisa dijeda, dimundurkan, atau dilompati. Di bawahnya ada empat jawaban kalau gagal (D-449).
- **Pembuka landing page** sekarang HP yang bisa dipakai pengunjung: buka RideComp, mulai ride, geser ke peta, lap, jeda, simpan, lalu lihat riwayat (D-448).

Situs belum diunggah. Perubahannya tayang bersama rilis berikutnya.

## 2. Cara kerja
- Di HP Android, tombol unduh membuka halaman panduan di langkah 2, dan unduhannya dimulai dari sana. Alamat file disimpan di `sessionStorage`, dipakai sekali, dan hanya diterima kalau berasal dari GitHub Releases proyek ini. Di browser dalam aplikasi (TikTok, Instagram) tetap muncul petunjuk untuk membuka Chrome.
- Ride di HP contoh adalah simulasi putaran Kaliurang, 20 kali lebih cepat. Teksnya menyebut bahwa itu simulasi.
- HP contoh tidak menggambar apa pun selama tidak ada ride. Saat ride berjalan, angkanya diperbarui 4 kali sedetik dan petanya sekitar 30 kali sedetik. Di layar kecil peta di belakang teks tidak digerakkan.
- Animasi panduan berhenti saat tidak terlihat. Kalau HP disetel mengurangi gerakan, panduannya diam di satu langkah.

## 3. Perubahan
| File | Keterangan |
|---|---|
| `app/build.gradle.kts` | APK universal, tanpa kode untuk prosesor x86 |
| `site/phone.js`, `site/phone.css` | HP yang bisa dicoba |
| `site/install.html`, `site/install.js` | Halaman panduan |
| `site/start.js` | Bilah atas dan pemicu sepeda 3D, dipindah dari `opening.js` |
| `site/opening.js` | Dihapus |
| `site/build.py` | Membuat dua halaman. Panduan memakai warna dan huruf dari `page.html` |
| `site/check.mjs` | Uji baru: memakai kedua halaman seperti pengunjung, di ukuran HP dan laptop |
| `site/preview.mjs`, `docs/brand/` | Gambar pratinjau mengikuti pembuka baru |
| `scripts/release.py` | Mengisi dan memeriksa dua halaman |

Tidak ada dependency baru.

## 4. Hasil testing
- `node site/check.mjs <hasil build>`: lulus di 390 × 844 dan 1280 × 860. Halamannya dirusak di enam tempat, dan keenamnya ketahuan.
- Semua bagian halaman lama dan baru dibandingkan berdampingan di dua ukuran. Yang berbeda hanya bagian unduh dan isi roadmap.
- Sentuhan, usapan, keyboard, dan bahasa Inggris dicoba di Chrome. Tidak ada galat dan tidak ada geseran ke samping.
- APK universal: ktlint, detekt, dan lint lulus. Sertifikatnya sama, selaras 16 KB, dan terpasang menimpa 0.14.0 arm64 di emulator Android 17.
- `/code-review`: 4 temuan kecil, tidak ada yang mengubah kode ([BUGS](BUGS.md) R1 sampai R4).
- **Belum diuji:** HP 32-bit, HP sungguhan untuk kedua halaman, dan unduhan sungguhan dari GitHub lewat halaman panduan. Di uji, filenya dijawab oleh skrip.

## 5. Keamanan
- Tidak ada data pengunjung yang dikirim. `sessionStorage` hanya berisi alamat file APK.
- Panduan meminta izin "Izinkan dari sumber ini" hanya untuk Chrome, dan menyarankan "Hanya kali ini" kalau pilihannya ada.

## 6. Saat rilis
- `scripts/release.py isi` mengisi versi dan ukuran di kedua halaman.
- Jalankan `node site/check.mjs <checkout gh-pages>` sebelum mengunggah.
- Hapus 13 gambar pesepeda lama di `img/` pada `gh-pages` (172 KB). `img/rider-s.webp` masih dipakai.

## 7. Batas
- Tulisan dialog di panduan mengikuti Android 17 dan Chrome. Merek lain bisa sedikit berbeda.
- Perangkat berprosesor Intel tetap tidak didukung, sama seperti sebelumnya.
- Penyebab kegagalan di HP pelapor belum terbukti ([BUGS](BUGS.md) 1).
