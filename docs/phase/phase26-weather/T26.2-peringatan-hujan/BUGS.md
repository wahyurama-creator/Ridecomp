# BUGS — T26.2

| ID | Temuan | Asal | Status |
|---|---|---|---|
| B1 | Peringatan bisa muncul saat istirahat dari ramalan berjam-jam lalu, lalu tidak muncul lagi | review | fixed: hanya saat bersepeda; ramalan lama hanya dipakai bila tidak ada yang lebih baru |
| B2 | Jam hujan yang hampir habis memakai satu-satunya peringatan | review | fixed: sisa < 10 menit dilewati |
| B3 | Jam HP yang dimundurkan menghentikan pemeriksaan | review | fixed |
| B4 | Baterai ≤ 20%: ramalan yang masih berlaku ikut diabaikan setelah satu jam (akibat B1) | review ulang | fixed |
| B5 | Ramalan pra-ride yang hampir sejam membuat celah sampai 15 menit | review ulang | fixed: diminta lagi tepat setelah berumur satu jam |
| B6 | Banner yang sudah muncul hilang selama berhenti | review ketiga | fixed: bertahan selama berhenti, lalu 10 detik setelah jalan lagi |
| B7 | Ketukan ganda di pengingat lain membuang peringatan yang mengantre; berlaku juga untuk pengingat lampu (T21.3) | review ketiga | fixed di `OneShotBanner` untuk keduanya |
| B8 | Layar tidak meredup selama jeda bila peringatan sedang menunggu (akibat B6), boros baterai | review keempat | fixed, ada test-nya |
| B9 | Setelah istirahat panjang, peringatan menyebut jam yang sudah lewat | review keempat | fixed: peringatan dibuang, hujan berikutnya bisa diberitahukan |
| B10 | Ride yang dimulai dengan baterai ≤ 20% tidak mendapat peringatan walau ramalannya sudah tersimpan | review keempat | fixed: ramalan tersimpan dipakai tanpa internet |
| B11 | Peringatan dibuang karena istirahat panjang (B9), lalu app dimatikan sistem: hujan berikutnya di ride itu tidak diberitahukan | review kelima | wontfix: jarang, rekaman tidak terpengaruh, dan perbaikannya butuh jenis event baru di data ride |
