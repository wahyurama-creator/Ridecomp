# Bugs — T21.2: ETA & jam sunset

## BUG-1: `SunCalculator.sunsetUtc` salah hari UTC di bujur jauh dari Greenwich
- **Status:** fixed
- **Ditemukan:** code review (`/code-review medium`), sebelum merge.
- **Deskripsi:** Hasil awal selalu memakai tanggal UTC yang sama dengan parameter `date`. Untuk lokasi
  jauh di barat Greenwich (mis. Honolulu, UTC-10), sunset malam hari sebenarnya jatuh di tanggal UTC
  *berikutnya* — hasil lama salah ~1 hari untuk kasus seperti ini (tidak berdampak ke kasus yang sudah
  diuji di perangkat: Jakarta, bujur ~107°, tidak termasuk kasus ekstrem ini).
- **Perbaikan:** `sunsetUtc` sekarang menghitung kandidat dengan hari formula asli, lalu mengecek tanggal
  "lokal" (berbasis bujur) dari hasilnya; bila tidak cocok dengan `date` yang diminta, dihitung ulang
  dengan hari ±1. Test baru `honolulu sunset lands on the evening of the requested local date` menangkap
  regresi ini.
- **Verifikasi:** unit test lulus; tidak diuji ulang di perangkat fisik (tidak mungkin pindah ke Hawaii)
  — cukup oleh unit test deterministik.
