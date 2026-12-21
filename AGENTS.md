# AGENTS.md — Aturan Kerja SKD Master

Proyek ini adalah **SKD Master** (`id.projectLatihan.skdmaster`), aplikasi belajar dan simulasi SKD CPNS 2026 offline-first. Pemilik bukan ahli Android, jadi tulis laporan dalam Bahasa Indonesia sederhana.

## Dokumen Acuan Wajib
Sebelum melanjutkan pekerjaan di sesi baru atau yang terputus, WAJIB baca:
1. `docs/SPEC.md` — Spesifikasi lengkap produk, aturan SKD 2026, arsitektur, mesin dinamis, dan fase 0–11.
2. `docs/PLAN.md` — Audit toolchain, versi dependensi terverifikasi, risiko, dan rencana teknis.
3. `docs/PROGRESS.md` — Status terakhir, bukti gerbang, langkah berikutnya, dan asumsi.
4. `docs/UJI_MANUAL.md` — Langkah pengujian manual di perangkat bila tidak ada emulator/HP terhubung.

## Alur Kerja Berurutan (Fase 0–11)
Kerjakan fase 0 sampai 11 berurutan **tanpa menunggu persetujuan antar fase**. Jangan mengulang fase yang sudah lulus gerbang.

### Gerbang Wajib Setiap Fase
1. Build, unit test, dan lint sukses:
   - Windows PowerShell: `$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"; .\gradlew.bat assembleDebug testDebugUnitTest lintDebug`
2. Tinjau diff sendiri: pastikan tidak ada potensi crash, stub, state hilang saat rotasi, atau query DB di main thread.
3. Jika ada perangkat/emulator (`adb devices`), install, jalankan, cek Logcat, dan dokumentasikan. Jika tidak ada, tandai `BELUM DIUJI DI PERANGKAT` dan perbarui `docs/UJI_MANUAL.md`.
4. Perbarui `docs/PROGRESS.md` (selesai, bukti, langkah berikutnya, asumsi), lalu buat commit git.
5. Jangan mulai fase baru di atas fondasi yang gagal.

## Aturan Pengambilan Keputusan & Penanganan Masalah
- Hal ambigu: pilih opsi paling aman dan catat sebagai asumsi di `docs/PROGRESS.md`.
- **Jangan ubah** `applicationId`, versi AGP (`9.5.3`), Gradle (`9.6.0`), Kotlin (`2.2.10`), atau `compileSdk` (`37`). Pilih versi library stabil (tanpa alpha/beta) yang cocok dengan toolchain ini dan terverifikasi.
- Jika mentok setelah 3 percobaan untuk error yang sama, coba 1 pendekatan lain. Jika tetap gagal, catat `TERBLOKIR` di `docs/PROGRESS.md` beserta error asli, lalu kerjakan bagian yang tidak bergantung padanya.

## Larangan Keras
- Jangan hapus, `@Ignore`, atau longgarkan tes; jangan matikan lint atau suppress massal.
- Jangan klaim berhasil tanpa menjalankan perintahnya.
- Jangan sisakan `TODO()`, data dummy, atau tombol kosong pada fitur yang diklaim selesai.
- Jangan taruh soal/materi di Kotlin; jangan pakai `eval` atau scripting.
- Jangan mengarang fakta (pasal, tahun, tokoh); jika ragu, jangan masukkan atau tandai `TODO_VERIFY`.
- Jangan tambah izin internet, iklan, atau analytics.
- Jangan jalankan perintah destruktif (`git reset --hard`, hapus folder sumber/riwayat). Jangan commit keystore, password, atau `local.properties`.

## Standar Kode
- Arsitektur lapisan: `ui -> domain -> data`; paket `domain` **tanpa** import `android.*`.
- MVVM dengan `StateFlow<UiState>`; suntikkan `Clock` dan `Random` (jangan pakai `Random.Default` atau `hashCode()` untuk seed deterministik).
- Semua teks UI di `strings.xml`; angka aturan SKD di `SkdConfig` (`assets/config/skd_config.json`).
- Usahakan file maksimal ±300 baris; setiap logika baru disertai unit test; bug diperbaiki setelah ada tes yang gagal.
- Penutup (setelah Fase 11): audit menyeluruh sebagai reviewer independen, perbaiki temuan, jalankan ulang gerbang penuh, dan buat laporan jujur.
