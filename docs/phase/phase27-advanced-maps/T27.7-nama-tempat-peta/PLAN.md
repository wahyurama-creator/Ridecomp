---
Phase: phase27-advanced-maps
Status: in-progress
Depends on: T27.4, T27.6
Related: D-129, D-258, D-271, D-272, D-273
---

# Rencana — T27.7: Nama daerah dan tempat di peta

> **Untuk agent:** kerjakan per tugas dengan superpowers:executing-plans atau superpowers:subagent-driven-development.

**Tujuan:** peta menampilkan nama daerah, jalan, dan tempat, online dan offline, dengan jumlah sesuai kemampuan HP.

**Arsitektur:** file tempat `places-<id>.pmtiles` per provinsi menjadi jenis paket ketiga, mengikuti pola data tanjakan (T27.3b, T27.4).
`OfflineMapStyle` mendapat lapisan teks dari `MapLabelStyle`. Tingkat detail dan daftar file dibaca sekali saat peta dibuka, lewat
`LocalMapLabels` dari `MainActivity`, jadi ViewModel peta tidak berubah.

**Alat:** Kotlin, Compose, MapLibre 13.7.1 (sudah ada). Di Mac: Python 3, DuckDB (venv), CLI `pmtiles`.

**Rancangan:** [DESIGN.md](DESIGN.md)

**Urutan:** Task 1, 2, 3, **5, 4**, 6, 7. Task 4 memakai `PlacePackRepository` dari Task 5.

## Batasan umum
- Tidak ada dependency baru di app. Alat Mac dihapus setelah selesai.
- Batas keyakinan Overture 0,8; bengkel sepeda, bengkel motor, dan tambal ban 0,65.
- Tingkat otomatis (D-273): RAM ≤ 3 GB Mati (hanya nama daerah). Di atas 3 GB Ringan (D-274). Nama tingkat `OFF` di layar: "Nama daerah". Hemat baterai menurunkan
  Otomatis satu tingkat; ≤ 3 GB tetap Mati.
- Rute, jejak, dan posisi selalu di atas teks dan ikon.
- `RouteSnapshot` (Riwayat, kartu bagikan) tidak menampilkan teks.
- Semua teks UI di `values` (en) dan `values-in`.
- Unggah ke GitHub hanya setelah pemilik mengizinkan.
- Setiap tugas ditutup dengan `./gradlew ktlintCheck detekt lint test koverVerify` lulus, lalu commit.

## Yang paling mungkin merugikan pengguna
1. Nama dengan huruf di luar font (Jawa, Arab, emoji) membuat nama lain di kotak yang sama ikut hilang. Harapan: hanya huruf itu yang kosong. (Tugas 2)
2. Online di luar provinsi yang filenya sudah diunduh. Harapan: tempat dari peta online tetap tampil. (Tugas 2)
3. Dua cabang bernama sama yang berdekatan dianggap dobel. Harapan: keduanya tetap ada. (Tugas 1)
4. Pengguna lama yang sudah punya peta, batas peta offline hampir penuh. Harapan: hanya file tempat yang diunduh, peta lama tidak hilang. (Tugas 5)
5. File tempat rusak atau terpotong. Harapan: ditolak, peta tetap terbuka. (Tugas 5)

## File
| File | Isi |
|---|---|
| `scripts/places/build-places`, `places.py`, `test_places.py`, `README.md` | Buat, periksa, indeks, unggah file tempat |
| `core/.../engine/map/MapDetail.kt` | Pilihan, tingkat, aturan RAM |
| `core/.../engine/map/MapLabels.kt` | `PlacePack`, `MapLabels` |
| `core/.../usecase/MapLabelUseCases.kt` | Baca label, saran, simpan pilihan |
| `ui-common/.../map/MapLabelStyle.kt`, `MapLabelIcons.kt` | Lapisan teks dan ikon |
| `ui-common/src/main/assets/fonts/` | Noto Sans Regular dan Bold |
| `platform/.../map/AndroidPlacePackStore.kt` | File di `files/places` |
| `app/src/main/assets/places/regions.json` | Indeks 38 provinsi |

## Task 1 — Pembuat file tempat
**Hasil:** `places.py` dengan `normalize(name) -> str`, `is_same(a: Place, b: Place) -> bool`, `classify(source, tags_or_category, name) -> (tier, rank, kind) | None`,
`merge(osm, overture) -> list[Place]`, `encode_tile(places) -> bytes`. `Place = (name, kind, tier, rank, lon, lat, confidence)`.
Layer di file: `places` (satu layer sejak pengukuran Task 3, sebelumnya `places_1` sampai `places_3`), urut `rank`; atribut `name`, `kind`, `rank`; zoom 14 saja.

