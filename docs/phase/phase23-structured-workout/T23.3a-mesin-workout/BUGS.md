# Bugs — T23.3a: Mesin workout live

Semua ditemukan sebelum merge, dari uji emulator dan `/code-review medium` tiga ronde (2026-12-22).

## Code review ronde 1 (atas commit `db3d4aa`)

1. **[fixed]** Step setelah step sangat pendek (≤ 10 detik) tidak pernah disebut suara. Diperbaiki:
   `WorkoutStatus.isStepAnnounced` + test. Terbukti di emulator.
2. **[fixed]** App mati di layar ringkasan lalu ride dilanjutkan: step yang sedang jalan terlewat, karena lap penutup
   dihitung sebagai step selesai. Diperbaiki: lap yang ditutup FINISH dibuka lagi saat pulih + test. Terbukti di emulator.
3. **[fixed]** Setelah pulih dari crash, step waktu bisa berakhir terlalu cepat (pembulatan detik tiap lap menumpuk).
   Diperbaiki: detik lap dihitung dari jam ride, jadi jumlah lap = waktu gerak ride + test.
4. **[fixed]** Lap bisa bernilai waktu negatif bila step berganti tepat saat auto-pause menunggu. Lihat #9.
5. **[fixed]** JSON workout diurai untuk setiap ride di daftar riwayat. Diperbaiki: hanya di `ActivityRepository.get`.
6. **[fixed]** Suara Inggris "1 kilometers". Diperbaiki: plurals.

## Code review ronde 2 (atas perbaikan ronde 1)

7. **[fixed]** Lap yang dibuka lagi (#2) kehilangan kecepatan maksimum. Diperbaiki: ikut dipulihkan dari sampel + test.
8. **[fixed]** Penanda #2 semula menghitung event LAP, rapuh bila satu penulisan DB gagal. Diperbaiki: dibandingkan
   dengan waktu event STOP.
9. **[fixed]** Lap yang mulai saat auto-pause menunggu kehilangan beberapa detik pertama. Diperbaiki:
   `LapTracker.rewindTo` + test.
10. **[fixed]** Crash tepat setelah ganti lap bisa membuat jarak lap negatif (sudah ada sebelum fase ini). Diperbaiki:
    awal lap dibatasi total ride yang tersimpan + test.
11. **[fixed]** Suara "1 jam 0 menit" dan "1000 meter". Diperbaiki.

## Uji emulator

12. **[fixed]** Suara "1 menit 0 detik" dan "0,3 kilometer". Diperbaiki: "1 menit", "300 meter".

## Code review ronde 3 (atas perbaikan ronde 2)

13. **[fixed]** Lap yang berganti saat rider sudah berhenti: detik berhentinya terhitung di dua lap, jadi jumlah lap >
    waktu gerak ride. Diperbaiki: lap sebelumnya dikoreksi dan disimpan ulang (`RecorderOutput.correctedLap`) + test.
14. **[fixed]** Crash dua kali berturut-turut setelah ganti step bisa menggeser sisa step beberapa detik. Diperbaiki: total
    ride disimpan bersamaan dengan lap.
15. **[fixed]** Penanda lap FINISH bisa keliru bila jam HP mundur. Diperbaiki: dicocokkan dengan semua event STOP.

## Batasan yang diketahui

16. **[wontfix]** Setelah crash, satu detik data sensor di batas step waktu bisa ikut terhitung di lap berikutnya.
    Pengaruhnya satu sampel; rekaman per detik tetap benar.
