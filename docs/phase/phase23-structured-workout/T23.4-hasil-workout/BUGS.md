# Bugs — T23.4: Hasil workout vs rencana

Semua ditemukan sebelum merge (2026-12-23).

## Uji emulator

1. **[fixed]** Nilai "Aktual" bertentangan dengan persentasenya (38,9 km/h padahal 100% di target 19,8–25,2). Rata-rata lap ikut
   menghitung jarak dari lompatan GPS. Diperbaiki: dihitung dari detik yang sama dengan persentasenya + test.
2. **[fixed]** Layar 320 dp: "km/h" patah di tengah dan keterangan step terpotong baris. Diperbaiki.

## Laporan pemilik

3. **[fixed]** Banner satu baris di layar ride ("Sebentar lagi: Interval …"): ikon dan teks tidak di tengah. Isinya lebih pendek
   dari tinggi minimum banner dan menempel ke atas. Diperbaiki di `AlertBanner`, jadi berlaku untuk semua banner.

## Code review (`/code-review medium`)

4. **[fixed]** Bila lap satu step gagal tersimpan, detiknya dihitung ke step berikutnya. Diperbaiki: detik itu tidak masuk step
   mana pun + test.
5. **[fixed]** Rekaman yang macet lebih dari 5 detik di dalam jeda sebelum auto-pause membuat waktu berdiri dihitung sebagai di
   bawah target. Diperbaiki + test.
6. **[fixed]** Workout yang ditinggal setelah pemanasan bisa tampil "100%" tanpa petunjuk. Diperbaiki: jumlah step selesai
   ("1/6 step selesai") ikut tampil di kartu dan di halaman hasil.

## Di luar task ini

7. **[open]** LeakCanary di emulator menampilkan satu kebocoran `TextToSpeech$Connection` dari sesi sebelum task ini. Asalnya belum
   ditelusuri; `VoiceAnnouncer.shutdown()` memanggil `TextToSpeech.shutdown()`.
