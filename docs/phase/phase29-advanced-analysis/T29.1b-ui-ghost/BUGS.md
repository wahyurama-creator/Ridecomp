# Bugs — T29.1b: UI ghost

## Uji emulator

1. **[fixed]** Penanda pengendara di garis rute tampil lonjong. Diperbaiki.
2. **[fixed]** Layar 320 dp dengan banner belok: label ghost menutupi pengendara di peta. Label kini disembunyikan bila peta
   lebih rendah dari 160 dp; selisih waktu tetap ada di strip.
3. **[fixed]** Kartu ghost ada di bawah layar saat GPS mencari di layar kecil. Kini di atas.

## `/code-review medium` ronde 1 (atas commit `ff827a2`)

4. **[fixed]** Halaman ghost yang datang saat pengendara sedang mengusap bisa menggeser halaman yang dilihat. Diperbaiki:
   halaman pager punya kunci tetap.
5. **[fixed]** Label ghost bisa menutupi tombol "Ke start" di layar sempit. Diperbaiki: keduanya dalam satu baris.
6. **[fixed]** "Mulai tanpa menunggu" memulai balapan yang belum pernah ditampilkan. Diperbaiki: kartu ghost tampil juga saat
   GPS mencari (D-230).
7. **[fixed]** Daftar "Pilih ghost" tertutup sendiri bila GPS melemah. Diperbaiki: daftar tidak lagi bergantung pada GPS, dan
   daftar pemeriksaan tetap tampil setelah GPS pernah siap.
