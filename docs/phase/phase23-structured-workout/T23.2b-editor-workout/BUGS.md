# Bugs — T23.2b: UI daftar & editor workout

Semua ditemukan sebelum merge, dari uji emulator dan `/code-review medium` (2026-12-22).

1. **[fixed]** Ketuk dua kali cepat pada Tutup/Simpan mengirim `Close` dua kali dan ikut menutup daftar workout.
   Diperbaiki: `isClosed` di `WorkoutEditorViewModel` + test.
2. **[fixed]** Sheet step: pesan error ada di bawah kolom dan tertutup keyboard, jadi "Simpan step" terasa tidak
   merespons. Diperbaiki: `PinnedErrors` di atas tombol, di luar area scroll. Terbukti di emulator.
3. **[fixed]** Editor: pesan error simpan bisa berada di luar layar pada workout panjang. Diperbaiki: pesan dipasang
   di bawah top bar, diumumkan TalkBack (live region).
4. **[fixed]** Step jarak berubah diam-diam saat dibuka lalu disimpan (125 m → 0,13 km → 130 m), juga kecepatan
   setelah ganti satuan. Diperbaiki: jarak 3 desimal, angka yang tidak disentuh memakai nilai asli + test.
5. **[fixed]** Zona di editor tidak ikut berubah setelah FTP/HR maks diisi di profil, padahal sheet menyuruh ke sana.
   Diperbaiki: profil & satuan diamati terus + test.
6. **[fixed]** Ketuk dua kali pada kartu workout bisa membuka dua editor bertumpuk. Diperbaiki: `launchSingleTop`.
7. **[fixed]** Kartu saran coach dihitung sekali saja, bisa basi keesokan harinya. Diperbaiki: dimuat ulang tiap layar
   tampil (`WorkoutsUiEvent.Refresh`) + test.
8. **[fixed]** Item bisa tersangkut di posisi drag bila jumlah item berubah saat drag. Diperbaiki: `finally` di
   `ReorderableColumn`. Tidak direproduksi di perangkat.
9. **[fixed]** Header blok ulangi tidak bisa difokus TalkBack, jadi aksi pindah naik/turun tak terjangkau. Diperbaiki:
   semantics digabung. **Belum dicoba dengan TalkBack menyala.**
10. **[fixed]** Preview kosong/error belum ada (UI-06); pemisah teks dan `columns = 2` belum jadi konstanta.
11. **[fixed]** Daftar tidak ikut bergulir saat drag mencapai tepi layar (semula wontfix, diminta pemilik untuk
    diperbaiki). Diperbaiki: `ReorderScroll`/`edgeScroll` + test. Terbukti di emulator 360×640 dp, dua arah.

## Code review ronde 2 (2026-12-22, atas commit `c187ade`)

12. **[fixed]** Workout yang baru dihapus bisa muncul lagi bila Simpan diketuk saat penghapusan berjalan. Diperbaiki:
    `isBusy` menolak semua event selama simpan/hapus + test.
13. **[fixed]** Perubahan yang diketik setelah menekan Simpan hilang tanpa peringatan. Diperbaiki: sama seperti #12 + test.
14. **[fixed]** Angka non-Latin (mis. Arab) diterima kolom tapi tidak pernah bisa disimpan. Diperbaiki: `numberInput`
    mengubahnya ke 0–9 + test.
15. **[fixed]** Pesan error step tidak menyebut batas maksimal. Diperbaiki di `id` dan `en`, angkanya dari `WorkoutConfig`.
16. **[fixed]** Total dan target zona dihitung di Composable. Dipindah ke `SummarizeWorkoutUseCase` dan
    `ListZoneTargetsUseCase`, hasilnya lewat UI state + test.
17. **[fixed]** Beberapa fungsi melebihi batas KT-05 (panjang/parameter). Dipecah.
18. **[fixed]** Komentar `WorkoutIssue.messageRes()` tidak sesuai perilaku.
19. **[fixed]** Jarak step tampil dibulatkan (125 m → "0,13 km"). Diperbaiki: `UnitFormatter.plannedDistance` sampai
    1 meter + test.