`kind`: `bike, repair, shop, worship_muslim, worship_christian, worship_other, fuel, health, car_repair, food, school, lodging, money, park, other`.

| Lapis | rank | Isi |
|---|---|---|
| 1 | 0 | `bike`: OSM `shop=bicycle`, `amenity=bicycle_repair_station`; Overture `bike_store`, `bike_repair_maintenance` |
| 1 | 1 | `repair`: OSM `motorcycle_repair`, `tyres`, `amenity=compressed_air`; Overture `motorcycle_repair`, `tire_dealer_and_repair`, `tire_shop`; nama memuat "tambal ban" |
| 1 | 2 | minimarket, tempat ibadah, SPBU, rumah sakit dan klinik |
| 1 | 3 | `car_repair` |
| 2 | 4 | makanan, sekolah, penginapan, bank dan ATM, apotek, pasar, taman, polisi, stasiun |
| 3 | 5 | lainnya |

Aturan dobel (sumber berbeda atau sesama Overture; OSM menang, lalu keyakinan tertinggi):
- nama sama setelah `normalize`, jarak ≤ 150 m; atau
- `kind` sama, ≤ 100 m, kemiripan ≥ 0,85 atau nama pendek (≥ 2 kata) termuat utuh di nama panjang; atau
- `kind` sama, ≤ 60 m, nama pendek satu kata dan menjadi kata pertama nama panjang.
- Dua tempat OSM tidak pernah digabung kecuali nama sama dan ≤ 40 m.

- [ ] Tulis test (`python3 -m unittest scripts/places/test_places.py`), pastikan gagal:
```python
assertTrue(same("KFC", "KFC Blok M", kind="food", m=50))
assertTrue(same("Gereja Katolik Santo Bartolomeus", "Gereja Katolik St. Bartolomeus", kind="worship_christian", m=80))
assertFalse(same("Rawamangun", "SCT Rawamangun Jakarta Timur", kind="other", m=30))
assertFalse(same("Kebayoran", "Ken Sogil Kebayoran", kind="food", m=30))
assertEqual(2, len(merge(osm=[indomaret(0), indomaret(120)], overture=[])))   # cabang berdekatan
assertEqual((1, 0, "bike"), classify("overture", "bike_store", "Aina Bike"))
assertEqual((1, 1, "repair"), classify("overture", "bike_store", "PAL Motor"))
assertEqual((1, 1, "repair"), classify("osm", {}, "Tambal Ban Pak Jo"))
assertIsNone(classify("osm", {"barrier": "gate"}, "Gerbang A"))
assertEqual([], merge(osm=[], overture=[cafe(confidence=0.79)]))
assertEqual(1, len(merge(osm=[], overture=[bike(confidence=0.65)])))
```
- [ ] Implementasikan sampai lulus. Titik bangunan = rata-rata semua sudutnya. Nama dipotong di 60 karakter.
- [ ] Tambahkan perintah `build [--only ID..]`, `index --release TAG`, `upload --release TAG` dengan gaya `scripts/maps/build-regions` (konfirmasi "yes", SHA-256, `pmtiles verify`). ID dan nama file berawalan `places-`.
- [ ] Buat Jakarta dan Papua. Lulus bila: file < 5 MB, ada `bike` dan `repair` di Jakarta, 50 pasangan dobel acak dibaca dan paling banyak 2 salah.
- [ ] Commit `feat(T27.7): pembuat file tempat per provinsi`.

## Task 2 — Nama dan ikon di gaya peta
**Hasil:**
```kotlin
enum class MapDetail { OFF, LIGHT, MEDIUM, FULL }
data class PlacePack(override val name: String, override val sizeBytes: Long, val path: String, val bounds: MapBounds) : StoredPack
data class MapLabels(val detail: MapDetail, val packs: List<PlacePack>)
val LocalMapLabels = staticCompositionLocalOf<(suspend () -> MapLabels)?> { null }
fun OfflineMapStyle.json(..., labels: MapLabels? = null): String   // null = tanpa teks
```
Urutan lapisan, bawah ke atas (D-272): peta, bangunan 3D, tempat lainnya dan umum, jalan kecil, tempat penting, rute dan jejak, jalan besar, desa, kecamatan,
kota, lalu posisi.
Sumber nama: online `place`, `transportation_name`, `poi`; paket peta `places`, `roads`, `pois`. Zoom awal: kota 3, kecamatan 8, desa 12, jalan 13 (jalan kecil di Ringan 16), tempat
penting 14, umum 15, lainnya 16.
Tempat dari peta online dan paket peta memakai filter `["!", ["within", …]]` atas kotak semua `PlacePack`, supaya tidak dobel.

