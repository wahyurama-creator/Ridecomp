---
Phase: phase39-event-aplikasi
Status: done
Depends on: -
Related: T39.3 (halaman Badge dan Paspor), T39.4 (setelah ride), T39.6 (Beranda, event, kartu share), T39.7 (misi)
---

# Feature Report — T39.1: Mockup badge, streak, dan event

**Tanggal:** 2027-01-01
**Branch:** `feature/T39.1-mockup-badge-event`
**Status:** Disetujui pemilik 2027-01-01

## 1. Ringkasan
38 layar di [canvas Fase 39](https://claude.ai/artifact/5Z6KQsMVqDBhEcWxFrATqi). Hanya desain dan dokumen, tidak ada kode aplikasi.

## 2. Layar
| Gambar | Isi | Dikerjakan di |
|---|---|---|
| [01](../mockup/01-streak.png) | Streak: angka di Beranda, lembar, layar setelah ride pertama, pengingat Sabtu | T39.3, T39.4, T39.6 |
| [02](../mockup/02-badge-paspor.png) | Halaman Badge gelap dan terang, jalan masuk dari Riwayat, detail badge, pilih misi, Paspor | T39.3, T39.7 |
| [03](../mockup/03-medali.png) | Semua bentuk medali | T39.3 |
| [04](../mockup/04-setelah-ride.png) | Medali terbuka, "Sedikit lagi", ringkasan setelah update, kartu share badge dan stempel | T39.4 |
| [05](../mockup/05-event.png) | Kartu event di Beranda, detailnya, kategori Event, tombol mematikan event | T39.6 |
| [06](../mockup/06-kartu-event.png) | Kartu Ramadan dan Lebaran, Story dan Kotak | T39.6, T39.8 |
| [07](../mockup/07-badge-daerah.png) | Badge daerah: daftar kota, halaman Semarang, badge yang belum didapat, setelah ride, kartu share | T39.10 |
| [08](../mockup/08-emblem.png) | Emblem Semarang dan contoh kota lain | T39.10 |
| [09](../mockup/09-widget-streak.png) | Streak di widget, tiga ukuran | T39.11 |
| [10](../mockup/10-bank-ide.png) | Hadiah badge emas dan rekap Senin | Bank ide (D-381) |

Bahan gambar untuk T39.3 dan T39.8 disimpan di repo: [gambar.py](../mockup/gambar.py) berisi bentuk medali, stempel, emblem daerah, lentera, dan ketupat sebagai path SVG; [indonesia.txt](../mockup/indonesia.txt) berisi garis pulau dari Natural Earth 50m (domain publik). Keduanya bukan bagian dari aplikasi.

## 3. Masukan pemilik
- Minta streak per minggu. Di versi pertama streak hanya satu kartu di halaman Badge. Sekarang ada empat layar sendiri (D-377).
- Menanyakan apa lagi yang bisa ditingkatkan, lalu minta mockup-nya. Streak di widget masuk fase ini (D-379), dua ide lain masuk bank ide (D-381).
- Minta badge untuk tempat ikonik di tiap daerah, contohnya Semarang. Tiap kota punya set badge sendiri (D-380).

## 4. Batas
- Angka, rute, dan jarak antarkota di mockup hanya contoh. Daftar kota dan km final dihitung di T39.2.
- Delapan tempat di Semarang dicari di internet. Gombel, Sigar Bencah, Trangkil, Simpang Lima, Tugu Muda, dan Kota Lama punya sumber yang menyebut pesepeda atau data tanjakannya. Gedong Songo dan Goa Kreo hanya ditemukan sebagai tempat wisata. Daftarnya belum dikoreksi pemilik.
- Animasi buka medali hanya perkiraan; yang sebenarnya dibuat dan diukur di T39.4.

## 5. Pengujian
Layar dirender di browser lokal dan diperiksa secara visual. Canvas di claude.ai tidak dibuka, karena browser tidak merespons, jadi tombol Play di layar "Buka medali" belum dicoba. Tidak ada build atau test, karena kode tidak berubah.
