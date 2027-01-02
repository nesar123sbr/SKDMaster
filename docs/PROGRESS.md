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
- **Fase 2 — Irisan Tipis**: Selesai (lihat bagian di bawah).

---

## Fase 2 — Irisan Tipis (SELESAI)

### Yang Dikerjakan
- Membangun skema Room v1 (`SkdDatabase`) dengan export schema otomatis (`app/schemas/id.projectLatihan.skdmaster.data.db.SkdDatabase/1.json`) yang mencakup seluruh 8 tabel spesifikasi (`questions`, `packs`, `lessons`, `lesson_progress`, `attempts`, `attempt_items`, `bookmarks`, `question_stats`) beserta indeks komposit `(category, subCategory, active)`, `difficulty`, `packId`, dan relasi cascade.
- Menyusun paket soal awal `app/src/main/assets/packs/pack_dasar_skd_2026.json` berisi **54 soal** terverifikasi (3 soal per submateri untuk seluruh 18 submateri non-figural SKD 2026: TWK 15, TIU 21, TKP 18), lengkap dengan `slots` pada TKP, `passage` pada Bahasa Indonesia, dan opsi tetap 4 pilihan pada `PERBANDINGAN_KUANTITATIF`.
- Membangun `SkdScorer` (TWK/TIU benar 5 salah/kosong 0; TKP 1–5 kosong 0; 3 profil ambang batas; rincian submateri & distribusi TKP), `StaticQuestionResolver` deterministik berbasis FNV-1a, `AssetPackBootstrap` (berjalan di `Dispatchers.IO`, transaksi per 500 soal, menjaga `reportedWrong`), serta `QuestionRepositoryImpl` & `AttemptRepositoryImpl`.
- Menghubungkan alur penuh end-to-end: Tab Latihan → Latihan Cepat 10 Soal / per kategori → `PracticeSessionScreen` (huruf opsi A–E dinamis, umpan balik langsung + pembahasan, skor semua opsi pada TKP, penyimpanan langsung ke Room) → `ResultScreen` (membaca snapshot `resolvedJson` tanpa membangkitkan ulang, filter ulasan, dan tombol "Laporkan soal salah").
- Menambahkan unit test: `SkdScorerTest` (nilai maksimum 150/175/225, batas tepat & batas−1 di 3 profil), `StaticQuestionResolverTest`, `StarterPackValidationTest`, dan `PracticeSessionViewModelTest`.

### Bukti Gerbang
- `$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"; .\gradlew.bat assembleDebug testDebugUnitTest lintDebug` → **BUILD SUCCESSFUL** (seluruh 16 unit test lulus, lint debug lulus, schema Room v1 terekspor, 0 warning kompilasi).
- Pemeriksaan arsitektur & diff: `domain/` dan `core/` bebas `android.*`; seluruh query DB di `Dispatchers.IO`; `PracticeSessionViewModel` & `ResultViewModel` tahan rotasi karena membaca state & posisi dari Room.
- Status perangkat: `BELUM DIUJI DI PERANGKAT` (langkah uji Fase 2 ditambahkan ke `docs/UJI_MANUAL.md`).

### Asumsi Tercatat
- Pada mode Latihan Topik / Mini-Kuis, statistik `QuestionStat` diperbarui saat pengguna menekan "Periksa Jawaban", sedangkan pada mode Live Test & Paket Soal akan diperbarui saat sesi dikumpulkan agar tidak terjadi penghitungan ganda.

### Langkah Berikutnya
- **Fase 3 — Bank Soal**: Selesai (lihat bagian di bawah).

---

## Fase 3 — Bank Soal (SELESAI)

