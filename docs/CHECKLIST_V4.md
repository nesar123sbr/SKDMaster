# CHECKLIST V4 — SKD Master

Status yang sah: `BELUM`, `SELESAI`, `TERBLOKIR`. Setiap `SELESAI` wajib punya bukti konkret (perintah, nama tes, file, atau screenshot).

| ID | Rilis | Butir | Status | Bukti |
|---|---|---|---|---|
| V4-00.1 | 0 | Salin utuh prompt ke `docs/TUGAS_V4.md` | SELESAI | `docs/TUGAS_V4.md` ditulis kata per kata |
| V4-00.2 | 0 | Pastikan branch `main` di worktree utama | SELESAI | `git branch --show-current` = `main`, `git worktree list` = `C:/Users/nesar/Documents/SKDMaster bec5def [main]` |
| V4-00.3 | 0 | Commit pekerjaan tertunda & `git tag sebelum-v4` | SELESAI | Commit `451f39e`, tag `sebelum-v4`, APK cadangan di `rilis/sebelum-v4.apk` (73.076.511 byte) |
| V4-00.4 | 0 | Perbarui `AGENTS.md` (<4.000 kar) & buat `.agents/skills/lanjut-skd/SKILL.md` | SELESAI | `AGENTS.md` & `.agents/skills/lanjut-skd/SKILL.md` dibuat |
| V4-00.5 | 0 | Baca `AGENTS.md`, `docs/SPEC.md`, `docs/PROGRESS.md` & audit sumber resmi KepmenPANRB 674/2026 | SELESAI | Dibaca penuh; `content/sources/kepmenpanrb_674_2026_ringkasan.md` (PDF mentah DNS blocked di shell, dicocokkan via web search) |
| V4-00.6 | 0 | Tulis `docs/PLAN_V4.md` & `docs/CHECKLIST_V4.md` | SELESAI | `docs/PLAN_V4.md`, `docs/CHECKLIST_V4.md`, `content/STATE.json` dibuat |
| V4-R1.DATA1 | R1 | Simpan `rilis/sebelum-v4.apk` (jangan di-commit) & cek tanda tangan tetap sama | SELESAI | `rilis/sebelum-v4.apk` tersimpan; `rilis/` masuk `.gitignore` |
| V4-R1.DATA2 | R1 | Cadangan/restore memuat progres, paparan, dan soal impor/AI (uji pemulihan) | SELESAI | `ProgressBackupModels.kt` (`schemaVersion = 2`, kompatibel v1), `ProgressBackupRepositoryImpl.kt`, `ProgressBackupSerializerTest` PASS |
| V4-R1.KISI1 | R1 | Perbarui `skd_config.json`, tambah `OLAHRAGAWAN_BERPRESTASI`, label "perkiraan" kuota | SELESAI | `skd_config.json`, `SkdModels.kt`, `SkdConfigTest` PASS, screenshot `r1_livetest_light.png` menampilkan `"Perkiraan Kuota Simulasi"` |
| V4-R1.KISI2 | R1 | Pastikan analogi kata & ketidaksamaan gambar keluar dari alur aktif, riwayat lama terbaca | SELESAI | `SkdConfigTest` (`21` submateri aktif, keduanya null), fallback `legacySubCategoryLabel` di `AttemptRepositoryImpl.kt` |
| V4-R1.KISI3 | R1 | Penalaran induktif & penalaran matriks aktif dan memenuhi standar | SELESAI | `checkBank`: `logic.inductive` d1–d2 & `figural.matrix` d2–d3 PASS (2.000 seed/entri) |
| V4-R1.GATE | R1 | Task Gradle `checkBank` + alat Tebak Curang (baseline sebelum perbaikan di `docs/AUDIT_V4.md`) | SELESAI | `app/build.gradle.kts` (`checkBank`), `GuessabilityAuditor.kt`, `OptionTextClassifier.kt`, baseline di `docs/AUDIT_V4.md` (commit `158521e`) |
| V4-R1.C1 | R1 | Fix `FiguralGenerators.kt`: distraktor salah nalar & hapus bias `shapes[2]` Matriks Latin | SELESAI | `checkBank`: 8/8 entri figural PASS (2.000 seed/entri) |
| V4-R1.C2 | R1 | Fix `buildBakuQuestion` (`TextGenerators.kt`): hapus bias kata ke-3 selalu salah | SELESAI | `checkBank`: `twk.bahasa_indonesia` d1–d3 PASS, `COMMA_WORD_POSITION` hilang |
| V4-R1.C3 | R1 | Fix `buildOptions` (`NumericGenerators.kt`, `WordProblemGenerator.kt`, `TemplateEngine.kt`): hapus bias nilai tengah | SELESAI | `NumericOptionBuilder.kt`, `R1GeneratorRegressionTest` (2/2 PASS), `checkBank`: seluruh numerik/induktif/template PASS (`TemplateEngine` auto-fill akan diperkeras di Batch B) |
| V4-R1.C4 | R1 | Fix `FiguralCanvas.kt`: lengan `L_SHAPE` ≈ 2:1 | SELESAI | `FiguralCanvas.kt` rasio vertikal `1.90r` vs horizontal `0.95r` (2:1); akan diverifikasi screenshot di uji perangkat R1 |
| V4-R1.C5 | R1 | Fix tes parsial/mini tidak memakai ambang penuh; grafik tren hanya SKD penuh | SELESAI | `SkdScorer.isFullSkdAttempt`, `SkdScorerTest` & `StatsAggregatorTest` PASS |
| V4-R1.C6 | R1 | Fix `finishAttempt` idempoten & atomik `IN_PROGRESS` + tes konkurensi | SELESAI | `AttemptDao.completeAttemptIfInProgress`, `AttemptFinishConcurrencyTest` (8 korutin paralel → tepat 1 pemenang) PASS di `Pixel_7_Pro` |
| V4-R1.C7 | R1 | Fix waktu per soal saat pindah tanpa menjawab & saat ke background (`ON_STOP`) | SELESAI | `LifecycleEventObserver` + `recordTimeSpent`, `LiveTestSessionViewModelTest` & `PracticeSessionViewModelTest` PASS |
| V4-R1.C8 | R1 | Fix statistik pisahkan mini-kuis/latihan dari Try Out penuh 110 soal | SELESAI | `StatsDao`, `StatsAggregator`, `StatsCharts`, `StatsAggregatorTest` PASS |
| V4-R1.C9 | R1 | Fix muat metadata ringan tanpa `payloadJson` & seleksi O(n log n) | SELESAI | `QuestionMetaRow` + Efraimidis-Spirakis `PriorityQueue`; `Selector50kBenchmarkTest` = **43 ms** untuk 110 dari 50.000 soal |
| V4-R1.C10 | R1 | Fix impor: kembar antarpaket, cegah timpa diam-diam ID beda paket, nonaktifkan soal yang dihapus | SELESAI | `PackImportProcessor.kt`, `PackImporterService.kt`, `PackImportProcessorTest` PASS |
| V4-R1.C11 | R1 | Fix cadangan memuat soal impor & AI (`schemaVersion = 2`, kompatibel v1) | SELESAI | `ProgressBackupModels.kt`, `ProgressBackupRepositoryImpl.kt`, `ProgressBackupSerializerTest` PASS |
| V4-R1.C12 | R1 | Fix format aljabar `"5x + -12"` | SELESAI | `AlgebraFormatter.kt`, `R1GeneratorRegressionTest` PASS, `checkBank`: `C12 '+ -' hits: 0` |
| V4-R1.AUDIT | R1 | Audit semua mode (skor, rotasi, background, peringatan soal kosong, pembahasan tanpa huruf opsi) | SELESAI | 0 izin `INTERNET`, 0 `TODO()`, 0 huruf opsi di pembahasan (349 soal), dialog peringatan kosong ditambahkan di `PracticeSessionScreen.kt` |
| V4-R1.REL | R1 | Gerbang penuh R1 + uji upgrade emulator dari `rilis/sebelum-v4.apk` | SELESAI | 81/81 unit test, 3/3 androidTest, `lintDebug` 0 error, SHA-256 sama, upgrade in-place di `Pixel_7_Pro` utuh (`1 hari beruntun`, `1/20`, `Lanjutkan Terakhir`), 0 crash Logcat, screenshot terang/gelap OK. *Catatan: bank statis lama (17/18 submateri) masih gagal `checkBank` sampai ditulis ulang di R2–R3.* |
| V4-R2.ANTI1 | R2 | Room v7: `exposure_ledger` permanen (constraint unik) + `familyId`/`conceptId`/`sealedForTryOut` + migrasi dari riwayat lama | SELESAI | `Entities.kt`, `SkdDatabase.kt` (`version = 7`), `Migrations.kt` (`MIGRATION_6_7` + backfill `STATIC`-only), `7.json`, `RoomSchemaAndMigrationTest` & `RoomMigrationInstrumentedTest` PASS di `Pixel_7_Pro` |
| V4-R2.ANTI2 | R2 | Anti-ulang di semua mode (termasuk Mini-Kuis & "Contoh lain"), pengembalian reservasi tak tampil, tanpa daur ulang diam-diam | SELESAI | `VariationMemoryResolver.kt`, `WeightedQuestionSelector.kt`, `AttemptRepositoryImpl.kt` (`markItemDisplayed`), `EngineV2DiversityAndMemoryTest` & `Tahap4BankAndLiveTestDiversityTest` (0% overlap) PASS |
| V4-R2.ANTI3 | R2 | Try Out bersegel + tampilan `"Try Out segar tersisa: N"` | SELESAI | `LiveTestComposer.kt` (`computeFreshTryOutsRemaining`), `LiveTestScreen.kt`; terverifikasi di emulator UI dump: `'Try Out segar tersisa: 3 (berdasarkan submateri paling tipis)'` |
| V4-R2.ANTI4 | R2 | Benchmark 50.000 soal < 1 detik JVM + 50 sesi latihan & 10 Try Out 0 pengulangan + uji acak urutan aksi | SELESAI | `Selector50kBenchmarkTest` (43 ms), `AntiRepeatStressTest` (2/2 PASS: 50 latihan + 10 Try Out = 0 ulang, 0 bocor bersegel, uji acak 2.000 langkah) |
| V4-R2.GATE1 | R2 | Gerbang Tebak Curang lengkap (11 heuristik + pengklasifikasi teks opsi) + catat sebelum/sesudah `docs/AUDIT_V4.md` | SELESAI | `checkBank`: **18/18 submateri statis PASS** (termasuk Naive Bayes) + **47/47 generator & template PASS** @ 2.000 seed; tercatat lengkap di `docs/AUDIT_V4.md` Bagian 3 |
| V4-R2.GATE2 | R2 | Meta-test gerbang: tanam soal cacat buatan, tangkap 100% | SELESAI | `PlantedDefectMetaTest`: `caught=5/5 (100%) missed=[]`; `verify_source_quotes.py --self-test`: `5/5 (100%)` |
| V4-R2.KEY1 | R2 | Audit ulang fakta, materi, & kata baku rawan (`alfa`, `formil`, `bis`) + `content/sources/` + skrip cek kutipan persis | SELESAI | `bahasa_indonesia.json` (diganti `kuesioner`/`masjid`/`saksama`, 108 pasangan tanpa duplikat), `content/sources/kbbi_eyd_verifikasi.md`, `scripts/verify_source_quotes.py` |
| V4-R2.KEY2 | R2 | Label verifikasi jujur & "Laporkan soal salah" dengan pilihan alasan + karantina + ekspor | SELESAI | `ResultScreen.kt` (dialog alasan lapor + ekspor JSON + disclaimer TKP), `ResultViewModel.kt`, `QuestionModels.kt` (`verificationLevel`), `ResultViewModelTest` PASS |
| V4-R2.GEN | R2 | Perluas generator TIU (silogisme ≥10, induktif ≥10, analitis ≥8, berhitung ≥10, deret ≥15, perbandingan ≥10, cerita ≥25, serial ≥8, analogi gambar ≥8, matriks ≥10 aturan) → ≥1.000/submateri & total ≥30.000 unik | SELESAI | `NumericExtraGenerators.kt`, `WordProblemExtraBuilders.kt`, `FiguralExtraBuilders.kt`, `LogicExtraBuilders.kt`, `logic_pools.json` (120 triple); `TiuUniquenessAuditTest`: **37.338 variasi unik** (semua submateri ≥ 1.814) |
| V4-R2.REL | R2 | Gerbang penuh R2 | SELESAI | `assembleDebug testDebugUnitTest lintDebug checkBank` **BUILD SUCCESSFUL** (84/84 unit test, lint 0 error, 18/18 statis + 47/47 dinamis PASS), `connectedDebugAndroidTest` 3/3 PASS (v1→v7 + C6), SHA-256 sama, upgrade `sebelum-v4.apk` → `skd-master-r2.apk` utuh di `Pixel_7_Pro` (Logcat 0 crash `skdmaster`). *Catatan: tangkapan PNG R2 lewat redirect PowerShell `>` ter-encode UTF-16LE sehingga dihapus; verifikasi layar R2 memakai dump XML UI.* |
| V4-R3.DIAG | R3 | Isian tanggal ujian bawaan 2 Feb 2027 + Diagnostik awal → peta penguasaan (soal baru saja) | BELUM | — |
| V4-R3.TODAY | R3 | Tombol "Latihan Hari Ini" + Yakin/Ragu/Tebak | BELUM | — |
| V4-R3.BOOK | R3 | Buku Kesalahan (sebab 1 ketukan, tautan materi, soal saudara) + pembahasan lengkap & cara tercepat | BELUM | — |
| V4-R3.M1 | R3 | Pabrik soal TWK/TKP mencapai M1 (TWK ≥ 750, TKP ≥ 900, tiap submateri ≥ 150) | BELUM | — |
| V4-R3.REL | R3 | Gerbang penuh R3 | BELUM | — |
| V4-R4.TEMPO | R4 | Tempo ±54 dtk/soal (bisa dimatikan), laporan jenis lambat, latihan "lewati dulu", banding urutan | BELUM | — |
| V4-R4.ANAL | R4 | Analisis ambang vs target 440 (110/135/195) + indikator "Siap" (3 Try Out penuh berturut-turut) | BELUM | — |
| V4-R4.AUTO | R4 | Cadangan otomatis tiap selesai sesi ke folder SAF pilihan pengguna | BELUM | — |
| V4-R4.MAT | R4 | Materi belajar ringkas bersumber per konsep + cek ilustrasi batch 1 & 2 terang/gelap | BELUM | — |
| V4-R4.REL | R4 | Gerbang penuh R4 | BELUM | — |
| V4-R5.M2 | R5 | Lanjutkan pabrik soal menuju M2 (TWK ≥ 1.500, TKP ≥ 1.800) | BELUM | — |
| V4-R5.AUD | R5 | Audit independen subagent bersih (≥ 200 soal acak, anti-ulang, tebakan, data, skor) & perbaiki temuan kritis/tinggi | BELUM | — |
| V4-R5.FINAL | R5 | Gerbang penuh R5, uji perangkat lengkap, APK final, dan laporan akhir jujur | BELUM | — |
