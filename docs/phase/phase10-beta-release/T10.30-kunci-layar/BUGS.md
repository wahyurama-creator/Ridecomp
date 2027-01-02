# Bugs — T10.30

| # | Temuan | Sumber | Status |
|---|---|---|---|
| 1 | Uji sentuh tidak bisa jalan di Android 17 (`NoSuchMethodException: InputManager.getInstance`) | Uji di emulator | fixed di `:feature-ride` dengan Espresso 3.7.0. `:ui-common` dan `:feature-training` masih terkena ([T39.3](../../phase39-event-aplikasi/T39.3-halaman-badge/BUGS.md) nomor 2), perbaikannya satu baris yang sama |
