# Keputusan — Fase 29 (Analisis lanjutan)

→ [`docs/phase/phase29-advanced-analysis/`](../../phase/phase29-advanced-analysis/)

Kembali ke indeks: [`../DECISIONS.md`](../DECISIONS.md).

| # | Tanggal | Task | Keputusan | Alternatif | Alasan | Oleh |
|---|---|---|---|---|---|---|
| D-220 | 2026-12-23 | Fase 29 | Ghost hanya dari ride yang direkam dengan rute tersimpan yang sama; default yang tercepat, bisa diganti (1A). | Ride mana saja | Mencocokkan rekaman GPS mentah lebih rawan salah. Rekomendasi agent, disetujui pemilik. | pemilik |
| D-221 | 2026-12-23 | Fase 29 | Waktu berhenti tidak dihitung, untuk ride ini maupun ghost (2A). | Waktu total | Sama dengan hasil workout (D-217). | pemilik |
| D-222 | 2026-12-23 | Fase 29 | Perbandingan dua ride dibagi per km, ditambah segmen pribadi yang dilewati keduanya (3A). | Segmen pribadi saja | Tetap berguna tanpa segmen. | pemilik |
| D-223 | 2026-12-23 | Fase 29 | T29.3 dikerjakan di fase ini, paling akhir: selisih live di segmen memakai laju rekor yang sebenarnya, bukan rata-rata (4A). | Dilewati | Selisih sekarang bisa menyesatkan di segmen yang menanjak. | pemilik |
| D-224 | 2026-12-23 | T29.0 | Ghost juga tampil di halaman peta: penanda di garis rute sesuai posisinya, dengan selisih waktu di atas peta. | Hanya di halaman data | Pengendara melihat jarak ghost sambil navigasi. | pemilik |
| D-225 | 2026-12-23 | T29.0 | Pilihan ghost disembunyikan bila rute yang dipilih belum punya ride yang memenuhi syarat, termasuk untuk pengguna baru. Syaratnya: ride selesai, ber-GPS, di rute yang sama, dengan jarak minimal 95% dari rute. | Tampil tapi nonaktif | Tanpa riwayat tidak ada lawan. Batas 95% (keputusan agent) mencegah ride pendek menjadi yang "tercepat". | pemilik + agent |
| D-226 | 2026-12-23 | T29.1a | Ghost dibaca di latar setelah ride mulai, bukan sebelumnya. | Dibaca dulu, baru mulai | Ride panjang butuh waktu dibaca, dan tombol mulai tidak boleh tertahan. Selisih tetap dihitung dari titik pengendara masuk rute. | agent |
| D-227 | 2026-12-23 | T29.1a | Setelah app mati lalu pulih, selisih terakhir dipertahankan sampai posisi berikutnya. | Dihitung ulang dari awal | Waktu selama app mati tidak diketahui. Tanpa ini pengendara tampak lebih cepat dari sebenarnya. | agent |
| D-228 | 2026-12-23 | T29.1a | "Tercepat" dihitung dari waktu bergerak di rutenya saja, dan syarat 95% dihitung dari bagian rute yang dilewati. Hasilnya disimpan di `activities.route_moving_ms` (v16). | Waktu dan jarak seluruh ride | Perjalanan ke titik mulai tidak boleh mengubah urutan. Disimpan supaya ride panjang tidak dibaca ulang tiap kali daftar dibuka. | agent |
| D-229 | 2026-12-23 | T29.1b | Urutan halaman: workout, ghost, lalu halaman data. Strip ghost selalu ada di peta; di halaman data hanya di layar tinggi dan bila tidak ada strip workout. | Dua strip di semua halaman | Angka di halaman data harus tetap besar. Saat workout berjalan, targetnya lebih penting. | agent |
| D-230 | 2026-12-23 | T29.1b | "Lawan ghost" menyala secara default bila rute punya riwayat, dan kartunya tampil juga saat GPS mencari. | Mati secara default | Sesuai mockup 9.1. Pengendara selalu melihatnya sebelum mulai dan bisa mematikannya. | agent |
| D-231 | 2026-12-23 | T29.2 | Yang dibandingkan hanya bagian rute yang dilewati kedua ride. Pembanding adalah ride yang memenuhi syarat ghost (D-225). | Seluruh ride | Awal rekaman tidak pernah tepat sama, dan perjalanan ke rute tidak boleh ikut dihitung. | agent |
| D-232 | 2026-12-23 | T29.2 | Di layar perbandingan, waktu segmen pribadi tanpa waktu berhenti. Bila segmen dilewati lebih dari sekali, yang tercepat dipakai. | Waktu total seperti di halaman segmen | Mengikuti D-221, supaya semua angka di layar itu sejenis. Halaman segmen tetap memakai waktu total. | agent |
| D-233 | 2026-12-24 | T29.3 | Laju rekor di segmen diambil dari jarak tempuh dan waktu total ride rekornya, waktu berhenti ikut dihitung. Bila tidak terbaca, atau jarak tempuhnya beda lebih dari 10% atau 200 m dari panjang segmen, laju rekor dianggap rata seperti sebelumnya. | Dari posisi GPS di garis segmen | Waktu segmen memang waktu total. Posisi bisa cocok dengan dua tempat di segmen putar atau bolak-balik. | agent |
| D-234 | 2026-12-24 | T29.3 | Laju rekor dibaca di latar setelah ride mulai, satu per satu. Segmen yang sudah berjalan langsung memakainya begitu selesai dibaca. | Menunggu segmen berikutnya | Tombol mulai tidak tertahan (D-226). Selisih melompat sekali, tetapi sesudahnya benar. | agent |