- [ ] Tulis `MapLabelStyleTest`, pastikan gagal. JSON dibaca sebagai objek, lalu diperiksa:
  `labels = null` tanpa lapisan `text-field`; `OFF` hanya nama daerah; `LIGHT` memakai satu lapisan tempat penting per file, jalan besar, dan jalan kecil
  mulai zoom 16; `MEDIUM` dan `FULL` menambah satu lapisan per file untuk tempat umum dan lainnya; hanya jalan besar dan daerah yang di atas garis rute;
  tidak ada `symbol-sort-key`; filter `within` ada hanya bila `packs` tidak kosong; path dengan tanda kutip tetap JSON sah.
- [ ] Tambahkan font Noto Sans (OFL 1.1) di `asset://fonts/{fontstack}/{range}.pbf`: rentang 0–255, 256–511, 7680–7935, 8192–8447. Rentang lain berupa file kosong supaya huruf asing tidak menahan label lain.
- [ ] Implementasikan `MapLabelStyle` dan ikon sesuai [mockup](mockup.png), ditambah ikon kunci pas untuk `bike` dan `repair`; warna masuk `MapColors`, kontras teks ≥ 4,5:1 diuji di `ThemeContrastTest`.
- [ ] Pasang di `RouteMap`, `RouteMapDetail`, `RoutePlannerMap`: panggil `LocalMapLabels` sekali saat dibuka, gaya dibuat setelah hasilnya ada. `RouteSnapshot` tetap `null`.
- [ ] Cek di emulator dengan penyedia sementara (tidak di-commit) dan file Jakarta: nama beraksara Jawa dan Arab tidak menghilangkan nama lain; di Bogor saat online tempat tetap tampil.
- [ ] Commit `feat(T27.7): nama daerah, jalan, dan tempat di peta`.

## Task 3 — Ukur kelancaran (gerbang)
- [ ] Build release, emulator RAM 3 GB, file Jakarta, geser peta di Blok M 60 detik, 3 kali untuk tiap tingkat. Catat frame tersendat (`dumpsys gfxinfo`) dan memori (`dumpsys meminfo`).
- [ ] Gerbang untuk tingkat awal HP lemah (D-273): Mati dibanding peta tanpa nama, frame tersendat naik ≤ 2 poin persen dan memori naik ≤ 40 MB.
  Ringan, Sedang, dan Lengkap tetap diukur dan dilaporkan apa adanya.
- [ ] Bila gagal: cari penyebabnya dengan pengukuran, perbaiki gaya peta, ukur lagi. Membatasi jumlah tempat tidak menolong di tingkat Ringan. Hasil ditulis di
  `EVALUATION.md` dan dilaporkan ke pemilik sebelum Tugas 4.

## Task 4 — Tingkat otomatis dan pilihan pengguna
**Hasil:**
```kotlin
enum class MapDetailChoice { AUTO, LIGHT, MEDIUM, FULL, OFF }
object MapDetailRule {
    fun nominalRamGb(totalBytes: Long): Int                       // dibulatkan ke atas
    fun recommended(ramGb: Int): MapDetail
    fun resolve(choice: MapDetailChoice, ramGb: Int, isPowerSaveOn: Boolean): MapDetail
}
interface DeviceCapabilitySource { fun totalRamBytes(): Long; fun isPowerSaveOn(): Boolean }
data class MapDetailAdvice(val ramGb: Int, val detail: MapDetail)
class GetMapLabelsUseCase { suspend operator fun invoke(): MapLabels }
class GetMapDetailAdviceUseCase { operator fun invoke(): MapDetailAdvice }
class SetMapDetailUseCase { suspend operator fun invoke(choice: MapDetailChoice) }
```
`RideSettings.mapDetail` default `AUTO`, kunci `SettingsKeys.MAP_DETAIL`. Tanpa migrasi DB.

