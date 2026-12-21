# AGENTS.md — Aturan Kerja SKD Master

Proyek ini adalah **SKD Master** (`id.projectLatihan.skdmaster`), aplikasi belajar dan simulasi SKD CPNS 2026 offline-first. Pemilik bukan ahli Android, jadi tulis laporan dalam Bahasa Indonesia sederhana.

## Dokumen Acuan Wajib
Sebelum melanjutkan pekerjaan di sesi baru atau yang terputus, WAJIB baca:
1. `docs/TUGAS_V2.md` — **Tugas utama V2 (Tahap 0–6 + TAMBAHAN; menang jika bertentangan dengan dokumen lain)**.
2. `docs/SPEC.md` — Spesifikasi dasar produk, aturan SKD 2026, arsitektur, dan mesin dinamis.
3. `docs/PLAN.md` — Audit toolchain, versi dependensi terverifikasi, risiko, dan rencana teknis.
4. `docs/PROGRESS.md` — Status terakhir, bukti gerbang (termasuk baris `BUILD SUCCESSFUL` & jumlah tes), langkah berikutnya, dan asumsi.
5. `docs/UJI_MANUAL.md` — Langkah pengujian manual di perangkat bila tidak ada emulator/HP terhubung.

## Alur Kerja Berurutan (Tahap 0–6 + Penutup)
Kerjakan Tahap 0 sampai 6 berurutan **tanpa menunggu persetujuan antar tahap**. Jangan mengulang tahap yang sudah lulus gerbang.

### Gerbang Wajib Setiap Tahap & Aturan Anti-Macet
1. Build, unit test, dan lint sukses (jangan tulis "lulus" sebelum perintah selesai; sertakan baris `BUILD SUCCESSFUL` & jumlah tes di `docs/PROGRESS.md`):
   - Windows PowerShell: `$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"; .\gradlew.bat assembleDebug testDebugUnitTest lintDebug`
2. Perintah >15 menit dihentikan (`gradlew --stop`); cari tes `STARTED` tanpa `PASSED`, jalankan solo dengan `--tests`, lalu perbaiki.
3. Tinjau diff sendiri: pastikan tidak ada crash, stub, state hilang saat rotasi, query DB di main thread, atau perubahan produksi yang dibuat hanya demi meluluskan tes.
4. Jika `adb devices` ada perangkat, install & cek Logcat; jika tidak, tulis `BELUM DIUJI DI PERANGKAT` dan perbarui `docs/UJI_MANUAL.md`.
5. Perbarui `docs/PROGRESS.md`, lalu buat commit git. Jangan mulai tahap baru di atas fondasi yang gagal.

## Aturan Pengambilan Keputusan & Penanganan Masalah
- Hal ambigu: pilih opsi paling aman dan catat sebagai asumsi di `docs/PROGRESS.md`.
- **Jangan ubah** `applicationId`, versi AGP (`9.5.3`), Gradle (`9.6.0`), Kotlin (`2.2.10`), atau `compileSdk` (`37`). Pilih versi library stabil (tanpa alpha/beta).
- Jika error sama gagal 3 kali, coba 1 pendekatan lain; jika tetap gagal, catat `TERBLOKIR` di `docs/PROGRESS.md` beserta error asli dan lanjut ke bagian yang tidak bergantung padanya.

## Larangan Keras
- Jangan hapus, `@Ignore`, atau longgarkan tes; jangan matikan lint atau suppress massal.
- Jangan klaim berhasil tanpa menjalankan perintahnya.
- Jangan sisakan `TODO()`, data dummy, atau tombol kosong pada fitur yang diklaim selesai.
- Jangan taruh soal/materi di Kotlin; jangan pakai `eval` atau scripting.
- Jangan mengarang fakta (pasal, tahun, tokoh); `verified:true` hanya jika sumber resmi dibuka & URL dicatat di `sourceNote`.
- Jangan tambah izin internet, iklan, atau analytics.
- Jangan jalankan perintah destruktif (`git reset --hard`, hapus folder sumber/riwayat). Jangan commit keystore, password, atau `local.properties`.

## Standar Kode
- `ui -> domain -> data`; paket `domain` **tanpa** import `android.*`.
- MVVM dengan `StateFlow<UiState>`; suntikkan `Clock` dan `Random`; teks UI di `strings.xml`; angka aturan di `SkdConfig`.
- File maksimal ±300 baris; logika baru disertai unit test; di tes ViewModel wajib pakai jam palsu `start + testScheduler.currentTime` dan batalkan `viewModelScope` di blok `finally`.
- Penutup: audit menyeluruh sebagai reviewer independen, perbaiki temuan, jalankan ulang gerbang penuh, dan buat laporan jujur.