### Yang Dikerjakan
- Membangun validator soal murni Kotlin (`QuestionValidator`): menolak ID kosong/duplikat, submateri tidak dikenal (termasuk kisi lama `ANALOGI_KATA`/`KETIDAKSAMAAN_GAMBAR`), skor TWK/TIU/TKP tidak sesuai aturan, teks opsi duplikat, placeholder `{slot}` tanpa sumber, serta validasi keamanan gambar (menolak path traversal `..`/`/`/`\`/URI eksternal dan mewajibkan base64 dengan batas aman pada impor eksternal).
- Membangun linter soal (`QuestionLinter`): mendeteksi peringatan `UNREVIEWED`, pembahasan menyebut huruf opsi (`EXPLANATION_MENTIONS_LETTER`), soal nyaris duplikat dengan normalisasi teks + kemiripan trigram Jaccard ≥ 80% (`NEAR_DUPLICATE`), serta bias opsi terbaik terpanjang > 40% (`LONGEST_OPTION_BIAS`).
- Membangun `StreamingPackReader` & `PackImportProcessor` + `PackImporterService`: membaca berkas JSON secara streaming per objek soal dengan batas aman 25 MB, transaksi batch per 500 soal, upsert hanya bila `contentHash` berubah, mempertahankan `reportedWrong`, `active`, serta `QuestionStat`, dan mencatat laporan detail ke tabel `import_reports`.
- Menaikkan skema Room v1 → v2 (`SkdMigrations.MIGRATION_1_2`, schema `2.json` terekspor) dengan tabel `import_reports` dan query `QuestionDao.pagingBrowse` berbasis Paging 3 (proyeksi metadata ringan tanpa memuat `payloadJson`).
- Membangun layar **Bank Soal & Impor** (`QuestionBankScreen` + `QuestionBankViewModel`) dapat diakses dari Pengaturan: tombol impor JSON via Storage Access Framework (`OpenDocument`), tab Paket (aktif/nonaktif & hapus paket impor), tab Daftar Soal (Paging 3 + pencarian & filter kategori + pulihkan soal dilaporkan salah), dan tab Laporan Impor (ID soal + alasan error/peringatan).
- Menambahkan unit test: `QuestionValidatorAndLinterTest`, `PackImportProcessorTest` (korupsi sebagian, upsert hash, 1.120 soal dalam batch 500/500/120, batas ukuran), `RoomSchemaAndMigrationTest`, serta `RoomMigrationInstrumentedTest`.

### Bukti Gerbang
- `$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"; .\gradlew.bat assembleDebug testDebugUnitTest lintDebug` → **BUILD SUCCESSFUL** (seluruh unit test Fase 1–3 lulus, lint debug lulus, 0 warning kompilasi, schema Room v2 terekspor).
- Pemeriksaan arsitektur: `domain/` dan `core/` bebas `android.*`; seluruh impor dan query dijalankan di `Dispatchers.IO`.
- Status perangkat: `BELUM DIUJI DI PERANGKAT` (langkah uji Fase 3 ditambahkan ke `docs/UJI_MANUAL.md`).

### Asumsi Tercatat
- Batas ukuran berkas impor SAF ditetapkan 25 MB (cukup untuk >25.000 soal JSON teks sambil mencegah kehabisan memori), dan batas gambar base64 per item ditetapkan ~1 MB.
- Laporan impor menyimpan hingga 300 detail isu pertama per sesi impor agar ukuran tabel laporan tetap terkendali pada berkas ribuan soal yang seluruhnya rusak.

### Langkah Berikutnya
- **Fase 4 — Numerik**: Selesai (lihat bagian di bawah).

---

## Fase 4 — Numerik (SELESAI)

### Yang Dikerjakan
- Membangun aritmetika rasional eksak berbasis `BigInteger` (`Rational`, tanpa `Double` untuk kunci jawaban) dengan batas aman pangkat dan panjang bit agar tahan input jahat.
- Membangun parser ekspresi Pratt buatan sendiri (`ExprParser`, `ExprEvaluator`, `ValueFormatter`) tanpa `eval`/scripting: mendukung operator `+ - * / % ^` (right-associative), perbandingan, `&& || !`, fungsi `abs round floor ceil sqrt min max pow gcd lcm mod`, serta format `int`, `decimal:N`, `rupiah`, `percent`, `fraction`, `clock`, `text`, lengkap dengan proteksi panjang ekspresi, jumlah token, dan kedalaman AST.
- Menyediakan pool netral `app/src/main/assets/pools/pools.json` (nama orang netral, kota generik, benda, pekerjaan — tanpa tokoh nyata/SARA) serta `AssetPoolProvider`.
- Membangun `TemplateEngine` deterministik (FNV-1a seed): sampling ulang hingga 200 kali bila constraint atau format gagal, pembuangan & penggantian otomatis distraktor cacat/kembar tanpa membuang soal, serta verifikasi independen terhadap opsi akhir.
- Membangun generator + pemeriksa independen dual-path untuk seluruh TIU Numerik:
  - `numeric.arithmetic` (`BERHITUNG`) + `ArithmeticVerifier` (mem-parse ekspresi yang tampak langsung dari soal).
  - `numeric.series` (`DERET_ANGKA`) + `NumberSeriesVerifier` (≥5 suku tampak, mengecek seluruh pustaka aturan agar tidak ada aturan lain yang membenarkan distraktor).
  - `numeric.quant_compare` (`PERBANDINGAN_KUANTITATIF`, 2 dan 3 data, 4 opsi tetap) + `QuantCompareVerifier` (mengevaluasi titik domain rasional sebelum menyimpulkan hubungan).
  - `numeric.word_problem` (`SOAL_CERITA`) dengan verifikasi hitung ulang independen.
- Menambahkan paket `app/src/main/assets/packs/pack_dinamis_numerik_2026.json` berisi soal `TEMPLATE` (termasuk berpapasan, diskon, kerja sama, persen) dan `GENERATOR` yang langsung terhubung ke `DefaultQuestionResolutionService`.
- Menambahkan unit test `ExprEvaluatorTest` (presedensi, rasional eksak, seluruh fungsi/format, 15 input jahat) dan `NumericFuzzTest` (1.000 seed untuk tiap template & generator + uji determinisme & spot-check manual).

### Bukti Gerbang
- `$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"; .\gradlew.bat assembleDebug testDebugUnitTest lintDebug` → **BUILD SUCCESSFUL** (seluruh unit test termasuk fuzz 8.000+ seed & validasi seluruh pack assets lulus, lint debug lulus).
- Pemeriksaan arsitektur: `domain/` dan `core/` bebas `android.*`.
- Status perangkat: `BELUM DIUJI DI PERANGKAT` (langkah uji Fase 4 ditambahkan ke `docs/UJI_MANUAL.md`).

### Asumsi Tercatat
- Format `percent` pada `ValueFormatter` mengonversi nilai rasional ke persen (mis. `1/4` → `25%`, `1/8` → `12,5%`), dan format `decimal:N` menggunakan koma desimal sesuai konvensi Bahasa Indonesia (`1,50`).
- Warning kecil Kotlin `@ConsistentCopyVisibility` pada `Rational` akan dibersihkan pada awal Fase 5.

### Langkah Berikutnya
- **Fase 5 — Logika & Teks**: Selesai (lihat bagian di bawah).

---

## Fase 5 — Logika & Teks (SELESAI)

### Yang Dikerjakan
- Membangun pemeriksa independen logika (`LogicVerifiers.kt`):
  - `SyllogismVerifier`: enumerasi penuh **256 model diagram Venn 3-term** (`0..255`) tanpa asumsi himpunan tidak kosong; membuang silogisme yang bergantung pada asumsi eksistensial (diuji secara eksplisit) dan memastikan tepat satu opsi berlaku di seluruh model sah.
  - `AnalyticalVerifier`: enumerasi brute-force seluruh permutasi (`N!`) untuk membuktikan tepat satu opsi konsisten di seluruh susunan yang memenuhi syarat.
  - `InductiveVerifier`: mengecek seluruh pustaka aturan pola linier/kuadratik & kode alfanumerik agar tidak ada aturan lain yang membenarkan distraktor.
- Membangun generator logika & teks yang membaca data sepenuhnya dari JSON (`assets/facts/`):
  - `logic.syllogism`, `logic.analytical`, `logic.inductive` (dari `assets/facts/logic_pools.json` + `pools.json`).
  - `twk.fact_table` (dari `assets/facts/twk_facts.json` dengan `sourceNote` & `verified`): membangkitkan bentuk langsung, dibalik, dan "yang BUKAN", serta mengecualikan fakta `verified:false` dari mode Live Test (`ResolveContext(isLiveTest = true)`).
  - `twk.bahasa_indonesia` (dari `assets/facts/bahasa_indonesia.json`): kata baku KBBI, peluluhan imbuhan `meN-`, dan kalimat efektif.
- Menambahkan `app/src/main/assets/packs/pack_dinamis_logika_teks_2026.json` mencakup generator logika/TWK dan 6 soal TKP baru dengan variasi `slots` & `stemVariants` tanpa mengubah peringkat skor 1–5.
- Membersihkan warning `@ConsistentCopyVisibility` pada `Rational`.
- Menambahkan `LogicAndTextFuzzTest`: fuzz 1.000 seed untuk seluruh 8 jalur generator logika & teks, bukti penolakan asumsi himpunan tidak kosong pada silogisme, bukti penolakan soal analitis ambigu, bukti pengecualian fakta `verified:false` pada Live Test, dan uji TKP `slots` + `stemVariants`.

### Bukti Gerbang
- `$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"; .\gradlew.bat assembleDebug testDebugUnitTest lintDebug` → **BUILD SUCCESSFUL** (0 compiler warnings, seluruh unit test termasuk fuzz 16.000+ seed & validasi seluruh pack assets lulus, lint debug lulus).
- Pemeriksaan arsitektur: `domain/` dan `core/` bebas `android.*`; tidak ada teks fakta/soal ditaruh di Kotlin.
- Status perangkat: `BELUM DIUJI DI PERANGKAT` (langkah uji Fase 5 ditambahkan ke `docs/UJI_MANUAL.md`).

### Asumsi Tercatat
- Tabel fakta TWK hanya memuat fakta dasar mapan (sila & lambang Pancasila, tonggak sejarah kebangsaan utama, 5 nilai bela negara, 9 nilai integritas KPK) serta 1 baris draf `verified:false` (`TODO_VERIFY`) yang otomatis hanya boleh muncul di latihan biasa dan tidak pernah di Live Test.

### Langkah Berikutnya
- **Fase 6 — Figural**: Selesai (lihat bagian di bawah).

---

## Fase 6 — Figural (SELESAI)

### Yang Dikerjakan
- Membangun model data figural murni Kotlin (`FigureModels.kt`: `ShapeType`, `FillPattern`, `FigureSize`, `GridSlot`, `FigureElement`, `Figure`, `FiguralPrompt` Serial/Analogy/Matrix) tanpa dependensi `android.*` dan tanpa berkas gambar bitmap.
- Membangun `FigureCanonicalizer`, `FigureTransforms`, dan `FiguralVerifier`:
  - Normalisasi kanonik berbasis simetri rotasi (`CIRCLE` 1°, `SQUARE`/`PLUS` 90°, `RECTANGLE` 180°, `TRIANGLE`/`ARROW`/`SEMICIRCLE`/`L_SHAPE` 360°) dan kiralitas cermin (`L_SHAPE` kiral, bangun simetris vertikal diseragamkan), sehingga dua opsi yang tampak identik otomatis terdeteksi dan ditolak.
  - Deskripsi aksesibilitas Bahasa Indonesia otomatis (`describeFigure`) untuk `contentDescription` TalkBack.
- Membangun 3 generator figural resmi SKD 2026 (tanpa ketidaksamaan gambar): `figural.serial` (`FIGURAL_SERIAL` 4→5), `figural.analogy` (`FIGURAL_ANALOGI` A:B = C:?), dan `figural.matrix` (`FIGURAL_MATRIKS` kisi 3×3) dengan paket `app/src/main/assets/packs/pack_dinamis_figural_2026.json`.
- Membangun renderer Jetpack Compose Canvas (`FiguralCanvas.kt`) dengan kontras tinggi di mode terang & gelap serta pola isian berbeda (kosong, arsir garis diagonal, titik-titik, penuh gelap — tidak hanya dibedakan warna), terintegrasi ke `PracticeSessionScreen` dan `ResultScreen`.
- Menambahkan layar **Galeri Inspeksi Figural (Debug)** (`FiguralGalleryScreen`) yang dapat diakses dari Pengaturan pada build debug untuk inspeksi visual Serial/Analogi/Matriks dan acak seed.
- Menyempurnakan deduplikasi soal ter-render (`ResolvedQuestion.renderedDedupKey()`) agar mencakup teks, bacaan, prompt figural, dan opsi.
- Menambahkan `FiguralFuzzTest`: uji kesetaraan simetri & kiralitas + fuzz 1.000 seed untuk tiap generator (`figural.serial`, `figural.analogy`, `figural.matrix`) dengan bukti 0 opsi kembar visual.

### Bukti Gerbang
- `$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"; .\gradlew.bat assembleDebug testDebugUnitTest lintDebug` → **BUILD SUCCESSFUL** (0 warning kompilasi, seluruh unit test termasuk 3.000 seed fuzz figural & validasi pack lulus, lint debug lulus).
- Pemeriksaan arsitektur: `domain/` dan `core/` bebas `android.*`.
- Status perangkat: `BELUM DIUJI DI PERANGKAT` (langkah uji Fase 6 ditambahkan ke `docs/UJI_MANUAL.md`).

### Asumsi Tercatat
- Galeri Inspeksi Figural ditampilkan khusus pada `BuildConfig.DEBUG` di layar Pengaturan agar tidak mengganggu pengguna akhir pada build release.

### Langkah Berikutnya
- **Fase 7 — Belajar**: Selesai (lihat bagian di bawah).

---

## Fase 7 — Belajar (SELESAI)

### Yang Dikerjakan
- Membangun model lesson blocks polimorfik murni Kotlin (`LessonModels.kt`): `heading`, `paragraph`, `bullets`, `table`, `figure` (Canvas figural), `callout` (`RUMUS` | `TIPS` | `JEBAKAN` | `INGAT`), `example` (`templateId` + tombol **"Contoh lain"**), dan `quiz` (`tags`/`subCategory`, `count`).
- Menyusun 21 materi belajar lengkap dalam JSON (`app/src/main/assets/lessons/lessons_skd_2026.json`) mencakup seluruh 21 submateri resmi SKD 2026 (5 TWK, 10 TIU termasuk 3 figural, 6 TKP), seluruhnya ditandai `reviewed:false` tanpa fakta karangan, dan dimuat ke Room melalui `AssetLessonBootstrap` di `Dispatchers.IO`.
- Membangun `LessonRepositoryImpl` & `BookmarkRepositoryImpl`: menyimpan progres (`NOT_STARTED`, `IN_PROGRESS`, `COMPLETED`, `scrollPos`, `completedAt`), bookmark materi, serta resolusi contoh dinamis langsung dari mesin soal.
- Membangun UI Belajar lengkap (`LearnScreen` + `LearnViewModel`, `LessonDetailScreen` + `LessonDetailViewModel` + `LessonBlockRenderer`): bilah progres `X / 21`, pencarian materi, filter kategori & bookmark, pengatur ukuran huruf `A-`/`A+`, tombol **"Contoh lain"** dinamis, tombol **Mulai Mini-Kuis** yang membuka sesi latihan nyata, dan **Tandai Materi Selesai**.
- Menambahkan `LessonValidationTest`: memverifikasi seluruh 21 submateri 2026 tercakup, semua `reviewed:false`, seluruh 8 jenis blok terpakai, dan setiap `example.templateId` merujuk ID soal yang valid serta berhasil di-resolve lintas seed.

### Bukti Gerbang
- `$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"; .\gradlew.bat assembleDebug testDebugUnitTest lintDebug` → **BUILD SUCCESSFUL** (0 warning kompilasi, seluruh unit test lulus, lint debug lulus).
- Pemeriksaan arsitektur: `domain/` dan `core/` bebas `android.*`; seluruh materi berasal dari JSON assets (bukan Kotlin).
- Status perangkat: `BELUM DIUJI DI PERANGKAT` (langkah uji Fase 7 ditambahkan ke `docs/UJI_MANUAL.md`).

### Asumsi Tercatat
- Seluruh 21 materi awal ditandai `reviewed: false` sesuai spesifikasi Fase 7 dan menampilkan catatan halus bahwa materi adalah draf awal.

### Langkah Berikutnya
- **Fase 8 — Latihan Penuh**: Selesai (lihat bagian di bawah).

---

## Fase 8 — Latihan Penuh (SELESAI)

### Yang Dikerjakan
- Membangun `WeightedQuestionSelector` murni Kotlin (`domain/selector/`): bobot prioritas belum pernah dilihat (10) > pernah salah (4–7) > lama tidak muncul (2–5) > dilihat <7 hari (0,5); peningkatan porsi submateri lemah khusus Latihan (tidak aktif di Live Test); selalu mengecualikan `reportedWrong` dan soal nonaktif; mendukung filter sumber (`ALL`, `UNSEEN`, `WRONG_BEFORE`, `BOOKMARKED`), tingkat kesulitan (1–3), serta `onlyReviewed`; tidak pernah menggandakan soal saat bank kurang.
- Menaikkan skema Room v2 → v3 (`SkdMigrations.MIGRATION_2_3`, schema `3.json` terekspor) menambahkan kolom `packId` pada tabel `attempts` untuk pelacakan status & skor terbaik tiap paket soal.
- Menambahkan `app/src/main/assets/packs/pack_tkp_lengkap_2026.json` berisi 24 soal TKP terverifikasi tambahan (4 per submateri TKP) sehingga total bank TKP mencapai 48 soal (memenuhi kuota penuh 45 soal Live Test: 8/7/7/7/8/8).
- Membangun layar Latihan bersegmen **Topik | Paket** (`PracticeScreen`, `PracticeWizardTabs`, `PracticeHubViewModel`):
  - **Topik**: wizard pilih materi utama, submateri, jumlah soal (5/10/15/20/30), tingkat kesulitan, sumber soal, timer opsional, dan tampilan transparan jumlah soal cocok tersedia.
  - **Paket**: daftar paket aktif beserta status pengerjaan & skor terbaik, mode buku soal (umpan balik di akhir, bebas bolak-balik soal), dan tombol **Ulangi (Acakan Baru)**.
- Melengkapi `PracticeSessionScreen` & `ResultScreen` dengan timer hitung mundur opsional (auto-submit saat habis), tombol bookmark soal, serta tombol **"Ulangi yang Salah (N Soal)"** di akhir sesi.
- Menambahkan `WeightedQuestionSelectorTest`, memperluas `PracticeSessionViewModelTest` (mode buku soal Paket + auto-submit timer dengan jam palsu), serta memperluas `RoomSchemaAndMigrationTest` & `RoomMigrationInstrumentedTest` untuk migrasi v1→v2→v3.

### Bukti Gerbang
- `$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"; .\gradlew.bat assembleDebug testDebugUnitTest lintDebug` → **BUILD SUCCESSFUL** (0 warning kompilasi, seluruh unit test lulus, lint debug lulus, schema Room v3 terekspor).
- Pemeriksaan arsitektur: `domain/` dan `core/` bebas `android.*`.
- Status perangkat: `BELUM DIUJI DI PERANGKAT` (langkah uji Fase 8 ditambahkan ke `docs/UJI_MANUAL.md`).

### Asumsi Tercatat
- Pada mode Paket (`PRACTICE_PACK`), pengguna bebas berpindah soal dan mengubah jawaban tanpa umpan balik langsung; seluruh skor, statistik, dan pembahasan ditampilkan setelah menekan **Kumpulkan Paket**.

### Langkah Berikutnya
- Dilanjutkan ke rangkaian tugas **V2 (`docs/TUGAS_V2.md`)** dimulai dari **Tahap 0** (lihat bagian di bawah).

---

## V2 Tahap 0 — Perbaikan Tes Menggantung & Pengaman Anti-Macet (SELESAI)

### Yang Dikerjakan
- Menyimpan salinan lengkap tugas V2 (Tahap 0–6 + TAMBAHAN) ke `docs/TUGAS_V2.md` dan memperbarui `AGENTS.md` (3.655 karakter, < 4.000 karakter) agar mengacu langsung ke `docs/TUGAS_V2.md`, aturan anti-macet, dan standar tes ViewModel.
- Mengamankan pekerjaan Fase 9 yang tertunda ke commit `61a20c5` (`wip fase 9`) tanpa membuang pekerjaan sebelumnya.
- Menghentikan daemon Gradle lama (`gradlew --stop`) dan memastikan tidak ada proses tes Java tersisa dari sesi sebelumnya.
- Menambahkan konfigurasi timeout 10 menit dan logging event `started/passed/failed` untuk seluruh task `Test` di `app/build.gradle.kts`.
- Memverifikasi akar masalah tes menggantung: `Dispatchers.setMain(StandardTestDispatcher())` berbagi scheduler dengan `runTest`; karena `LiveTestSessionViewModel` & `PracticeSessionViewModel` menjalankan loop `while (true) { delay(1_000L) }` pada `viewModelScope`, jam palsu yang membeku membuat `advanceUntilIdle()` di akhir `runTest` berputar tanpa akhir ketika `viewModelScope` tidak dibatalkan.
- Memperbaiki seluruh tes ViewModel (`LiveTestSessionViewModelTest` dan `PracticeSessionViewModelTest`) menggunakan jam palsu dinamis `startTime + testScheduler.currentTime` serta membatalkan `viewModelScope` di blok `finally` tanpa mengurangi satu pun assertion.
- Meninjau diff `LiveTestSessionViewModel.kt`: tidak ada perubahan produksi yang dibuat semata demi meluluskan tes.

### Bukti Gerbang
- Perintah: `$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"; .\gradlew.bat assembleDebug testDebugUnitTest lintDebug`
- Hasil: `BUILD SUCCESSFUL in 2m 53s`
- Jumlah tes: **47 unit test** (18 test suite), **0 gagal, 0 dilewati**; `lintDebug` lulus.
- Status perangkat: **BELUM DIUJI DI PERANGKAT** (akan dicek ulang pada gerbang berikutnya dan Penutup).

### Langkah Berikutnya
- **V2 Tahap 1 — Tuntaskan Live Test (Fase 9 + TAMBAHAN)**: Selesai (lihat bagian di bawah).

---

## V2 Tahap 1 — Tuntaskan Live Test, Opsi Figural & Pelaporan Variasi (SELESAI)

### Yang Dikerjakan
- **Navigasi tunggal ke layar Hasil via `UiState`**: Mengganti `SharedFlow` `submittedEvents` / `finishedEvents` di `LiveTestSessionViewModel` & `PracticeSessionViewModel` menjadi `navigateToResultAttemptId: String?` di `UiState` dengan penjaga satu kali (`hasTriggeredResultNavigation`) serta `onResultNavigationHandled()`, sehingga transisi dari `submitExam()` dan emisi Room `AttemptStatus.COMPLETED` hanya terjadi tepat sekali.
- **Opsi figural khusus gambar**: Memperbarui `PracticeSessionScreen`, `LiveTestSessionScreen`, `ResultScreen`, dan `FiguralCanvas` (`accessibilityDescription`) sehingga opsi soal figural hanya menampilkan huruf (`A.`–`E.`) dan gambar Canvas (tanpa teks deskripsi di samping gambar), sementara deskripsi digunakan sebagai `contentDescription` untuk TalkBack.
- **Pelaporan soal salah berbasis variasi untuk `GENERATOR`/`TEMPLATE`**:
  - Menambahkan `ResolvedQuestion.variationFingerprint()` (FNV-1a 64-bit dari `stem | passage | figurePromptJson | jawaban optimal` tanpa urutan opsi).
  - Menaikkan skema Room v3 → **v4** (`SkdMigrations.MIGRATION_3_4`, schema `4.json` terekspor) menambahkan tabel `reported_variations` (`fingerprint`, `questionId`, `kind`, `subCategory`, `snapshotJson`, `reportedAt`).
  - Saat pengguna menekan **Laporkan soal salah** pada `ResultScreen`, soal `STATIC` tetap menyembunyikan ID soal tersebut, sedangkan soal `TEMPLATE`/`GENERATOR` hanya memblokir sidik jari variasi tersebut + menyimpan snapshot untuk diekspor (generator tetap aktif dan mencoba seed variasi lain di `LiveTestComposer` dan `AttemptRepositoryImpl`).
- **Penyempurnaan layar Hasil & Live Test**: Menampilkan perbandingan skor vs ambang batas dan total waktu pengerjaan pada `ResultScreen`, menampilkan pesan error bila gagal memulai di `LiveTestScreen`, serta mengekspor baik `reportedWrongQuestionIds` maupun `reportedWrongVariations` (beserta snapshot) ke file JSON.
- **Unit test baru**: `submitExamAndCompletedRoomEmissionsTriggerResultNavigationStrictlyOnce`, `blockedVariationFingerprintSkipsOnlyThatVariationAndKeepsGeneratorActive`, `ResultViewModelTest` (2 tes), serta pembaruan `RoomSchemaAndMigrationTest` & `RoomMigrationInstrumentedTest` hingga v4.
- **Build APK Debug**: `C:\Users\user\Documents\SKDMaster\app\build\outputs\apk\debug\app-debug.apk` (67,92 MB).

### Bukti Gerbang
- Perintah: `$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"; .\gradlew.bat assembleDebug testDebugUnitTest lintDebug`
- Hasil: `BUILD SUCCESSFUL in 4m 44s`
- Jumlah tes: **51 unit test** (19 test suite), **0 gagal, 0 dilewati**; `lintDebug` lulus; 0 import `android.*` di `domain/` & `core/`.
- Status perangkat: **BELUM DIUJI DI PERANGKAT** (`adb devices` kosong; langkah uji tambahan dicatat di `docs/UJI_MANUAL.md`).

### Langkah Berikutnya
- **V2 Tahap 2 — Statistik Lengkap (+ waktu rata-rata per soal & ringkasan Beranda)**: Selesai (lihat bagian di bawah).

---

## V2 Tahap 2 — Statistik Lengkap, Grafik Tren & Ringkasan Beranda (SELESAI)

### Yang Dikerjakan
- **Migrasi Room v4 → v5 + Backfill data lama**:
  - Menambahkan kolom `category`, `subCategory`, `maxScore` serta indeks komposit `(category, subCategory)` pada tabel `attempt_items` (`5.json` terekspor).
  - `SkdMigrations.MIGRATION_4_5` menambahkan kolom/indeks dan mengisi ulang seluruh baris lama dari `resolvedJson` secara aman via `StatsAggregator.extractItemMetadataFromResolvedJson`.
  - `AttemptRepositoryImpl` otomatis mengisi `category`, `subCategory`, dan `maxScore` pada setiap item baru.
- **Agregasi SQL (`StatsDao` & `StatsRepositoryImpl`) + `StatsAggregator` (domain murni)**:
  - Aturan hitung persis: sesi `COMPLETED` dihitung penuh (termasuk kosong); pada `PRACTICE_TOPIC`/`MINI_QUIZ`, soal yang sudah diperiksa (`selectedOptionId IS NOT NULL`) ikut dihitung walau sesi belum selesai; sesi belum selesai tidak pernah masuk daftar nilai, grafik tren, atau riwayat.
  - TWK & TIU: total dikerjakan, benar, salah, kosong, akurasi (%), serta **waktu rata-rata per soal**.
  - TKP: distribusi skor `5`, `3–4`, `1–2`, `kosong`, rata-rata skor/5, dan **waktu rata-rata per soal** (tanpa benar/salah).
  - Nilai sesi selesai: TWK, TIU, TKP, dan Total (**Terbaik**, **Rata-rata**, **Terakhir**), ditambah **Jumlah Semua Poin** lintas sesi.
  - Rincian seluruh submateri (bisa difilter TWK/TIU/TKP) dan **3 submateri terlemah**.
- **UI Statistik & Beranda**:
  - `StatsScreen` + `StatsViewModel` + `StatsCharts` (grafik tren skor Live Test berbasis Jetpack Compose `Canvas` dengan garis putus-putus ambang batas dan `contentDescription`, tabel nilai sesi, 3 terlemah, rincian submateri, dan daftar riwayat yang dapat diketuk langsung ke layar Hasil).
  - `HomeScreen` + `HomeViewModel`: menampilkan ringkasan benar/salah/kosong/akurasi & waktu rata-rata, kartu **Hasil Live Test Terakhir** yang dapat diketuk ke Hasil, serta **3 submateri terlemah**.
- **Unit test baru**: `StatsAggregatorTest` (angka dihitung manual mencakup sesi selesai, latihan topik parsial, sesi aktif yang dikecualikan, distribusi TKP, waktu rata-rata/soal, serta parser backfill), ditambah pembaruan `RoomSchemaAndMigrationTest` & `RoomMigrationInstrumentedTest` v1→v5 (termasuk verifikasi backfill).

### Bukti Gerbang
- Perintah: `$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"; .\gradlew.bat assembleDebug testDebugUnitTest lintDebug`
- Hasil: `BUILD SUCCESSFUL in 4m 32s`
- Jumlah tes: **53 unit test** (20 test suite), **0 gagal, 0 dilewati**; `lintDebug` lulus; 0 import `android.*` di `domain/` & `core/`.
- Status perangkat: **BELUM DIUJI DI PERANGKAT** (`adb devices` kosong; langkah uji Statistik ditambahkan ke `docs/UJI_MANUAL.md`).

### Langkah Berikutnya
- **V2 Tahap 3 — Mesin Soal "Semi-AI" Offline (+ TAMBAHAN)**: Selesai (lihat bagian di bawah).

---

## V2 Tahap 3 — Mesin Soal "Semi-AI" Offline, Keragaman & Memori Soal (SELESAI)

### Yang Dikerjakan
- **Ingatan Soal & Spaced Repetition (Room v5 → v6, `6.json` terekspor)**:
  - Menambahkan tabel `question_deck_seen` (sistem tumpukan kartu soal tulis tangan per submateri — tidak mengulang sebelum seluruh soal statis lain di submateri itu muncul, otomatis reset saat siklus tuntas; **dikecualikan** untuk mode `Paket`, `Ulangi yang Salah`, serta filter `Pernah Salah` dan `Bookmark`).
  - Menambahkan tabel `seen_variations` & `VariationMemoryResolver`: menghindari sidik jari variasi generator/template yang muncul pada **10 sesi terakhir**; bila seluruh percobaan seed tertolak, otomatis memilih variasi yang paling lama tidak muncul.
  - Menambahkan kolom `reviewStage` pada `question_stats` & logika pengulangan berjarak di `WeightedQuestionSelector`: di mode Latihan, soal yang dijawab salah dimunculkan kembali setelah **1 hari, 3 hari, dan 7 hari** (dengan seed/angka baru otomatis untuk soal generator/template).
- **Tingkat Kesulitan Nyata (`difficulty 1..3`)**:
  - Memperbarui seluruh generator (`ArithmeticGenerator`, `NumberSeriesGenerator`, `QuantCompareGenerator`, `WordProblemGenerator`, `SyllogismGenerator`, `AnalyticalGenerator`, `InductiveGenerator`, serta `FiguralSerial/Analogy/Matrix`) sehingga tingkat 1, 2, dan 3 benar-benar mengendalikan rentang angka, jumlah langkah/aturan, pola kuadratik, elemen ganda figural, dan jumlah syarat.
- **Anti-Tebak Pola pada `QuantCompareGenerator` + `QuantCompareVerifier`**:
  - Mengubah `QuantDomain` menjadi domain berparameter (`XGreaterThan(k)`, `XLessThan(k)`, `XBetween(lo, hi)`, `AGtBGtZero`, `ALtBLtZero`, `AGtZeroGtB`, dll.).
  - Varian `x < 0` dan `x² vs kx` kini menghasilkan keempat kemungkinan (`P > Q`, `P < Q`, `P = Q`, dan `tidak dapat ditentukan`) secara acak & terverifikasi rasional eksak.
- **Audit Template/Generator & 8 Jenis Soal Cerita Baru + Analitis Acak**:
  - Memperbaiki `tiu-cerita-tpl-kerjasama-01` dengan identitas harmonik bilangan bulat (`a = k·r·(r+s)`, `b = k·s·(r+s)`) serta memperluas rentang seluruh template dan mengganti pasangan tetap di `buildInverseWorkers` menjadi parametrik.
  - Menambahkan **8 jenis soal cerita baru** pada `WordProblemGenerator` & `pack_dinamis_numerik_2026.json` (seluruhnya diverifikasi rasional eksak lewat `ExprEvaluator`): **saling susul**, **campuran**, **untung-rugi**, **bunga tunggal**, **rata-rata gabungan**, **peluang**, **himpunan**, dan **pipa/kran**.
  - Memperbarui `AnalyticalGenerator` agar menyusun syarat secara acak, menyaring lewat brute-force `AnalyticalVerifier`, memangkas syarat berlebih, dan memverifikasi jawaban tunggal.
- **Unit test baru (`EngineV2DiversityAndMemoryTest`, 6 tes)** + pembaruan migrasi Room v1→v6:
  - Membuktikan seluruh **24** template & generator numerik menghasilkan **≥ 50 variasi angka unik dari 500 seed** (nama orang/kata pool diabaikan) dan seluruhnya lolos pemeriksa independen.
  - Membuktikan variasi jawaban `x < 0` dan `x²` di `QuantCompare`, perbedaan nyata tingkat kesulitan 1 vs 3, tumpukan kartu + pengecualiannya, memori 10 sesi + fallback terlama, serta pengulangan berjarak 1/3/7 hari.

### Bukti Gerbang
- Perintah: `$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"; .\gradlew.bat assembleDebug testDebugUnitTest lintDebug`
- Hasil: `BUILD SUCCESSFUL in 4m 14s`
- Jumlah tes: **59 unit test** (21 test suite), **0 gagal, 0 dilewati**; `lintDebug` lulus; 0 import `android.*` di `domain/` & `core/`.
- Status perangkat: **BELUM DIUJI DI PERANGKAT** (`adb devices` kosong; langkah uji ditambahkan ke `docs/UJI_MANUAL.md`).

### Langkah Berikutnya
- **V2 Tahap 4 — Perbanyak Bank Soal & Perdalam 21 Materi Belajar (+ TAMBAHAN)**: Selesai (lihat bagian di bawah).

---

## V2 Tahap 4 — Perbanyak Bank Soal, Perdalam 21 Materi & Skip Impor Aset Tetap (SELESAI)

### Yang Dikerjakan
- **Optimasi Startup (`AssetPackBootstrap` + `BundledAssetHashPolicy`)**: Menyimpan hash konten FNV-1a berkas pack bawaan di DataStore Preferences; pack bawaan yang isinya tidak berubah dan masih ada di Room kini dilewati otomatis saat aplikasi dibuka.
- **Rotasi "Contoh lain" Belajar (`LessonRepositoryImpl`)**: Tombol **Contoh lain** kini bergilir lintas soal aktif lain di submateri yang sama (tidak lagi hanya mengacak ulang 1 ID soal).
- **Perluasan Bank Soal per Batch Tervalidasi (~20–24 soal/batch, seluruh soal baru `reviewed:false`, tanpa fakta karangan)**:
  - **TKP (Batch 1–4)**: +96 skenario kerja nyata berbeda → genap **144 soal TKP** (**24 skenario berbeda per submateri** × 6 submateri), bobot 1–5 seimbang, lolos batas bias panjang opsi ≤ 40%.
  - **TWK (Batch 5–8)**: +88 soal konseptual/situasional baru → **NASIONALISME 30 butir** (25 statis + 5 fakta), **INTEGRITAS 31 butir** (25 statis + 6 fakta), **BELA_NEGARA 30 butir** (25 statis + 5 fakta), **EMPAT_KONSENSUS 35 butir** (25 statis + 10 fakta).
  - **Bahasa Indonesia (Batch 9)**: memperluas `assets/facts/bahasa_indonesia.json` menjadi **108 pasangan kata baku KBBI** (dicek teliti sesuai KBBI), **12 soal imbuhan `meN-`**, **32 kalimat efektif**, serta +18 soal bacaan (`passage`) di `pack_twk_bahasa_v2.json` (total **19 soal bacaan** dan 173 butir berbeda).
- **Pendalaman 21 Materi Belajar (Batch 10)**: Seluruh 21 materi di `assets/lessons/lessons_skd_2026.json` diperdalam dengan penjelasan utuh, **Contoh Langkah demi Langkah**, serta callout **Jebakan Umum (`JEBAKAN`)**, seluruhnya `reviewed:false`.
- **Unit test baru (`Tahap4BankAndLiveTestDiversityTest`, 3 tes)**:
  - Membuktikan **3 Live Test penuh (110 soal) berturut-turut** dari data aset asli dengan memori tumpukan kartu & variasi 10 sesi berbagi **≤ 20% soal** pada setiap pasangan tes.
  - Membuktikan kuota minimal TKP (≥ 24/submateri), TWK (≥ 30/submateri), Bahasa Indonesia (≥ 80 baku, ≥ 30 kalimat efektif, ≥ 15 bacaan), 21 materi mendalam, serta logika skip impor aset.

### Bukti Gerbang
- Perintah: `$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"; .\gradlew.bat assembleDebug testDebugUnitTest lintDebug`
- Hasil: `BUILD SUCCESSFUL in 3m 46s`
- Jumlah tes: **62 unit test** (22 test suite), **0 gagal, 0 dilewati**; `lintDebug` lulus; 0 import `android.*` di `domain/` & `core/`.
- Status perangkat: **BELUM DIUJI DI PERANGKAT** (`adb devices` kosong; langkah uji ditambahkan ke `docs/UJI_MANUAL.md`).

### Langkah Berikutnya
- **V2 Tahap 5 — "Buat Soal dengan AI" Offline (+ TAMBAHAN)**: Selesai (lihat bagian di bawah).

---

## V2 Tahap 5 — "Buat Soal dengan AI" Offline Tanpa Izin Internet (SELESAI)

### Yang Dikerjakan
- **Template Prompt di Assets**: Membuat `app/src/main/assets/prompts/ai_question_prompt_template.txt` berisi format JSON resmi SKD 2026, aturan validator & skoring (TWK/TIU/TKP), larangan fakta karangan, serta placeholder `{EXISTING_SUMMARY}` yang diisi ringkasan soal yang sudah ada pada submateri terpilih.
- **Prosesor AI Murni Kotlin (`domain/pack/AiQuestionProcessor.kt`)**:
  - `buildPrompt(...)`: menyusun teks prompt berdasarkan submateri non-figural, jumlah soal (5–20), aturan skor, dan hingga 25 ringkasan soal eksisting.
  - `stripMarkdownCodeFences(...)`: membersihkan pagar markdown (```` ```json ... ``` ````) dan teks pengantar/penutup AI secara otomatis.
  - `parseAndSanitize(...)`: hanya menerima soal `STATIC` non-figural tanpa gambar; mengabaikan ID & `packId` buatan AI lalu membuat ID baru berawalan `ai-` sendiri; **memaksa `reviewed = false`** walau AI mengisi `true`; menjalankan `QuestionValidator` serta `QuestionLinter` penuh dan menghasilkan laporan isu rinci.
- **Gerbang Wajib "Sudah kucek" Sebelum Live Test (`LiveTestComposer`)**:
  - Soal dengan `packId` berawalan `ai-` dan `reviewed == false` dikecualikan dari inspeksi ketersediaan maupun komposisi Live Test hingga pengguna membaca kunci & menekan tombol **"Sudah kucek"** (`markReviewed`).
- **UI Bank Soal Tab `Buat AI` (`ui/bank/AiQuestionTabContent.kt`, `QuestionBankScreen.kt`, `QuestionBankViewModel.kt`)**:
  - Langkah 1: pilih kategori, submateri non-figural, jumlah soal, pratinjau prompt, dan tombol **Salin Prompt** ke clipboard.
  - Langkah 2: tempel JSON dari AI mana pun, tombol **Validasi & Impor Soal AI**, dan laporan rinci hasil validasi/lint langsung di layar.
  - Langkah 3: daftar **Periksa Kunci Soal AI** lengkap dengan stem, bacaan, seluruh opsi beserta skornya, pembahasan, tombol **"Sudah kucek"** (mengaktifkan untuk Live Test), serta tombol **"Tolak"** (menandai `reportedWrong`).
- **Unit test baru (`AiQuestionProcessorTest`, 4 tes)**:
  - Pembersihan pagar kode markdown & teks sekitar; pemaksaan awalan `ai-`, pengabaian ID AI, pemaksaan `reviewed=false`, dan penolakan `GENERATOR`/`FIGURAL`; penyusunan prompt dari template aset; serta pembuktian pengecualian soal AI dari Live Test sampai ditandai `reviewed=true`.

### Bukti Gerbang
- Perintah: `$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"; .\gradlew.bat assembleDebug testDebugUnitTest lintDebug`
- Hasil: `BUILD SUCCESSFUL in 6m 44s`
- Jumlah tes: **66 unit test** (23 test suite), **0 gagal, 0 dilewati**; `lintDebug` lulus; 0 import `android.*` di `domain/` & `core/`.
- Status perangkat: **BELUM DIUJI DI PERANGKAT** (`adb devices` kosong; langkah uji ditambahkan ke `docs/UJI_MANUAL.md`).

### Langkah Berikutnya
- **V2 Tahap 6 (Baru — TAMBAHAN) — Backup/Restore JSON, Pengaturan Lengkap & Beranda Lengkap**: Selesai (lihat bagian di bawah).

---

## V2 Tahap 6 — Backup/Restore Progres JSON, Pengaturan Lengkap & Beranda Lengkap (SELESAI)

### Yang Dikerjakan
- **Preferensi Pengguna Berbasis DataStore (`UserPreferences`, `UserPreferencesRepositoryImpl`)**:
  - Menyimpan dan mengamati secara reaktif: `themeMode` (`SYSTEM` / `LIGHT` / `DARK`), `fontScale` (`0.85`–`1.35`), `defaultThresholdProfile` (`UMUM` / `CUMLAUDE_DIASPORA` / `DISABILITAS_PAPUA`), `dailyTargetQuestions` (`10` / `20` / `30` / `50` / `110`), `examDateEpochDay`, dan `onlyReviewedQuestions`.
  - Terhubung langsung ke `MainActivity` & `SKDMasterTheme` (tema terang/gelap & skala huruf berlaku langsung di seluruh aplikasi), `LiveTestHubViewModel` (profil bawaan + filter `onlyReviewed`), serta `PracticeHubViewModel` (profil + filter `onlyReviewed`).
- **Backup & Restore Progres JSON + Reset Progres (`ProgressBackupSerializer`, `ProgressBackupRepositoryImpl`)**:
  - Mengekspor seluruh data progres (riwayat sesi, snapshot jawaban, progres materi, bookmark, statistik soal, memori tumpukan kartu & variasi, laporan variasi salah, ID soal dilaporkan salah, dan preferensi pengguna) ke satu berkas JSON offline (`schemaVersion = 1`) melalui SAF `CreateDocument` tanpa menggandakan bank soal.
  - Memulihkan dari JSON melalui SAF `OpenDocument` dengan validasi skema, batas ukuran aman 25 MB, pembersihan item yatim, dan pembaruan transaksional Room (`withTransaction`) yang menjaga seluruh bank soal bawaan maupun impor tetap utuh.
  - Menyediakan **Reset Progres** transaksional (menghapus riwayat, statistik, bookmark, dan progres belajar tanpa menghapus bank soal) yang dilindungi **konfirmasi ganda 2 langkah** di UI.
- **Layar Pengaturan Lengkap (`SettingsScreen`, `SettingsSections`, `SettingsViewModel`)**:
  - Bagian Tampilan (Tema & Ukuran Huruf), Target & Profil Ujian (Profil Ambang Bawaan, Target Harian, Tanggal Ujian dengan Material 3 `DatePickerDialog` bebas pergeseran zona waktu UTC, sakelar Hanya Soal Ditinjau), Cadangkan & Pulihkan Progres (JSON), Reset Progres (Konfirmasi Ganda), Bank Soal, Galeri Debug, dan Info Aplikasi.
- **Beranda Lengkap (`HomeDashboardCalculator`, `HomeViewModel`, `HomeDashboardCards`, `HomeScreen`, `SkdMasterNavRoot`)**:
  - **Hitung mundur ujian** (`H-XX hari` / `Hari Ujian!` / `Lewat X hari` / ajakan atur tanggal di Pengaturan).
  - **Target harian** (`X / Y soal hari ini` + indikator progres + status tercapai).
  - **Streak belajar** (`N hari beruntun`, tetap aktif selama hari ini atau kemarin ada soal terjawab atau materi selesai).
  - **Kartu & tombol "Lanjutkan"** otomatis memprioritaskan Live Test aktif (belum habis waktu) → Latihan aktif → Materi yang sedang dipelajari, dan langsung menavigasi ke sesi/materi tersebut.
- **Unit test baru (6 tes di 3 suite)**:
  - `HomeDashboardCalculatorTest` (3 tes: hitung mundur masa depan/hari H/lewat/kosong, target harian khusus hari ini + streak beruntun, grace kemarin + selesai materi + streak putus).
  - `ProgressBackupSerializerTest` (2 tes: round-trip penuh seluruh 10 entitas & preferensi + pembuangan item yatim, serta penolakan JSON rusak & `schemaVersion` tidak didukung).
  - `SettingsViewModelTest` (1 tes dengan `StandardTestDispatcher` & `viewModelScope.cancel()` di `finally`).

### Bukti Gerbang
- Perintah: `$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"; .\gradlew.bat assembleDebug testDebugUnitTest lintDebug`
- Hasil: `BUILD SUCCESSFUL in 10m 42s`
- Jumlah tes: **72 unit test** (26 test suite), **0 gagal, 0 dilewati**; `lintDebug` lulus; 0 import `android.*` di `domain/` & `core/`.
- Status perangkat: **BELUM DIUJI DI PERANGKAT** (`adb devices` kosong; langkah uji ditambahkan ke `docs/UJI_MANUAL.md`).

### Langkah Berikutnya
- **Penutup — Audit Independen Menyeluruh**: Selesai (lihat bagian di bawah).

---

## Penutup — Audit Independen Menyeluruh (SELESAI)

### Audit Independen yang Dilakukan
Memeriksa ulang seluruh kode sumber, manifest, konfigurasi Gradle, aset JSON, dan rangkaian unit test tanpa mempercayai catatan sebelumnya:
1. **Keamanan & Privasi (`AndroidManifest.xml`)**: Terverifikasi **0 izin `INTERNET`**, tanpa iklan, tanpa analytics/pelacakan, tanpa kredensial/keystore di git.
2. **Keutuhan Toolchain (`app/build.gradle.kts`, `gradle/libs.versions.toml`)**: Tetap `applicationId = "id.projectLatihan.skdmaster"`, AGP `9.5.3`, Gradle `9.6.0`, Kotlin `2.2.10`, `compileSdk 37`, `minSdk 30`, tanpa dependensi alpha/beta.
3. **Kemurnian Arsitektur (`ui → domain → data`)**: Terverifikasi **0 import `android.*`** di paket `domain/` dan `core/`, tidak ada `TODO()`, `FIXME`, `NotImplementedError`, `eval`, `@Ignore`, maupun penghapusan/pelonggaran tes.
4. **Kisi-kisi SKD 2026**: Seluruh 21 submateri resmi tersedia (349 butir paket JSON + 26 baris fakta TWK + 152 butir Bahasa Indonesia + 21 materi belajar mendalam); terverifikasi **0 kemunculan** submateri lama (`ANALOGI_KATA`, `KETIDAKSAMAAN_GAMBAR`).
5. **Temuan yang Diperbaiki di Penutup**:
   - Memperbaiki warning kompilasi `KT-73255` di `UserPreferencesRepositoryImpl.kt` (`@param:ApplicationContext`) → kembali **0 compiler warnings**.
   - Memperbaiki lint `FrequentlyChangingValue` di `LessonDetailScreen.kt` (menggunakan `snapshotFlow { listState.firstVisibleItemIndex }.distinctUntilChanged()`).
   - Memperbaiki lint `ModifierParameter` di `FiguralCanvas.kt` (`FigureFromJsonTile`) dan `RedundantLabel` di `AndroidManifest.xml`.
   - Menambahkan backfill otomatis `category`/`subCategory`/`maxScore` dari `resolvedJson` pada `ProgressBackupRepositoryImpl.restoreProgressJson` bila item cadangan tidak mencantumkan metadata tersebut.
   - Memicu pemuatan awal aset non-blocking (`ensureBundledPacksLoaded` + `ensureBundledLessonsLoaded`) di `HomeViewModel.init` (berjalan di `Dispatchers.IO` + hash-skip).
   - Menghapus kode mati `FoundationViewModel.kt`.
   - Menulis `README.md` di akar proyek (aturan SKD 2026, cara build, cara menambah soal lewat AI/JSON SAF, dan batasan).
6. **Catatan Jujur Fakta & Pengujian Perangkat**:
   - 25 baris fakta dasar umum pada `assets/facts/twk_facts.json` berasal dari Fase 5 (Pancasila, lambang Garuda, 5 hari nasional, 5 nilai bela negara, 5 nilai integritas KPK) dan sudah dicek kecocokannya terhadap ringkasan sumber resmi `.go.id`, namun `sourceNote`-nya berupa nama regulasi/dokumen tanpa URL langsung karena sumber web tidak dibuka langsung lewat browser. Seluruh 210+ soal baru V2 Tahap 4 dan 21 materi belajar ditandai `reviewed: false` dan tidak menambahkan fakta baru berstatus `verified: true` tanpa URL.
   - `adb devices` kosong (`0 perangkat`) sehingga seluruh fitur berstatus **BELUM DIUJI DI PERANGKAT** (langkah uji manual lengkap tersedia di `docs/UJI_MANUAL.md`).

### Bukti Gerbang Final
- Perintah: `$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"; .\gradlew.bat assembleDebug testDebugUnitTest lintDebug`
- Hasil: `BUILD SUCCESSFUL in 6m 31s` (**0 compiler warnings**)
- Jumlah tes: **72 unit test** (26 test suite), **0 gagal, 0 dilewati**; `lintDebug` lulus (0 error, seluruh warning temuan audit bersih); 0 import `android.*` di `domain/` & `core/`.
- APK Debug terbaru: `app\build\outputs\apk\debug\app-debug.apk` (69,56 MB).
- Status perangkat: **BELUM DIUJI DI PERANGKAT**.

---

## V4 R1 — Data Aman, Kisi-kisi 674/2026 & Perbaikan C1–C12 (SELESAI)

### Yang Dikerjakan
- **Gerbang Mutu & Generator (C1–C4, C12)**: `checkBank` + `GuessabilityAuditor` + `OptionTextClassifier`; perbaikan figural (orthogonal 2×2+1, `L_SHAPE` 2:1), kata baku & kalimat efektif (`COMMA_WORD_POSITION` hilang, panjang setara), `NumericOptionBuilder` & `TemplateEngine` rank merata 0..4, silogisme (opsi 15 kar + sinonim premis), perbandingan kuantitatif (seimbang A/B/C/D ~25%), induktif (`gcdLong` digit akhir seragam), serta `AlgebraFormatter` bebas `"+ -"`. **47/47 generator & template lolos 2.000 seed**.
- **Kisi-kisi 674/2026 & C5–C11**:
  - Menambah `OLAHRAGAWAN_BERPRESTASI` (tanpa angka ambang tetap) dan label `"Perkiraan Kuota Simulasi"`; fallback arsip lama `ANALOGI_KATA`/`KETIDAKSAMAAN_GAMBAR`.
  - **C5/C8**: tes parsial/mini tidak memakai ambang penuh; grafik tren & ringkasan skor sesi hanya menghitung Try Out SKD penuh 110 soal.
  - **C6**: `completeAttemptIfInProgress` atomik di dalam transaksi (`AttemptFinishConcurrencyTest`: 8 korutin paralel → tepat 1 pemenang).
  - **C7**: `LifecycleEventObserver` + `recordTimeSpent` merekam waktu saat pindah tanpa menjawab dan saat `ON_PAUSE`/`ON_STOP`.
  - **C9**: `QuestionMetaRow` ringan tanpa `payloadJson` + Efraimidis-Spirakis `PriorityQueue` (**43 ms** memilih 110 dari 50.000 soal).
  - **C10**: tolak timpa ID beda paket, tolak kembar antarpaket, nonaktifkan soal yang dihapus dari paket baru sambil menjaga `reportedWrong`.
  - **C11**: cadangan `schemaVersion = 2` (kompatibel v1) memuat paket & soal impor/AI.
  - **Audit**: 0 izin `INTERNET`, 0 `TODO()`, 0 huruf opsi pada 349 pembahasan paket, dialog peringatan soal kosong pada mode Paket.

### Bukti Gerbang R1
- `assembleDebug testDebugUnitTest lintDebug` → **BUILD SUCCESSFUL** (**81/81 unit test** lulus, 0 error lint).
- `connectedDebugAndroidTest` di `Pixel_7_Pro` (AVD) → **3/3 lulus** (`ExampleInstrumentedTest`, `AttemptFinishConcurrencyTest`, `RoomMigrationInstrumentedTest`).
- `apksigner verify --print-certs` → SHA-256 sama persis (`bbf97ba48e7aa77537aa869cbdcd5dc72bea717f6708f82c2dd7cd2d58d5f6af`) antara `rilis\sebelum-v4.apk` dan `rilis\skd-master-r1.apk` (72.695.579 byte).
- Uji upgrade in-place di `Pixel_7_Pro`: progres (`1 hari beruntun`, `1 / 20 soal hari ini`, `Lanjutkan Terakhir`, `TKP 5.00/5`) utuh, Logcat 0 crash/exception `skdmaster`, screenshot terang & gelap terverifikasi (`r1_after_upgrade_light.png`, `r1_livetest_light.png`, `r1_livetest_dark.png`).
- **Belum selesai (masuk R2–R5)**: bank soal statis lama (17/18 submateri) masih gagal `checkBank` sampai ditulis ulang di R2–R3; mesin anti-ulang permanen Room v7 & Try Out bersegel (R2); perluasan generator TIU ≥ 30.000 variasi unik (R2); Diagnostik, Latihan Hari Ini, Yakin/Ragu/Tebak, Buku Kesalahan & M1 (R3); tempo 54 dtk, indikator Siap, auto-backup SAF & M2 (R4–R5).

---

## V4 R2 — Anti-Ulang Room v7, Gerbang 100% Hijau, Kunci Terpercaya & 37.338 Variasi TIU (SELESAI)

### Yang Dikerjakan
- **Mesin Anti-Ulang Room v7 (`exposure_ledger`)**: migrasi `MIGRATION_6_7` + skema `7.json` (menambah `exposure_ledger` dengan constraint unik `exposureKey`, `mistake_entries` siap R3, `familyId`, `conceptId`, `sealedForTryOut`, `verificationLevel`, `confidence`, `answerOrderIndex`, `reason`). Backfill otomatis hanya menyalin `attempt_items` bertipe `STATIC` (via `JOIN questions`). Paparan dicatat saat soal **tampil** (`markItemDisplayed`), tanpa daur ulang diam-diam (`VariationMemoryResolver` & `WeightedQuestionSelector`), Try Out bersegel + tampilan `"Try Out segar tersisa: N"`.
- **Perbaikan `LiveTestComposer`**: entri generator/template dinamis dapat mengisi beberapa slot berbeda dalam satu Try Out dengan jaminan 0 duplikat `seenRendered`/`permanentlyExposedKeys`.
- **Perluasan 10 Generator TIU (Section 10)**: `SILOGISME` 13 mood (+120 triple `logic_pools.json`), `INDUKTIF` 10 pola, `ANALITIS` 8 struktur/skenario (termasuk duduk melingkar & bagi 2 tim), `BERHITUNG` 10 jenis, `DERET_ANGKA` 15 pola, `PERBANDINGAN_KUANTITATIF` 10 keluarga, `SOAL_CERITA` 25 jenis (dengan verifikasi hari kalender eksak), `FIGURAL_SERIAL` 8 pola, `FIGURAL_ANALOGI` 8 pola (plus `mirrorVertical` & perbaikan `extra` di `buildMirrorAnalogy`), `FIGURAL_MATRIKS` 10 aturan gabungan.
- **Kunci Terpercaya & Panduan Soal**: verifikasi KBBI (`alpa`/`alfa`, `bus`/`bis`, `formal`/`formil` diganti `kuesioner`/`kuisioner`, `masjid`/`mesjid`, `saksama`/`seksama`), `content/sources/kbbi_eyd_verifikasi.md`, `scripts/verify_source_quotes.py` (`--self-test` 5/5), `docs/PANDUAN_SOAL.md`, `scripts/check_static_pack.py` (dengan Naive Bayes & `--by-sub`), dialog pilihan alasan lapor soal salah + ekspor JSON + disclaimer TKP.
- **Rapikan 12 Paket Soal Statis**: seluruh 18/18 submateri statis dirapikan (panjang setara, nol konjungsi berlebih, nol kata mutlak/negatif pembocor, suara aktif/pasif seimbang, `reviewed: false` jujur). `tiu-ana-001` diseragamkan ke nama 4 huruf (`Andi, Budi, Cika, Dini, Eka`).

### Bukti Gerbang R2
- `$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"; .\gradlew.bat assembleDebug testDebugUnitTest lintDebug checkBank` → **BUILD SUCCESSFUL in 1m 55s**:
  - **84/84 unit test** (29 suite, 0 gagal, 0 dilewati; termasuk `StaticQuestionResolverTest` uji keseragaman A–E 10.000 seed, `AntiRepeatStressTest`, `Tahap4BankAndLiveTestDiversityTest` **0% overlap**).
  - **`lintDebug`**: **0 error** (`86 Warning, 2 Hint`).
  - **`checkBank`**: **18/18 submateri statis PASS** (termasuk Naive Bayes tanpa stem), **47/47 generator & template PASS** (2.000 seed/entri), **C12 `'+ -'` = 0**, **`PlantedDefectMetaTest` 5/5 (100%)**, **`TiuUniquenessAuditTest` 37.338 variasi unik TIU** (setiap submateri ≥ 1.814).
- `connectedDebugAndroidTest` di `Pixel_7_Pro` (AVD Android 17) → **BUILD SUCCESSFUL** (3/3 PASS: `ExampleInstrumentedTest`, `AttemptFinishConcurrencyTest`, `RoomMigrationInstrumentedTest` v1→v7 + verifikasi backfill `STATIC:q1` masuk & `STATIC:g1` tidak masuk).
- `apksigner verify --print-certs` → SHA-256 sama persis (`bbf97ba48e7aa77537aa869cbdcd5dc72bea717f6708f82c2dd7cd2d58d5f6af`) antara `rilis\sebelum-v4.apk` dan `rilis\skd-master-r2.apk` (73.304.551 byte).
- Uji upgrade in-place `sebelum-v4.apk` → `skd-master-r2.apk` di `Pixel_7_Pro`: progres utuh (`1 hari beruntun`, `1 / 20 soal hari ini`, `Lanjutkan Terakhir`, `TWK & TIU: Benar 1 • Akurasi 100.0%`), tab Live Test menampilkan **`Try Out segar tersisa: 3 (berdasarkan submateri paling tipis)`**, Logcat **0 crash/exception** `skdmaster`. *Catatan: PNG hasil redirect PowerShell `>` ter-encode UTF-16LE sehingga dihapus; verifikasi tampilan R2 memakai dump XML UI.*
- **Lanjut ke R3**: tanggal ujian bawaan 2 Feb 2027, Diagnostik awal, tombol "Latihan Hari Ini", Yakin/Ragu/Tebak, Buku Kesalahan, pembahasan terstruktur + cara tercepat, dan pabrik soal TWK/TKP menuju M1 (TWK ≥ 750, TKP ≥ 900).

---

## V4 R3 — Diagnostik, Latihan Hari Ini, Yakin/Ragu/Tebak & Buku Kesalahan (SELESAI; M1 Pabrik Soal BELUM)

### Yang Dikerjakan
- **Tanggal ujian bawaan `2 Feb 2027`**: `UserPreferences.DEFAULT_EXAM_DATE_EPOCH_DAY` (memakai `LocalDate.of(2027, 2, 2).toEpochDay()`) dipakai di `HomeViewModel` bila pengguna belum memilih tanggal sendiri.
- **Peta Penguasaan Jujur & `Yakin`/`Ragu`/`Tebak`**: `MasteryCalculator` hanya menghitung **kemunculan pertama** per soal/variasi dan mengecualikan jawaban bertanda `TEBAK` (termasuk di `QuestionStat` agar tebakan beruntung tidak meluluskan pengulangan berjarak).
- **`Diagnostik Awal (21)` & `Latihan Hari Ini`**: `TodayPlanCalculator` menyusun campuran 15–20 soal dengan prioritas `(target - mastery) × bobot` (2 TWK + 2 TIU + 2 TKP terlemah), menganjurkan Try Out penuh saat H-21..H-2, dan otomatis beralih ke ulasan ringan 10 soal saat H-1.
- **`Buku Kesalahan`**: `MistakeRepositoryImpl`, `MistakeBookViewModel`, `MistakeBookScreen` (`AppRoute.MistakeBook`) — auto-mencatat jawaban salah / TKP < 5 / `TEBAK`, chip sebab 1 ketukan (`Belum paham`, `Salah hitung`, `Terjebak`, `Kehabisan waktu`), tautan `Buka Materi`, tombol `Soal Saudara` (soal baru belum pernah tampil), dan toggle `Tandai Paham`.
- **Disclaimer TKP**: ditambahkan pula pada kartu pembahasan `PracticeSessionScreen`.
- **Pembersihan Git**: menghapus `scripts/__pycache__/check_static_pack.cpython-314.pyc` dari indeks dan menambah `__pycache__/` + `*.pyc` ke `.gitignore`.

### Bukti Gerbang R3
- `assembleDebug testDebugUnitTest lintDebug` → **BUILD SUCCESSFUL in 2m 25s** (**87/87 unit test** lulus di 30 suite, `lintDebug` **0 error**, 88 Warning / 2 Hint).
- `rilis\skd-master-r3.apk` tersimpan (73.984.811 byte).
- **Catatan jujur M1 (`V4-R3.M1`)**: stok statis terverifikasi saat ini **TWK 121 (+26 fakta +152 data bahasa)** dan **TKP 144**; target M1 (TWK ≥ 750, TKP ≥ 900, ≥ 150/submateri) belum tercapai dan dicatat `BELUM` sampai batch pabrik soal berikutnya lolos penuh `checkBank` & verifikasi sumber.
- **Lanjut ke R4**: Selesai (lihat bagian di bawah).

---

## V4 R4 — Tempo ±54 dtk, Target 440 & "Siap", Banding Urutan, Auto-Backup SAF & Verifikasi Ilustrasi (SELESAI)

### Yang Dikerjakan
- **Tempo ±54 dtk/soal (`V4-R4.TEMPO`)**: chip `Tempo: Xd / 54d` (hijau ≤54 dtk, kuning 55–75 dtk, merah >75 dtk) di `LiveTestSessionScreen`, sakelar hidup/mati di Pengaturan (`showTempoIndicator`), tombol latihan **`Lewati`** (menandai ragu-ragu lalu lompat ke soal kosong berikutnya), **Laporan Tempo Lambat (>54 dtk/soal)** di Statistik, serta pencatatan `answerOrderIndex` dan **Perbandingan Skor Menurut Urutan Pengerjaan (Awal vs Akhir)** di `ResultScreen`.
- **Analisis Target 440 & Indikator "Siap" (`V4-R4.ANAL`)**: `ReadinessCalculator` + `StatsReadinessCards.kt` menampilkan selisih terhadap target 440 (TWK ≥ 110, TIU ≥ 135, TKP ≥ 195); status **`Siap`** aktif **hanya bila 3 Try Out penuh 110 soal terakhir semuanya mencapai target**; selalu mengingatkan `"Lolos ambang belum tentu lulus."` tanpa klaim jaminan/persentase lulus.
- **Cadangan Otomatis SAF (`V4-R4.AUTO`)**: `AutoBackupTrigger.kt` menulis/memperbarui `skd_master_auto_backup.json` ke folder pilihan pengguna (`OpenDocumentTree` + `takePersistableUriPermission`) setiap kali sesi selesai (`updatedRows == 1`, di luar transaksi DB, tanpa izin penyimpanan tambahan).
- **Materi & 17 Vector Drawable (`V4-R4.MAT`)**: 21/21 materi belajar aktif di `lessons_skd_2026.json` (`LessonValidationTest` lulus); seluruh 17/17 Vector Drawable (3 `ic_launcher_*` + 14 `img_*`) terpasang dan tampil tajam di mode terang maupun gelap.
- **Temuan Uji Perangkat & Perbaikan**: tangkapan layar `r4_ltsession_light.png` mendapati tombol `Ragu-ragu` membungkus vertikal akibat 4 tombol dalam satu baris bawah. Diperbaiki dengan memindahkan `Lewati` menjadi chip di baris metadata di samping chip tempo sehingga bilah bawah kembali rapi berisi 3 tombol (`Sebelumnya`, `Ragu-ragu`, `Lanjut`).

### Bukti Gerbang R4
- `$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"; .\gradlew.bat assembleDebug testDebugUnitTest lintDebug checkBank` → **BUILD SUCCESSFUL in 1m 57s**:
  - **91/91 unit test** lulus (termasuk `ReadinessCalculatorTest` 3/3, `LiveTestSessionViewModelTest` `skipForLater`, `SettingsViewModelTest`).
  - **`lintDebug`**: **0 error** (`91 Warning, 2 Hint`).
  - **`checkBank`**: **18/18 submateri statis PASS**, **47/47 generator & template PASS** (2.000 seed/entri), **C12 `'+ -'` = 0**, **`PlantedDefectMetaTest` 5/5**, **`TiuUniquenessAuditTest` 37.338 variasi unik TIU**.
- `apksigner verify --print-certs` → SHA-256 sama persis (`bbf97ba48e7aa77537aa869cbdcd5dc72bea717f6708f82c2dd7cd2d58d5f6af`) antara `rilis\sebelum-v4.apk` dan `rilis\skd-master-r4.apk` (**74.666.535 byte**).
- Uji upgrade in-place `sebelum-v4.apk` → `skd-master-r4.apk` di `Pixel_7_Pro` (Android 17 AVD): progres utuh (`1 hari beruntun`, `1 / 20 soal hari ini`, `H-37 hari`, `2 Feb 2027`), rotasi landscape OK, process death di tengah Try Out kembali tepat ke soal #1 & sisa waktu aktual, huruf besar 1,3× tanpa teks terpotong, screenshot terang & gelap terverifikasi (`r4_home_light.png`, `r4_ltsession_fixed_dark.png`, `r4_stats_light.png`, `r4_home_largefont.png`, `r4_settings_real_light.png`, `r4_settings_real_dark.png`), Logcat **0 crash/exception** `skdmaster`. *Catatan: tangkapan layar ulang bilah bawah Live Test pasca-perbaikan (`r4_lt_bottom_fixed.png`) sempat tertahan di layar Pengaturan sehingga akan diverifikasi visual kembali pada uji akhir R5; temuan mutu soal lama (pengecoh terlalu jelas negatif pada 2 soal TWK yang tampil di screenshot) dicatat untuk diaudit/ditulis ulang di R5.*
- **Lanjut ke R5**: Selesai sebagian (audit independen, perbaikan 5 temuan `TINGGI`, +60 soal baru & APK final R5 selesai; target pabrik soal M1/M2 masih `BELUM` — lihat di bawah).

---

## V4 R5 — Batch Soal Baru, Pembersihan Kebocoran Lama, Audit Independen 220 Soal & APK Final (R5 SELESAI; M1/M2 BELUM)

### Yang Dikerjakan
- **Batch Pabrik Soal R5 (+60 soal baru, `reviewed: false`)**:
  - `pack_twk_r5_batch1.json` (**30 soal TWK**: 6 per submateri, kasus terapan & bacaan Bahasa Indonesia 3–5 kalimat, pengecoh masuk akal tanpa kata negatif ekstrem, 3 kutipan terverifikasi di `content/sources/` via `verify_source_quotes.py`).
  - `pack_tkp_r5_batch1.json` (**30 soal TKP**: 5 per submateri, isu ASN modern: layanan digital, privasi data, AI bertanggung jawab, hoaks, netralitas digital).
- **Perbaikan `checkBank` & Kebocoran Klasifikasi Lintas Batch**:
  - Menambahkan `inputs.dir(layout.projectDirectory.dir("src/main/assets"))` ke task `checkBank` di `app/build.gradle.kts` agar perubahan JSON tidak pernah terlewat sebagai `UP-TO-DATE`.
  - Merapikan 22 soal `pack_twk_bela_negara_v2.json` (`BELA_NEGARA`: `0,387 → 0,258`) dan 32 soal `pack_tkp_v2_batch1/3/4.json` (`PELAYANAN_PUBLIK`: `3,966 → 2,724`, `PROFESIONALISME`: `3,793 → 3,000`).
- **Audit Independen Subagent Baru (`V4-R5.AUD`, 220 soal acak `seed=20261227`)**:
  - **0 `KRITIS`**, **5 `TINGGI` (seluruhnya diperbaiki)**, **7 `SEDANG` (perbaikan utama diterapkan)**.
  - Memperbaiki backup/restore (`confidence`, `answerOrderIndex`, `familyId`, `conceptId`, `sealedForTryOut`, `verificationLevel`, filter yatim `mistakeEntries`, perlindungan/backfill backup v1), status terlihat `AutoBackupTrigger` (`lastAutoBackupStatus` di Pengaturan), kepatuhan `TEBAK` di `finishAttempt`, transaksi + penjaga `IN_PROGRESS` di `recordAnswer`, penulisan `recordQuestionMemory` hanya saat tampil (`markItemDisplayed`, `sessionSeq` per sesi), `RawQuestionJson` (`sourceFile`/`sourceRef`/`sourceQuote`), serta mutu `tkp-r5-b1-020`, `tkp-r5-b1-028`, `tkp-ext-pro-03`, dan kutipan `twk-r5-b1-030`.

### Bukti Gerbang Final R5
- `python scripts/verify_source_quotes.py app/src/main/assets/packs/pack_twk_r5_batch1.json` → `OK: checked=3 quotes, issues=0`.
- `$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"; .\gradlew.bat assembleDebug testDebugUnitTest lintDebug checkBank` → **BUILD SUCCESSFUL in 2m 53s**:
  - **91/91 unit test** lulus (termasuk `StarterPackValidationTest` ketat dan `ProgressBackupSerializerTest` yang diperluas).
  - **`lintDebug`**: **0 error** (`91 Warning, 2 Hint`).
  - **`checkBank`**: **18/18 submateri statis PASS**, **47/47 generator & template PASS**, **C12 `'+ -'` = 0**, **`PlantedDefectMetaTest` 5/5 (100%)**, **`TiuUniquenessAuditTest` 37.338 variasi unik TIU**.
- `apksigner verify --print-certs` → SHA-256 sama persis (`bbf97ba48e7aa77537aa869cbdcd5dc72bea717f6708f82c2dd7cd2d58d5f6af`) antara `rilis\sebelum-v4.apk` dan `rilis\skd-master-r5.apk` (**74.675.499 byte**).
- Uji emulator `Pixel_7_Pro` (install `-r` di atas R4): auto-submit banner muncul nyata (`"Live Test Sebelumnya Dikumpulkan Otomatis"`), **`Try Out segar tersisa: 3`** (naik dari 2), `Buku Kesalahan (1)`, `1 hari beruntun`, `2 / 20 soal hari ini`, `H-37 hari`, terang/gelap OK (`r5_ltsession_light.png`, `r5_ltsession_dark.png`), Logcat **0 crash/exception** `skdmaster`.
- **Target yang belum tuntas (jujur)**: `V4-R3.M1` (TWK 151/750, TKP 174/900) dan `V4-R5.M2` (151/1.500, 174/1.800) belum tercapai; sumber PDF/HTML primer belum terunduh (DNS sandbox diblokir); 346/346 soal statis masih `reviewed: false` (menunggu tinjauan manusia); tangkapan ulang layar sesi aktif Live Test (bilah bawah 3 tombol) akan terlihat langsung saat pengguna memulai Try Out baru.

---

## V4 R5 Audit #2 — Perbaikan 8 Bug & Kekurangan Tambahan + Rebuild Bersih `--no-build-cache` (SELESAI)

### Yang Diperbaiki
- **`TextGenerators.kt`**: menghapus `reviewed = true` / `reviewed = target.verified` → seluruhnya `reviewed = false`.
- **`QuestionResolutionService.kt`**: meneruskan `verificationLevel` & status `reviewed` secara terpusat ke `ResolvedQuestion`.
- **`LessonRepositoryImpl.kt`**: menyalin `familyId`, `conceptId`, `sealedForTryOut`, `verificationLevel` pada `QuestionEntity.toStored()`.
- **`SettingsSections.kt`**: menampilkan **`2 Feb 2027 (bawaan)`** (bukan `"Belum diatur"`).
- **`AttemptRepositoryImpl.kt`**: menghapus fungsi mati `recordQuestionMemory`.
- **`ProgressBackupRepositoryImpl.kt` + `Daos.kt`**: menghapus paket/soal non-asset lama sebelum restore `v2` (`ASSET:%` tetap aman).
- **`LiveTestComposer.kt` + `LiveTestHubViewModel.kt` + `LiveTestScreen.kt`**: menambah kartu **`Perkiraan Stok per Submateri (Hari)`** (Bagian 10 `TUGAS_V4.md`).
- **Bank soal**: menulis ulang 9 item TWK/TKP berpengecoh terlalu jelas + 32 opsi skor-5 TKP berkoma-tiga → **`0` temuan** pengecoh kartun & **`0` temuan** koma-tiga TKP skor-5.
- **Tangkapan build/DEX di emulator**: crash `NoClassDefFoundError: SkdMasterApp_GeneratedInjector` akibat cache Gradle bentrok berhasil terdeteksi saat uji hidup, lalu diatasi tuntas dengan **`clean assembleDebug --no-build-cache`** + verifikasi `dexdump` (`classes3.dex`) + uji hidup `Pixel_7_Pro` (`COLD` 7,1 dtk, Logcat 0 crash).

### Bukti Final Audit #2
- `clean assembleDebug --no-build-cache`: **BUILD SUCCESSFUL in 1m 15s** (43/43 executed), `rilis\skd-master-r5.apk` (**72.884.368 byte**, SHA-256 sama persis dengan `sebelum-v4.apk`).
- `testDebugUnitTest` (**91/91**), `lintDebug` (**0 error**, 94 warning, 2 hint), `checkBank` (**18/18 statis + 47/47 dinamis + 5/5 meta-test + 37.338 variasi TIU**), `verify_source_quotes.py` (**3/3 OK**).
- Screenshot terverifikasi: `r5f_settings_default_date.png` (`2 Feb 2027 (bawaan)`) & `r5f_livetest_stock_days.png` (`Pelayanan Publik: 28 soal statis (~19 hari)`, dll.). Logcat **0 crash**.

---

## Pabrik Soal R5 Batch 2 & Batch 3 (+120 Soal Baru → Total 466 Statis, Try Out Segar 5)

- **Batch 2 (`e1c0024`, +60 soal)**: `pack_twk_r5_batch2.json` (+30 TWK: 8 BI, 6 NAS, 6 INT, 5 BN, 5 EK) & `pack_tkp_r5_batch2.json` (+30 TKP: 6 PEL/PRO/RAD, 4 JK/SB/TIK). Try Out segar naik `3 → 4`.
- **Batch 3 (+60 soal)**: `pack_twk_r5_batch3.json` (+30 TWK: 6/submateri) & `pack_tkp_r5_batch3.json` (+30 TKP: 5/submateri). Try Out segar naik **`4 → 5`**.
- **Standar mutu seluruh 120 soal baru**: `reviewed: false`, `verificationLevel: "UNVERIFIED"`, kunci `a..e` rata 6-6-6-6-6 per pack, spread panjang ≤ 8 karakter, **0** koma-tiga, **0** konjungsi/kata mutlak/negatif/kata kunci TKP/pengecoh kartun, **0** duplikat lintas seluruh bank.
- **Stok statis saat ini (`466` item + `63` entri dinamis = `529` item)**:
  - **TWK = 211** (`NASIONALISME 43`, `INTEGRITAS 43`, `BELA_NEGARA 42`, `EMPAT_KONSENSUS 42`, `BAHASA_INDONESIA 41`) + 26 fakta + 152 data bahasa.
  - **TKP = 234** (`PELAYANAN_PUBLIK 40`, `PROFESIONALISME 40`, `ANTI_RADIKALISME 40`, `JEJARING_KERJA 38`, `SOSIAL_BUDAYA 38`, `ADAPTASI_TIK 38`).
  - **TIU = 21 statis** + **37.338 variasi unik** (10 generator).
- **Bukti gerbang penuh Batch 3**: `assembleDebug testDebugUnitTest lintDebug checkBank` → **BUILD SUCCESSFUL in 1m 27s** (**91/91 unit test**, `lintDebug` 0 error, `checkBank` **18/18 statis PASS** — `BAHASA_INDONESIA 0,122`, `BELA_NEGARA 0,286`, `EMPAT_KONSENSUS 0,310`, `INTEGRITAS/NASIONALISME 0,326`, `PROFESIONALISME 3,225`, `ADAPTASI_TIK 3,395`, `PELAYANAN_PUBLIK 3,400`, `JEJARING_KERJA 3,421`, `ANTI_RADIKALISME 3,450`, `SOSIAL_BUDAYA 3,526`, 7 TIU `0,000` — **47/47 dinamis PASS**, meta-test **5/5**, **37.338 variasi TIU**). `rilis\skd-master-r5.apk` diperbarui (`72.942.777` byte).
- **Target tersisa**: M1 (TWK `211/750`, TKP `234/900`), M2 (TWK `211/1.500`, TKP `234/1.800`), serta verifikasi ganda AI/sumber primer & tinjauan manusia.

---

## Audit & Penyempurnaan Menyeluruh V4 WP0–WP7 (28 Desember 2026)

### Ringkasan Perbaikan & Komit
- **WP0 (`ec7e32d`)**: Perbaikan `PlantedDefectMetaTest.runPython` (lewati stub Windows Store, utamakan `py`) dan batas 4 opsi `0,35` pada `scripts/check_static_pack.py`.
- **WP1 (`d9fe35e`)**: 4 ringkasan sumber resmi baru di `content/sources/` (`uud_1945_ringkasan.md`, `uu_23_2019_bela_negara.md`, `uu_24_2009_lambang_negara.md`, `uu_20_2023_asn.md`), perbaikan KBBI/UUD/Bela Negara/`twk_facts.json`, `VerificationBadgeRow`, `ReportWrongReasonDialog`, `result_tkp_disclaimer`, dan bug alasan `getReportedVariations`.
- **WP2 (`de0c795`)**: Penegakan `familyId` (`STATIC` + `TwkFactGenerator`), isolasi ketat segel Try Out, pengulangan berjarak tingkat konsep, pemuatan contoh materi hemat memori, replay eksplisit & soal saudara, perbaikan race `ResultViewModel`, skema Room v7 terjaga.
- **WP3 (`635b282`)**: Reset 63 entri dinamis `reviewed: true` → `false`, tambah 5 verifier `DERET_ANGKA` + `InductiveVerifier` + `FiguralVerifier.verifyUnambiguousPrompt`, seimbangkan `SyllogismGenerator`, perketat `BankQualityGateTest` (trigram lintas paket, `verify_source_quotes.py`, CV tanpa kebocoran).
- **WP4a (`9f5ed2d`) & WP4b (`8f233d2`)**: `MasteryMapCard` (21 submateri), `MistakeCauseBreakdownCard`, Ambang vs Target 440, pesan eksplisit *"tidak ada pengurangan nilai (minus)"*, perbaikan `TodayPlanCalculator` H-0/H-1, `DatePicker` bawaan `2 Feb 2027`, pembersihan baris 2024 usang, perbaikan `DUPLICATE_INTRA_PACK` (`prev.active` terjaga), backfill `VAR:` & cek izin SAF, perbaikan `computeStockBySubCategory` (hitung seluruh soal statis belum tampil), serta pemecahan 4 file Kotlin terbesar (`NumericGenerators.kt`, `ProgressBackupRepositoryImpl.kt`, `ResultScreen.kt`, `AttemptRepositoryImpl.kt`).
- **WP5 (`2966dfd`)**: Pengayaan **21/21 materi belajar** (`TIPS` `"Cara Cepat"` + sitasi resmi) dan **466/466 soal statis** (pembahasan peringkat 5..1 TKP, kontras pengecoh TWK/TIU, 59 `conceptId` tanpa singleton, +18 `OFFICIAL_SOURCE`).
- **WP6 (`3e99215`)**: Tambah Batch 4 & 5 (**+120 soal** → total **`586` statis + `65` dinamis**), perbaiki cacat hukum `twk-r5-b4-014` sesuai UU 23/2019 Pasal 4 ayat (2)-(3) (diverifikasi ulang 2 pemeriksa buta), selesaikan **Kerjakan Buta** (`150/150 TWK`, `150/206 TKP`; 56 gagal ditahan `UNVERIFIED`), segel **`225` soal terverifikasi** (**3 Try Out penuh**, `familyId` unik/submateri, sisa ≥ 26/sub untuk Latihan), perbarui `docs/PANDUAN_SOAL.md` §2.1 & `content/STATE.json`, tambah tes `sealedTryOutPoolIsVerifiedAndSupportsThreeFreshTryOuts`.
- **WP7 Audit Akhir (`8f114bf`)**: Audit independen bersih (`4329d9ba`, 220 soal acak + >50 baca penuh) menemukan `0 KRITIS`, `2 TINGGI`, `2 SEDANG`, `3 RENDAH`. Memperbaiki `tiu-sil-002` (*modus tollens*), `tiu-sil-001/003`, 10 penjelasan TKP Batch 4–5 yang menyimpang, `tkp-r5-b5-015`, dan `twk-r5-b4-016/017/029`.

### Bukti Gerbang Final WP7
- `clean assembleDebug --no-build-cache`: **BUILD SUCCESSFUL in 8m 59s** (43/43 executed).
- `testDebugUnitTest --rerun-tasks`: **BUILD SUCCESSFUL in 6m 56s** (**92/92 PASS**, 31 suite, 0 fail, 0 skip, 34/34 task executed).
- `lintDebug`: **0 error** (`106 warning, 0 notes` SARIF).
- `checkBank`: **18/18 submateri statis PASS**, **49/49 generator/template + 3/3 pengklasifikasi teks PASS**, `C12 = 0`, trigram lintas paket = `0`, **`verify_source_quotes = 58/58 OK`**, **`PlantedDefectMetaTest = 5/5 (100%)`**, **`TiuUniquenessAuditTest = 37.455 variasi unik TIU`**, **`sealedTryOutPoolIsVerifiedAndSupportsThreeFreshTryOuts` PASS**.
- `dexdump`: `SkdMasterApp_GeneratedInjector` ada di `classes3.dex` (8 hits).
- `rilis\skd-master-v4-final.apk`: **`73.223.132` byte** (SHA-256 keystore debug mesin ini: `ae1f71cf00160b445795a387999c609597056f5d52bb9489f649807e34e15ba0`).
- **Uji Emulator `Medium_Phone_API_37.0` (Android 17)**:
  - `connectedDebugAndroidTest`: **3/3 PASS** (`0` fail, `0` skip).
  - `adb install -r rilis\skd-master-v4-final.apk` → `Success`; `COLD` launch (`LaunchState: COLD`, `TotalTime: 13824 ms` di AVD perangkat lunak); **Logcat 0 crash/ANR/FATAL `skdmaster`**.
  - Terverifikasi screenshot biner asli & XML dump: Beranda terang/gelap/font 1,3× (`H-36 hari • 2 Feb 2027`), Pengaturan gelap (`2 Feb 2027 (bawaan)`), Hub Live Test (`Try Out segar tersisa: 3`, stok `50 soal (~34 hari)` & `48 soal (~38 hari)`), Sesi Live Test (potret, lanskap, dialog kumpul `"tidak ada pengurangan nilai (minus)"`), **ketahanan process death** (`force-stop` → kartu `Lanjutkan Live Test • Sisa waktu sekitar 98 menit` & jawaban soal #1 tersimpan), serta `Hasil & Pembahasan` (21 kuota submateri tepat & badge `Belum ditinjau`).
  - Catatan visual kecil: pada potret 1080px, chip `Lewati` di baris chip metadata Live Test terpotong tepi kanan (`Lewa`) namun tetap bisa digeser dan tampil penuh di mode lanskap; layar `Statistik` hanya terambil pada status kosong (`Belum ada sesi dikerjakan`).
- **Hal yang belum selesai / peringatan jujur**:
  - **Uji Tanpa Stem LLM Batch 4+5 GAGAL** (`TWK 57/60 = 0,950 > 0,35`, `TKP 234/60 = 3,900 > 3,60`).
  - **M1 (`TWK 271/750`, `TKP 294/900`) & M2 (`1.500 / 1.800`)** belum tercapai.
  - **`reviewed: true = 0`** (hanya manusia yang boleh menandai tinjauan manusia).
  - **`rilis\sebelum-v4.apk`** tidak ada di mesin lokal ini; SHA-256 keystore debug mesin ini berbeda dari mesin sebelumnya (`C:\Users\nesar`: `bbf97ba4...`). Ekspor Cadangan Progres (JSON) wajib sebelum menimpa APK lama dari mesin berbeda.
  - PDF mentah resmi JDIH/KBBI belum terunduh (berkas `content/sources/` berupa ringkasan verifikasi).

---

## Integrasi 12 Ilustrasi Vector Drawable Baru (28 Desember 2026)

- **Pilihan terbaik dari 3 akun Claude (36 XML diaudit, 0 error palet/tag/AAPT2)**:
  - **11 file dari akun #3**: `img_buku_kesalahan_kosong`, `img_diagnostik`, `img_latihan_hari_ini`, `img_kesiapan_belum`, `img_stok_habis`, `img_waktu_habis`, `img_lanjutkan_sesi`, `img_cadangan_progres`, `img_offline`, `img_lapor_soal`, `img_peta_penguasaan`.
  - **1 file dari akun #4**: `img_kesiapan_siap` (target merah-putih serasi dengan `img_beranda_hero.xml` + 3 bintang simetris).
- **Integrasi Compose tanpa tint + 12 `contentDescription` (`strings.xml`)**:
  - `HomeScreen.kt` (`img_latihan_hari_ini`), `HomeDashboardCards.kt` (`img_lanjutkan_sesi`), `MistakeBookScreen.kt` (`img_buku_kesalahan_kosong`), `StatsReadinessCards.kt` (`img_kesiapan_siap`/`img_kesiapan_belum`), `StatsMasteryAndMistakeCards.kt` (`img_diagnostik`/`img_peta_penguasaan`/`img_buku_kesalahan_kosong`), `LiveTestScreen.kt` (`img_waktu_habis`/`img_lanjutkan_sesi`/`img_stok_habis`), `LessonBlockRenderer.kt` (`img_stok_habis`), `SettingsSections.kt` (`img_cadangan_progres`), `SettingsScreen.kt` (`img_offline`), `QuestionFeedbackComponents.kt` (`img_lapor_soal`).
- **Gerbang penuh**:
  - `clean assembleDebug --no-build-cache`: **BUILD SUCCESSFUL in 4m 50s** (43/43 executed).
  - `testDebugUnitTest lintDebug checkBank`: **BUILD SUCCESSFUL in 6m 5s** (`92/92` unit test PASS, `lintDebug` **0 error** / 106 warning / **`unused_new_drawables=[]`**, `checkBank` 18/18 statis + 49/49 GEN+TPL + 3/3 clf + 58/58 kutipan + 5/5 meta-test + **37.455 variasi unik TIU** + segel 225/3 Try Out).
  - APK diperbarui: `rilis\skd-master-v4-final.apk` (**`73.287.469` byte**).
- **Uji visual nyata di `Medium_Phone_API_37.0` (Android 17)**:
  - Terpasang via `adb install -r` (progres sebelumnya `1 / 20 soal hari ini` & `110 soal baru` utuh).
  - Cold launch bersih `12,4 dtk`, Logcat **0 crash/ANR/FATAL `skdmaster`**.
  - Screenshot terang & gelap tajam tanpa cacat: Beranda (`img_latihan_hari_ini`), Pengaturan (`img_cadangan_progres`), dan **Statistik terisi** (`img_kesiapan_belum`, `img_peta_penguasaan`, `Perbandingan Ambang vs Target (Umum)`, `"Lolos ambang belum tentu lulus."`).
  - *Catatan jujur*: layar `Buku Kesalahan` kosong, dialog `img_lapor_soal`, `img_kesiapan_siap`, `img_diagnostik`, `img_waktu_habis`, `img_stok_habis`, dan bagian paling bawah Pengaturan (`img_offline`) sudah lulus kompilasi & lint `UnusedResources=0`, namun belum difoto ulang di emulator pada putaran ini.

---

## Pabrik Soal R5 Batch 6 & Batch 7 (+120 Soal Baru → Total 706 Statis, Try Out Segar 4) (2 Januari 2027)

- **Pelajaran metodologi baru (`docs/PANDUAN_SOAL.md` §2.2, commit `727afd7`)**: 5 syarat anti-sinyal sintaksis TWK & pola **5 Moda Praktik Terbaik Berbalik Konteks + Simetri/Netralitas Objek + Sumbu Kontinum Tunggal & Kontradiksi Tegas Skor 1** untuk TKP.
- **Batch 6 (`406d149`, +60 soal)**:
  - `pack_twk_r5_batch6.json` (+30 TWK): **30/30 terverifikasi penuh** (`18 OFFICIAL_SOURCE`, `12 AI_DUAL_CHECKED`; perbaikan fatal `twk-r5-b6-019` sesuai Pasal 1 ayat (2) UUD 1945 + 6 catatan ringan, re-verify `7/7` kedua penjawab, **No-Stem LLM R3 = `5/30 = 0,167` PASS**).
  - `pack_tkp_r5_batch6.json` (+30 TKP): **13 `AI_DUAL_CHECKED` + 17 `UNVERIFIED`** (29/30 tepat skor 5; 17 selisih urutan `1..4` ditahan jujur & tidak disegel). No-Stem LLM dicatat jujur FAIL (`R4 = 3,733`, `R5 = 4,133`, rerata `3,933 > 3,60`).
- **Batch 7 + PRO-7 (`4b2b6f7`, +60 soal baru + 5 verifikasi lama)**:
  - `pack_twk_r5_batch7.json` (+30 TWK, 6/submateri): **30/30 terverifikasi penuh** (`20 OFFICIAL_SOURCE`, `10 AI_DUAL_CHECKED`; perbaikan fatal `twk-r5-b7-027` + `023`/`029`, re-verify `3/3` kedua penjawab, **No-Stem LLM R2 = `9/30 = 0,300` PASS**).
  - `pack_tkp_r5_batch7.json` (+30 TKP, alokasi strategis `SB 9, PRO 6, RAD 5, TIK 4, PEL 4, JK 2`): **No-Stem LLM draf 1 = `95/30 = 3,167` PASS telak** (acak = `3,000`!); **20/30 lulus Kerjakan Buta** (`10 UNVERIFIED` ditahan & tidak disegel).
  - Verifikasi buta **PRO-7** (`pack_dasar_skd_2026.json` & `pack_tkp_lengkap_2026.json`): **5/7 lulus** (`tkp-ext-pro-01..04`, `tkp-pro-001`).
- **Penyegelan Try Out #4 (+75 soal terverifikasi)**: total **`300` soal bersegel** (`120 TWK + 180 TKP`, `familyId` unik/submateri, sisa Latihan `26–43` soal/submateri) = **`4 Try Out penuh segar`**.
- **Stok statis terbaru (`706` item, `reviewed: true = 0`)**:
  - **TWK = 331** (`NASIONALISME 67`, `INTEGRITAS/BELA_NEGARA/EMPAT_KONSENSUS/BAHASA_INDONESIA 66`).
  - **TKP = 354** (`SOSIAL_BUDAYA 63`, `PROFESIONALISME 60`, `ANTI_RADIKALISME 59`, `PELAYANAN_PUBLIK/ADAPTASI_TIK 58`, `JEJARING_KERJA 56`).
  - **TIU = 21 statis** + **37.455 variasi unik** (10 generator).
  - Status verifikasi: `OFFICIAL_SOURCE = 81`, `AI_DUAL_CHECKED = 336`, `UNVERIFIED = 289`.
- **Bukti gerbang wajib penuh**: `assembleDebug testDebugUnitTest lintDebug checkBank` → **`BUILD SUCCESSFUL in 3m 48s`** (`92/92` unit test PASS, `lintDebug` **0 error** / 107 warning, `checkBank` **18/18 statis PASS** — TWK **`0,269–0,288`**, TKP **`3,000–3,448`** — **49/49 GEN+TPL + 3/3 clf PASS**, `C12 = 0`, trigram lintas paket = `0`, **`verify_source_quotes = 96/96 OK`**, `PlantedDefectMetaTest = 5/5`, `37.455` variasi TIU, `sealedTryOutPoolIsVerifiedAndSupportsThreeFreshTryOuts` PASS).
- **Target tersisa**: M1 (`TWK 331/750`, `TKP 354/900`) & M2 (`TWK 331/1.500`, `TKP 354/1.800`). Lanjut Batch 8+ memakai resep sukses §2.2 Batch 7! *(Status perangkat pada putaran ini: `BELUM DIUJI DI PERANGKAT` — perubahan hanya data JSON paket soal & dokumentasi, kode Kotlin tidak diubah.)*

---

## Fixing Tipis Live Test + Build APK Bersih & Push GitHub (2 Januari 2027)

- **`LiveTestSessionScreen.kt`**: mengganti `Row` (`horizontalScroll`) pada baris chip metadata sesi Live Test dengan **`FlowRow`** agar chip `Lewati` tidak terpotong di layar potret sempit (menghapus import `horizontalScroll`/`rememberScrollState`).
- **`BankQualityGateTest.kt`**: memperketat guard `freshRuns >= 3` → **`freshRuns >= 4`** (`300` soal terverifikasi bersegel = 4 Try Out segar).
- **Build & gerbang penuh**:
  - `clean assembleDebug --no-build-cache`: **BUILD SUCCESSFUL in 1m 49s** (43/43 executed).
  - `testDebugUnitTest lintDebug checkBank`: **BUILD SUCCESSFUL in 2m 19s** (`92/92` unit test PASS, 31 suite, 0 fail, 0 skip; `lintDebug` **0 error** / 107 warning; `checkBank` **18/18 statis + 49/49 GEN+TPL + 3/3 clf + 96/96 kutipan + 5/5 meta-test + 37.455 variasi TIU + `freshRuns >= 4` PASS**).
- **APK siap pasang di HP**: `rilis\skd-master-v4-batch7.apk` (**`73.345.981` byte**, tidak di-commit), `SkdMasterApp_GeneratedInjector` ada di `classes3.dex`, SHA-256 V2 **`bbf97ba48e7aa77537aa869cbdcd5dc72bea717f6708f82c2dd7cd2d58d5f6af`** (sama persis dengan `rilis\sebelum-v4.apk`). Status perangkat: **`BELUM DIUJI DI PERANGKAT`**.
