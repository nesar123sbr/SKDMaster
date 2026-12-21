# Laporan Progres — SKD Master

Status pengujian perangkat saat ini: **BELUM DIUJI DI PERANGKAT** (tidak ada perangkat/emulator pada `adb devices`; langkah uji manual dicatat di `docs/UJI_MANUAL.md`).

---

## Fase 0 — Audit (SELESAI)

### Yang Dikerjakan
- Mengaudit struktur proyek Android Studio bawaan (`id.projectLatihan.skdmaster`, AGP `9.5.3`, Gradle `9.6.0`, Kotlin `2.2.10`, `compileSdk 37`, `minSdk 30`, `targetSdk 37`, Java 25 dari Android Studio JBR, Compose BOM `2026.02.01`).
- Membuat `AGENTS.md` (< 4.000 karakter, 3.406 karakter) sebagai pengingat aturan kerja lintas sesi.
- Menyimpan salinan spesifikasi acuan di `docs/SPEC.md`.
- Menyusun audit versi, daftar risiko, mitigasi, dan rencana arsitektur di `docs/PLAN.md`.
- Menyiapkan `docs/UJI_MANUAL.md` untuk panduan pengujian manual di perangkat.
- Menginisialisasi repositori Git lokal (`main`) dan memastikan `local.properties` serta file keystore masuk `.gitignore`.
- Tidak mengubah kode sumber aplikasi di Fase 0.

### Bukti Gerbang
- `adb devices`: kosong (0 perangkat) → status `BELUM DIUJI DI PERANGKAT`.
- `$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"; .\gradlew.bat assembleDebug testDebugUnitTest lintDebug` → **BUILD SUCCESSFUL** (52 tasks, unit test bawaan dan lint debug lulus).
- Tinjauan diff: tidak ada kode aplikasi diubah, tidak ada `local.properties`/kredensial masuk git.

### Asumsi Tercatat
- Karena `JAVA_HOME` belum terpasang di variabel lingkungan Windows, semua perintah Gradle dijalankan menggunakan JBR bawaan Android Studio (`C:\Program Files\Android\Android Studio\jbr`, OpenJDK 25.0.4.1) yang cocok dengan `gradle-daemon-jvm.properties` (`toolchainVersion=25`).
- Karena `minSdk = 30` (`>= 26`), API `java.time` digunakan langsung tanpa core library desugaring.
- Kuota per submateri pada Live Test mengikuti nilai acuan simulasi pada spesifikasi (bukan ketentuan resmi KepmenPANRB) dan akan disimpan di `assets/config/skd_config.json`.

### Langkah Berikutnya
- **Fase 1 — Fondasi**: Menambahkan dependensi stabil terverifikasi (Hilt, KSP2, Room, Navigation Compose type-safe, kotlinx.serialization, DataStore, Paging 3, WorkManager, Lifecycle, Coroutines, Material Icons), menerapkan tema Material 3, menyiapkan `SkdConfig` + `assets/config/skd_config.json`, `Clock`/`AppDispatchers`/`StableSeed`, serta kerangka navigasi 5 tab (Beranda, Belajar, Latihan, Live Test, Statistik).
