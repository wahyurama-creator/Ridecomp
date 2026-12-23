# Bugs — T29.2: Bandingkan dua ride

## `/code-review medium` ronde 1 (atas commit `5a656ad`)

1. **[fixed]** Kartu di detail ride masih menawarkan ride yang sudah dihapus dari layar lain. Diperbaiki: daftar dimuat ulang
   setiap kali layar tampil. Test: `detail no longer offers a ride deleted while another screen was open`.
2. **[fixed]** Waktu di tabel segmen menghitung waktu berhenti, sedangkan bagian lain tidak (D-221). Diperbaiki: waktu berhenti
   di dalam segmen dikurangkan (D-232). Test: `a stop inside a segment does not count…`.
