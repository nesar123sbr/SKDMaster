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
- **Fase 1 — Fondasi**: Selesai (lihat bagian di bawah).

---

## Fase 1 — Fondasi (SELESAI)

### Yang Dikerjakan
- Menambahkan dependensi stabil terverifikasi ke `gradle/libs.versions.toml`, `build.gradle.kts`, dan `app/build.gradle.kts` tanpa mengubah AGP (`9.5.3`), Gradle (`9.6.0`), Kotlin (`2.2.10`), `compileSdk` (`37`), maupun `applicationId`:
  - KSP `2.3.6`, Dagger Hilt `2.59.2`, AndroidX Hilt `1.3.0`, Room `2.8.5` (dengan plugin `androidx.room` & export schema ke `app/schemas`), Navigation Compose `2.9.6`, Kotlinx Serialization `1.9.0`, Coroutines `1.10.2`, DataStore `1.2.0`, Paging `3.3.6`, WorkManager `2.10.5`, Lifecycle `2.10.0`, Material Icons Extended (BOM).
- Menambahkan `app/src/main/assets/config/skd_config.json` sesuai KepmenPANRB No. 674 Tahun 2026 (TWK 30/150, TIU 35/175, TKP 45/225, total 110/550, durasi 100/130 menit, 3 profil ambang batas, 21 submateri resmi tanpa analogi kata & ketidaksamaan gambar).
- Membangun utilitas inti (`AppClock`, `AppDispatchers`, `StableSeed` FNV-1a 64-bit, `RandomProvider`, `SkdConfig`), model domain murni tanpa `android.*` (`TestCategory`, `SubCategory`, `ThresholdProfile`), loader konfigurasi, serta Hilt DI (`SkdMasterApp`, `CoreModule`).
- Menyusun tema Material 3 terang & gelap kontras tinggi, seluruh teks UI di `strings.xml`, dan navigasi 5 tab type-safe (`Beranda`, `Belajar`, `Latihan`, `Live Test`, `Statistik` + `Pengaturan`).
- Menambahkan unit test `SkdConfigTest` dan `StableSeedTest`.

### Bukti Gerbang
- `$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"; .\gradlew.bat assembleDebug testDebugUnitTest lintDebug` → **BUILD SUCCESSFUL** (0 compiler warnings, seluruh unit test lulus, lint lulus).
- Pemeriksaan arsitektur: `domain/` dan `core/` bebas import `android.*`; `AndroidManifest.xml` tidak memiliki izin `INTERNET`.
- Status perangkat: `BELUM DIUJI DI PERANGKAT` (langkah uji Fase 1 ditambahkan ke `docs/UJI_MANUAL.md`).

### Asumsi Tercatat
- Tema bawaan memakai palet akademik kontras tinggi aplikasi (`dynamicColor = false`) agar warna status dan keterbacaan konsisten di mode terang maupun gelap (opsi tema akan bisa dipilih pengguna di Fase 11).

### Langkah Berikutnya
- **Fase 2 — Irisan Tipis**: Skema Room v1 lengkap (`Question`, `Pack`, `Lesson`, `LessonProgress`, `Attempt`, `AttemptItem`, `Bookmark`, `QuestionStat`) dengan export schema, 1 pack JSON awal berisi 3 soal per submateri non-figural (54 soal berkualitas), impor pack ke Room, mesin skoring SKD 2026 lengkap dengan unit test, serta alur latihan 10 soal → umpan balik langsung & pembahasan → layar hasil.
