---
Phase: phase26-weather
Status: menunggu keputusan pemilik
Depends on: -
Related: T26.1, T26.2, T26.3
---

# Evaluasi — T26.0: Penyedia data cuaca

**Tanggal:** 2026-12-24
**Status:** Evaluasi selesai, belum ada kode. Menunggu keputusan pemilik.

## 1. Rekomendasi
Pakai **Open-Meteo**. Tidak perlu akun, kunci, atau library baru, dan datanya kecil. Syaratnya: app tetap gratis, tanpa iklan
dan tanpa langganan.

**Yang perlu diputuskan pemilik:**
1. Setuju memakai Open-Meteo? Bila app nanti berbayar atau beriklan, perlu paket berbayar atau pindah penyedia.
2. Setuju perkiraan lokasi (dibulatkan ±1 km) dikirim ke Open-Meteo saat pengendara menyalakan fitur ini?

## 2. Perbandingan
| Penyedia | Kunci/akun | Batas gratis | Syarat | Catatan |
|---|---|---|---|---|
| **Open-Meteo** | Tidak | < 10.000 permintaan/hari, 5.000/jam, 600/menit | Hanya nonkomersial (tanpa iklan/langganan). Data CC BY 4.0, sumber wajib disebut. Tanpa jaminan layanan. | Hujan, peluang hujan, angin, dan hembusan per jam di titik mana pun |
| BMKG | Tidak | 60 permintaan/menit per IP | Sumber wajib ditampilkan. Ketentuan umumnya meminta pemakai API menghubungi PTSP BMKG. | Resmi untuk Indonesia, tetapi per kelurahan: app perlu tabel kode wilayah untuk mencari kelurahan dari posisi. |
| MET Norway | Tidak, tetapi wajib menyertakan nama app dan alamat kontak | Aturan pemakaian wajar | Simpan hasil minimal 3 jam di luar Nordik | Alamat kontak pemilik ikut terkirim dari setiap HP. |

Halaman resmi BMKG dan MET Norway menolak dibaca otomatis (403), jadi keterangannya berasal dari ringkasan hasil
pencarian dan perlu dibaca ulang bila salah satunya dipilih.

## 3. Uji singkat
Satu permintaan ramalan 6 jam untuk Yogyakarta (HTTPS, 24 Desember 2026 dini hari) dijawab dengan 693 byte dan memuat semua yang
dibutuhkan: peluang hujan, jumlah hujan, kode cuaca, angin, dan hembusan. Ketepatan ramalannya **tidak diuji**.

## 4. SUP-07
| Pertanyaan | Jawaban |
|---|---|
| Library baru | Tidak ada. OkHttp sudah dipakai app. |
| Izin baru | Tidak ada |
| Data yang dikirim | Lintang dan bujur dibulatkan 2 desimal (±1 km), serta alamat IP seperti permintaan internet lain |
| Data yang disimpan | Satu ramalan terakhir di HP, dihapus setelah lewat |
| Rahasia | Tidak ada |
| Bila layanan mati | Fitur diam; ride tidak terpengaruh |

## 5. Usulan perilaku (T26.1–T26.2)
- Mati secara default, dinyalakan di Setelan dengan penjelasan bahwa perkiraan lokasi dikirim.
- Ramalan diambil sekali di layar persiapan ride, paling sering sekali per jam. Selama ride tidak ada permintaan jaringan,
  sesuai batasan baterai.
- Peringatan paling banyak satu kali per ride untuk hujan yang diperkirakan dalam 1–2 jam. Slot bannernya bergantian dengan
  peringatan lain, sama seperti pengingat lampu (T21.3).
- "Data cuaca: Open-Meteo.com (CC BY 4.0)" tampil di layar yang memakainya.

## 6. Risiko
- Hujan tropis sangat lokal, jadi ramalan per jam bisa meleset. Teksnya harus berbunyi "mungkin hujan", bukan kepastian.
- Batas harian berlaku per alamat IP atau bisa berubah; dengan satu permintaan per ride, pemakaian per pengendara jauh di bawahnya.

## 7. Sumber
- [Syarat Open-Meteo](https://open-meteo.com/en/terms) (dibaca) · [Lisensi data](https://open-meteo.com/en/licence)
- [Data prakiraan BMKG](https://www.bmkg.go.id/data/prakiraan-cuaca) · [Ketentuan penggunaan BMKG](https://www.bmkg.go.id/ketentuan-penggunaan)
- [Syarat MET Norway](https://api.met.no/doc/TermsOfService) · [FAQ](https://docs.api.met.no/doc/FAQ)
