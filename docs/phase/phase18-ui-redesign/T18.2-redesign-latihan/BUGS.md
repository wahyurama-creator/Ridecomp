# BUGS — T18.2 (Fase 18, bagian kartu peta Rute/Riwayat, D-175)

## BUG-snapshotter-incorrect-context — StrictMode `IncorrectContextUse` dari `MapSnapshotter`
Status: open
Ditemukan di: T18.2 lanjutan (kartu peta snapshot, D-175); terlihat di logcat saat uji T19 (RMX3830, debug, 2026-12-11)
Tidak diperbaiki di Fase 19 (bukan lingkup).

### Gejala
Setiap snapshot kartu Riwayat/Rute selesai, StrictMode (debug) melaporkan
`IncorrectContextUseViolation: Tried to access the API:ViewConfiguration ... from a non-UI Context: RideCompApplication`.
Stack: `MapSnapshotter.createTextView` ← `getAttributionMeasure` ← `drawOverlay` ← `addOverlay` ← `onSnapshotReady`.

### Penyebab
`rememberRouteSnapshot` membuat `MapSnapshotter(context, ...)` dengan `context` dari `LocalContext`, tetapi MapLibre
menggambar overlay atribusi dengan `TextView` dari konteks aplikasi. `withAttribution(false)` dan `withLogo(false)`
sudah diset, namun jalur `addOverlay` tetap dipanggil di versi 13.7.1. Tidak crash, hanya temuan StrictMode debug.

### Rencana perbaikan (belum dikerjakan)
Cek apakah `MapSnapshotter` menerima konteks UI (Activity) tanpa leak (batalkan di `onDispose`), atau ajukan opsi lain
ke pemilik. Aturan proyek: temuan StrictMode = bug yang wajib diperbaiki; jadwalkan sebagai task terpisah.
