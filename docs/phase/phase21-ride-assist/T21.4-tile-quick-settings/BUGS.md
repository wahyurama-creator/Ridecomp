# Bugs — T21.4: Tile Quick Settings "Mulai ride"

Ditemukan lewat `/code-review medium`.

| # | Status | Berkas | Ringkasan | Perbaikan |
|---|---|---|---|---|
| 1 | fixed | `RideTileService.kt` | `onClick()` tidak cek `isLocked`; tile tidak membuka apa pun saat dipakai dari lock screen (system menolak membuka activity di atas keyguard tanpa `unlockAndRun`). | `onClick()` sekarang `if (isLocked) unlockAndRun { launch() } else launch()`. Diuji ulang di perangkat (tap normal tetap berfungsi); kondisi keyguard locked (`deviceLocked=1`) tidak bisa disimulasikan di HP uji (tanpa PIN/pola) — lihat REPORT §8b. |
| 2 | fixed | `RideTileService.kt` | `PendingIntent` tile berbagi request code (`WidgetConfig.REQUEST_START`) dengan widget; dengan `FLAG_UPDATE_CURRENT` keduanya bisa saling menimpa record yang sama. | Request code sendiri untuk tile (`REQUEST_TILE_START = 3`), terpisah dari `WidgetConfig`. |
| 3 | wontfix | `ReminderScheduler.kt` (`RideReminders.snooze`) | `snooze()` selalu memanggil `light.yieldSlot()` walau tidak ada reminder waktu/jarak yang aktif disnooze; bisa bikin banner lampu sempat hilang lalu muncul lagi (flicker), bukan hilang permanen. | Di luar scope T21.4 (tidak menyentuh kode tile); dicatat untuk task terpisah bila reminder scheduler direvisi. |
| 4 | wontfix | `SettingsMappers.kt` | `lightReminderMinutes` menerima Int apa pun (termasuk negatif/sangat besar) tanpa validasi terhadap `ReminderConfig.LIGHT_MINUTES_CHOICES`. | Di luar scope T21.4; perlu perbaikan terpisah di mapper setelan (fase pengingat lampu, T21.3). |
| 5 | wontfix | `RecordingSession.kt` | Event `REMINDER_LIGHT` baru persist tiap flush ~5 dtk; crash dalam jendela itu bisa bikin alert sekali-per-ride terpicu dua kali setelah recovery. | Di luar scope T21.4; risiko sudah ada sejak T21.3 (flush interval umum, bukan regresi task ini). |
