| # | Tanggal | Task | Keputusan | Alternatif | Alasan | Oleh |
|---|---|---|---|---|---|---|
| D-172 | 2026-12-10 | Fase: phase17-live-update-notification, Task: T17.1 | Tidak perlu menaikkan versi `androidx.core` untuk memakai `NotificationCompat.ProgressStyle` — catalog sudah terkunci di 1.19.1 (`core-ktx`), sedangkan `ProgressStyle` tersedia sejak 1.17.0. Dikonfirmasi dengan `javap` langsung atas `core-1.19.1.aar` di cache Gradle lokal. | Bump eksplisit ke versi terbaru untuk kepastian | Tidak ada manfaat, menambah risiko regresi dependency lain tanpa perlu; versi yang sudah terkunci sudah mencukupi syarat API | agent |

Rentang ini milik Fase 17 saja (belum tumpang tindih dengan fase lain).
