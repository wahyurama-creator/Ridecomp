# Bugs — T22.2: Garasi sepeda + pengingat servis

Temuan dari `/code-review medium` atas implementasi T22.2, sebelum merge.

1. **[fixed]** Panggilan `checkComponentServiceDue()` bisa terpotong karena dijalankan setelah
   `stopRide()`, yang memicu `stopSelf()` → `onDestroy()` → scope coroutine service dibatalkan.
   Diperbaiki: panggilan dipindah ke sebelum `stopRide()` di `RecordingService.perform()`.
2. **[fixed]** `notifiedDue` ditulis `true` sebelum notifikasi dipastikan tampil (hilang diam-diam
   kalau izin notifikasi mati). Diperbaiki: dipecah jadi `FindDueComponentsUseCase` (baca) +
   `MarkComponentsNotifiedUseCase` (tulis, hanya dipanggil setelah `ComponentServiceNotifier.show()`
   mengembalikan `true`).
3. **[fixed]** Tombol inline "Sudah diganti" di baris komponen langsung mengeksekusi
   `ReplaceComponentUseCase` tanpa konfirmasi — risiko sentuhan tak sengaja menghapus riwayat
   keausan. Diperbaiki: alur event `AskReplaceComponent`/`ConfirmReplaceComponent`/
   `DismissReplaceComponent` + `ConfirmDialog` di `BikesScreen.kt`.
4. **[fixed]** `SaveComponentUseCase` selalu mereset `notifiedDue = false`, termasuk saat hanya
   mengganti nama (notifikasi akan muncul lagi padahal keausan tidak berubah). Diperbaiki:
   `notifiedDue` hanya direset bila `limitM`/`initialDistanceM`/`installedAtMs` berubah dari data
   tersimpan.
5. **[fixed, efek samping dari #2]** Race baca-ubah-tulis pada desain awal (`CheckComponentServiceUseCase`
   membaca snapshot `ComponentWear`, lalu menulis balik `BikeComponent` versi basi). Teratasi karena
   `MarkComponentsNotifiedUseCase` mengambil ulang tiap komponen segar via `repository.get(id)`
   tepat sebelum menyimpan.
6. **[fixed]** ID notifikasi tetap (`NOTIFICATION_ID` tunggal) membuat notifikasi dua sepeda berbeda
   saling menimpa. Diperbaiki: ID per-sepeda (`2002 + bikeId % 1000`).
   - **[wontfix]** String jenis komponen (`component_type_chain`, dst.) terduplikasi antara
     `:platform` dan `:feature-ride` karena `:platform` tidak boleh bergantung pada `:feature-ride`
     (ARCH-02). Diterima sebagai trade-off arsitektur, bukan bug perilaku.
7. **[fixed]** Teks notifikasi ("… reached its service limit.") tidak konsisten dengan label UI
   ("Past the limit"). Diperbaiki: disamakan jadi "… is past its service limit." (EN); teks Indonesia
   sudah konsisten sejak awal.

## Putaran review kedua (sebelum diterima pemilik)

8. **[fixed]** `deps.checkComponentServiceDue()` dipanggil tanpa try/catch sebelum `stopRide()`;
   exception dari situ (DB/notifikasi) akan melompati `stopRide()` dan meninggalkan foreground
   service + wakelock aktif tanpa sesi. Diperbaiki: try/catch dipindah ke dalam
   `ComponentServiceCheck.invoke()` (bukan di `RecordingService`, agar tidak mendorong class itu
   lewat ambang detekt `LargeClass`), menelan `Exception` (bukan `CancellationException`) dan
   mencatat ke `Logger` yang sudah diinjeksi.
9. **[fixed]** `show()` hanya mengecek `NotificationManagerCompat.areNotificationsEnabled()`
   (level aplikasi), bukan level channel — kalau channel "Servis sepeda" dimatikan sendiri oleh
   pengguna, notifikasi gagal tampil tapi `notifiedDue` tetap ditandai `true` (hilang permanen).
   Diperbaiki: `show()` juga mengecek `NotificationManager.getNotificationChannel(...).importance`.
10. **[fixed, nit]** ID notifikasi `2002 + bikeId % 1000` bisa tabrakan untuk sepeda dengan id
    berbeda kelipatan 1000. Diperbaiki: pakai `bikeId.hashCode()`.
11. **[fixed, nit]** `MarkComponentsNotifiedUseCase` baca-ubah-tulis seluruh baris komponen
    (race kalau pengguna sedang mengedit komponen yang sama). Diperbaiki: `BikeComponentDao`
    dapat method `markNotified(ids)` yang `UPDATE` hanya kolom `notified_due`.

Temuan lain dari review kedua (`RouteUseCases.kt`, `ReminderScheduler.kt`, `LightReminder.kt`,
`SettingsMappers.kt`, `AndroidManifest.xml` tile) di luar scope diff T22.2 (bug pre-existing dari
task Fase 21/T22.1 yang sudah di-merge ke `main`) — tidak disentuh di sini.

## Belum diuji (bukan bug, keterbatasan lingkungan)
- Notifikasi sistem setelah ride sungguhan tersimpan belum diuji end-to-end di perangkat fisik:
  butuh ride GPS nyata yang menempuh jarak melebihi batas komponen. Device uji (RMX3830) tidak
  punya app mock-location, dan pemilik memilih untuk tidak menginstal tooling tambahan untuk ini
  sekarang. Logika pemicunya sudah diverifikasi lewat unit test dan pembacaan kode. Lihat
  `REPORT.md` §6 dan §10 untuk cara pemilik menguji sendiri.