- [ ] Test, pastikan gagal: 2,8 GiB → 3 → `OFF`; `AUTO` + 3 GB + hemat baterai → `OFF`; `LIGHT` + 3 GB → `LIGHT`; pembulatan 3,7 GiB → 4, 5,5 GiB → 6, 7,4 GiB → 8 (semuanya `LIGHT`; `AUTO` saat hemat baterai → `OFF`); `FULL` + 3 GB + hemat baterai → `FULL`; nilai setelan tak dikenal → `AUTO`.
- [ ] Implementasikan. `AndroidDeviceCapabilitySource` di `platform/.../device/DeviceSources.kt` memakai `ActivityManager.MemoryInfo.totalMem` dan `PowerManager.isPowerSaveMode`, dibaca sesaat tanpa listener.
- [ ] Bagian Setelan di `OfflineMapsScreen` sesuai mockup. (Diganti Task 4b: halaman "Detail peta", D-275.) Teks saran: "HP ini: RAM %1$d GB. Cocok dengan %2$s. Kamu tetap bisa mencoba yang lain." Tingkat di atas saran: "Peta bisa tersendat di HP ini". Keterangan Ringan menyebut bengkel paling depan. Test ViewModel: saran tampil, pilihan tersimpan, `FULL` bisa dipilih di HP 3 GB.
- [ ] `MainActivity` menyediakan `LocalMapLabels` dari `GetMapLabelsUseCase`. Commit `feat(T27.7): tingkat detail tempat sesuai HP`.

- [x] Task 4c: aplikasi menawarkan tingkat lebih ringan saat peta tersendat, dan peta yang terbuka langsung mengikuti pilihan (D-276). Ukurannya di EVALUATION, pengukuran keempat.

## Task 5 — Unduh bersama peta provinsi
**Hasil:** `enum class MapPackKind { MAP, CLIMBS, PLACES }`, `MapPackFile.kind` (menggantikan `isElevation`; awalan `places-` = `PLACES`),
`interface PlacePackRepository : PackRepository { override fun observeAll(): Flow<List<PlacePack>> }`, `ObservePlaceRegionsUseCase`,
`Province.places: MapRegionState?` (daftar kota yang sekarang bernama `places` menjadi `cities`), `Province.pair(maps, climbs, places)`.

- [ ] Test, pastikan gagal: `MAP` dan `MAP_AND_CLIMBS` ikut membawa file tempat, `CLIMBS` tidak; provinsi dengan peta terpasang menawarkan file tempat saja di `nextDownload`; `MapLimitCheck` ikut menghitung file tempat, dan saat penuh unduhan gagal `TOTAL_LIMIT` tanpa menghapus peta; hapus provinsi menghapus ketiganya; indeks tempat kosong berperilaku seperti sekarang.
- [ ] Implementasikan `AndroidPlacePackStore` menurut `AndroidElevationPackStore`: folder `files/places`, `adopt` hanya menerima `PmTilesHeader` sah, tidak ikut cadangan cloud. File yang headernya rusak tidak masuk `observeAll`. Hubungkan ke `AndroidMapPackDownloader`, `PlatformModule`, `UseCaseModule`, `AppModulesTest`.
- [ ] Layar Peta: provinsi lama menampilkan tombol unduh dengan ukuran file tempatnya. Commit `feat(T27.7): file tempat ikut unduhan provinsi`.

## Task 6 — Sumber, lisensi, dokumen
- [ ] Tambahkan "Overture Maps Foundation" ke atribusi peta bila `packs` tidak kosong. Halaman Lisensi: Overture (CDLA-Permissive-2.0, Apache-2.0, CC0) dan Noto Sans (OFL 1.1).
- [ ] Perbarui `core/12-FEATURE-SPECS.md` §7.2, teks panduan peta (en dan id), `core/09` bila ada resource baru, threat model di `core/11` untuk file tempat. Commit `docs(T27.7): sumber data dan lisensi`.

## Task 7 — 38 provinsi, uji akhir, laporan
- [ ] Buat 38 file. Laporkan ukuran total, yang terbesar, dan jumlah bengkel per provinsi ke pemilik. **Minta izin unggah.**
- [ ] Setelah diizinkan: `upload --release places-YYYY-MM`, unduh ulang dan cocokkan SHA-256, lalu `index`.
- [ ] Uji emulator: pasang dari versi 0.12.0 dengan peta Jakarta lalu unduh file tempat; online; mode pesawat; ride simulasi; ketiga tingkat; tema gelap dan terang; 320 dp dengan huruf 1,3×; file dirusak lewat `adb`; StrictMode dan LeakCanary bersih.
- [ ] Ulangi pengukuran Tugas 3 dengan file akhir. Bandingkan ukuran APK sebelum dan sesudah.
- [ ] Hapus DuckDB, `pmtiles`, dan data mentah dari Mac. Tulis `REPORT.md`, `BUGS.md` bila ada temuan, perbarui STATUS dan MEMORY, minta diterima pemilik, baru merge ke `development`.

## Tidak dikerjakan
Kartu ajakan di Beranda tidak menawarkan file tempat ke pengguna lama. Mereka diberi tahu lewat catatan rilis dan tombol di layar Peta.
