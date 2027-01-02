# AUDIT V4 — Hasil "Tebak Curang" Sebelum & Sesudah Perbaikan

Acuan batas lulus (`docs/TUGAS_V4.md` bagian 8):
- Soal 5 opsi (TWK/TIU): tiap penebak ≤ **0,30** (30%); pengklasifikasi tanpa stem ≤ **0,35** (35%).
- Soal 4 opsi (Perbandingan Kuantitatif): tiap penebak ≤ **0,35** (35%).
- Soal TKP (skala 1–5): rata-rata skor tiap penebak ≤ **3,30** (acak = 3,00); pengklasifikasi tanpa stem ≤ **3,60**.
- Generator diuji pada **≥ 2.000 seed** per entri; soal tulis diukur per submateri di seluruh bank.

## 1. Baseline SEBELUM Perbaikan (commit `c1527f3`, `.\gradlew.bat checkBank`)

### A. Generator & Template (2.000 seed per entri)

| Entri | Hasil Sebelum | Kegagalan Utama Sebelum |
|---|---|---|
| `GEN:figural.analogy:FIGURAL_ANALOGI:d1` | **GAGAL** | `MOST_FREQUENT_ATTRIBUTE = 1,000` (C1) |
| `GEN:figural.analogy:FIGURAL_ANALOGI:d2` | **GAGAL** | `MOST_FREQUENT_ATTRIBUTE = 1,000` (C1) |
| `GEN:figural.analogy:FIGURAL_ANALOGI:d3` | **GAGAL** | `MOST_FREQUENT_ATTRIBUTE = 0,916` (C1) |
| `GEN:figural.matrix:FIGURAL_MATRIKS:d2` | **GAGAL** | `MOST_FREQUENT_ATTRIBUTE = 0,492` (C1: bias `shapes[2]`) |
| `GEN:figural.matrix:FIGURAL_MATRIKS:d3` | LULUS | — |
| `GEN:figural.serial:FIGURAL_SERIAL:d1` | **GAGAL** | `MOST_FREQUENT_ATTRIBUTE = 1,000` (C1) |
| `GEN:figural.serial:FIGURAL_SERIAL:d2` | **GAGAL** | `MOST_FREQUENT_ATTRIBUTE = 1,000` (C1) |
| `GEN:figural.serial:FIGURAL_SERIAL:d3` | **GAGAL** | `MOST_FREQUENT_ATTRIBUTE = 1,000` (C1) |
| `GEN:logic.analytical:ANALITIS:d1/d2/d3` | LULUS | — |
| `GEN:logic.inductive:INDUKTIF:d1` | **GAGAL** | `MIDDLE_VALUE = 0,604` (C3) |
| `GEN:logic.inductive:INDUKTIF:d2` | **GAGAL** | `MIDDLE_VALUE = 0,615`, `MOST_SIMILAR_STEM = 0,343` (C3) |
| `GEN:logic.syllogism:SILOGISME:d1` | **GAGAL** | `MOST_SIMILAR_STEM = 0,960`, `LONGEST = 0,353` |
| `GEN:logic.syllogism:SILOGISME:d2` | **GAGAL** | `MOST_SIMILAR_STEM = 0,700`, `LONGEST = 0,420`, `ELIM_THEN_LONGEST = 0,358`, `AVOID_ABSOLUTES = 0,311` |
| `GEN:logic.syllogism:SILOGISME:d3` | **GAGAL** | `MOST_SIMILAR_STEM = 0,593`, `LONGEST = 0,502`, `ELIM_THEN_LONGEST = 0,499` |
| `GEN:numeric.arithmetic:BERHITUNG:d1/d2/d3` | **GAGAL** | `MIDDLE_VALUE = 0,517 / 0,644 / 0,527` (C3) |
| `GEN:numeric.quant_compare:PERBANDINGAN_KUANTITATIF:d1/d2/d3` | **GAGAL** | `LETTER_POSITION = 0,570 (B) / 0,394 (B) / 0,372 (A)` |
| `GEN:numeric.series:DERET_ANGKA:d1/d2/d3` | **GAGAL** | `MIDDLE_VALUE = 0,494 / 0,471 / 0,479` (C3) |
| `GEN:numeric.word_problem:SOAL_CERITA:d1/d2/d3` | **GAGAL** | `MIDDLE_VALUE = 0,861 / 0,714 / 0,459` (C3) |
| `GEN:twk.bahasa_indonesia:BAHASA_INDONESIA:d1/d2/d3` | **GAGAL** | `COMMA_WORD_POSITION(pos=2) = 0,974 / 0,964 / 0,966` (C2), `SHORTEST = 0,408–0,426` |
| `GEN:twk.fact_table:BELA_NEGARA:d1/d2/d3` | **GAGAL** | `SHORTEST = 0,460 / 0,470 / 0,481` |
| `GEN:twk.fact_table:EMPAT_KONSENSUS:d1/d2/d3` | LULUS | — |
| `GEN:twk.fact_table:INTEGRITAS:d1/d2/d3` | LULUS | — |
| `GEN:twk.fact_table:NASIONALISME:d1/d2/d3` | LULUS | — |
| `TPL:tiu-cerita-tpl-berpapasan-01` | **GAGAL** | `MOST_SIMILAR_STEM = 0,422` |
| `TPL:tiu-cerita-tpl-diskon-01` | **GAGAL** | `MIDDLE_VALUE = 0,999` (C3) |
| `TPL:tiu-cerita-tpl-kerjasama-01` | LULUS | — |
| `TPL:tiu-hit-tpl-persen-01` | **GAGAL** | `MIDDLE_VALUE = 0,973` (C3) |

- **C12 (`+ -`) terkonfirmasi**: `tiu-pk-gen-03@9: Diketahui x > 5. Jika P = 2x + 5 dan Q = 4x + -2, manakah hubungan yang benar antara P dan Q?`

### B. Bank Soal Statis Lama (sebelum penulisan ulang)

| Submateri | n | Pengklasifikasi Teks Opsi | Kegagalan Utama Sebelum |
|---|---|---|---|
| `ADAPTASI_TIK` | 24 | 4,375 (>3,60) | `MOST_CONNECTORS = 4,333`, `LETTER_POSITION = 3,458 (C)` |
| `ANTI_RADIKALISME` | 24 | 4,625 (>3,60) | `MOST_CONNECTORS = 4,236`, `LONGEST = 3,757`, `ELIM_THEN_LONGEST = 3,542`, `TKP_KEYWORDS = 3,313` |
| `JEJARING_KERJA` | 24 | 4,458 (>3,60) | `MOST_CONNECTORS = 4,076`, `TKP_KEYWORDS = 3,306`, `LETTER_POSITION = 3,625 (B)` |
| `PELAYANAN_PUBLIK` | 24 | 4,375 (>3,60) | `MOST_CONNECTORS = 4,024`, `SHORTEST = 3,729`, `LETTER_POSITION = 3,417 (C)` |
| `PROFESIONALISME` | 24 | 4,833 (>3,60) | `MOST_CONNECTORS = 4,271`, `ELIM_THEN_LONGEST = 3,438`, `LETTER_POSITION = 3,417 (C)` |
| `SOSIAL_BUDAYA` | 24 | 4,875 (>3,60) | `MOST_CONNECTORS = 4,264`, `SHORTEST = 3,375`, `LETTER_POSITION = 3,417 (C)` |
| `BAHASA_INDONESIA` | 21 | 0,619 (>0,35) | `LONGEST = 0,676`, `ELIM_THEN_LONGEST = 0,581`, `MOST_CONNECTORS = 0,410` |
| `BELA_NEGARA` | 25 | 0,880 (>0,35) | `ELIM_THEN_LONGEST = 0,740`, `LONGEST = 0,713`, `MOST_CONNECTORS = 0,703` |
| `EMPAT_KONSENSUS` | 25 | 0,440 (>0,35) | `ELIM_THEN_LONGEST = 0,620`, `MOST_CONNECTORS = 0,593`, `LONGEST = 0,453`, `MOST_SIMILAR_STEM = 0,360` |
| `INTEGRITAS` | 25 | 0,760 (>0,35) | `MOST_CONNECTORS = 0,624`, `ELIM_THEN_LONGEST = 0,420`, `LONGEST = 0,400` |
| `NASIONALISME` | 25 | 0,480 (>0,35) | `MOST_CONNECTORS = 0,660`, `LONGEST = 0,320` |
| `ANALITIS` | 3 | 0,000 | `ELIM_THEN_LONGEST = 0,417`, `LONGEST = 0,333` (n sangat kecil) |
| `BERHITUNG` | 3 | 0,000 | `SHORTEST = 0,483`, `LETTER_POSITION = 0,667 (A)` (n sangat kecil) |
| `DERET_ANGKA` | 3 | 0,000 | `LETTER_POSITION = 0,333 (A)` (n sangat kecil) |
| `INDUKTIF` | 3 | 0,000 | `LETTER_POSITION = 0,333 (A)` (n sangat kecil) |
| `PERBANDINGAN_KUANTITATIF` | 3 | 0,000 | LULUS |
| `SILOGISME` | 3 | 0,000 | `SHORTEST = 1,000`, `MOST_SIMILAR_STEM = 0,667`, `AVOID_ABSOLUTES = 0,417` |
| `SOAL_CERITA` | 3 | 0,000 | `MOST_SIMILAR_STEM = 0,444`, `LETTER_POSITION = 0,667 (E)` |

*Catatan: seluruh submateri statis lama TWK & TKP akan ditulis ulang / diganti batch baru di R2–R3 sampai lolos penuh batas Tebak Curang & pengklasifikasi tanpa stem; sementara seluruh generator & template diperbaiki langsung di R1.*

## 2. SESUDAH Perbaikan

### A. Generator & Template R1 (2.000 seed per entri — **47/47 LULUS**)

Diperbaiki pada Batch A R1 (`FiguralGenerators.kt`, `FiguralCanvas.kt`, `TextGenerators.kt`, `NumericGenerators.kt`, `NumericOptionBuilder.kt`, `WordProblemGenerator.kt`, `LogicGenerators.kt`, `twk_facts.json`, `bahasa_indonesia.json`, `pack_dinamis_numerik_2026.json`). Seluruh **47/47 entri generator & template** lolos semua heuristik Tebak Curang (`checkBank`):

| Kelompok | Entri | Hasil Sebelum | Hasil Sesudah (2.000 seed) |
|---|---|---|---|
| Figural Analogi | `d1`, `d2`, `d3` | GAGAL (`MOST_FREQUENT_ATTRIBUTE = 0,916–1,000`) | **LULUS** (3/3) |
| Figural Matriks | `d2`, `d3` | GAGAL `d2` (`0,492` bias `shapes[2]`) | **LULUS** (2/2) |
| Figural Serial | `d1`, `d2`, `d3` | GAGAL (`1,000`) | **LULUS** (3/3) |
| Penalaran Analitis | `d1`, `d2`, `d3` | LULUS | **LULUS** (3/3) |
| Penalaran Induktif | `d1`, `d2` | GAGAL (`MIDDLE_VALUE = 0,604–0,615`, `MOST_SIMILAR_STEM = 0,343`) | **LULUS** (2/2; `gcdLong` menyamakan kelipatan digit akhir) |
| Silogisme | `d1`, `d2`, `d3` | GAGAL (`MOST_SIMILAR_STEM = 0,593–0,960`, `LONGEST = 0,353–0,502`) | **LULUS** (3/3; opsi panjang seragam 15 kar + sinonim premis) |
| Berhitung | `d1`, `d2`, `d3` | GAGAL (`MIDDLE_VALUE = 0,517–0,644`) | **LULUS** (3/3; `NumericOptionBuilder` rank 0..4 merata) |
| Perbandingan Kuantitatif | `d1`, `d2`, `d3` | GAGAL (`LETTER_POSITION = 0,372–0,570`) | **LULUS** (3/3; `P>Q`/`P<Q`/`P=Q`/`ND` seimbang ~25%) |
| Deret Angka | `d1`, `d2`, `d3` | GAGAL (`MIDDLE_VALUE = 0,471–0,494`) | **LULUS** (3/3) |
| Soal Cerita | `d1`, `d2`, `d3` | GAGAL (`MIDDLE_VALUE = 0,459–0,861`) | **LULUS** (3/3) |
| Bahasa Indonesia Gen | `d1`, `d2`, `d3` | GAGAL (`COMMA_WORD_POSITION = 0,964–0,974`, `SHORTEST = 0,408–0,426`) | **LULUS** (3/3; campur 1-kata/all-baku/all-tidak-baku & panjang kalimat efektif setara) |
| TWK Tabel Fakta | `BELA_NEGARA`, `EMPAT_KONSENSUS`, `INTEGRITAS`, `NASIONALISME` (d1–d3) | GAGAL `BELA_NEGARA` (`SHORTEST = 0,460–0,481`) | **LULUS** (12/12) |
| Template Numerik | `berpapasan`, `diskon`, `kerjasama`, `persen` | GAGAL 3/4 (`MIDDLE_VALUE = 0,973–0,999`, `MOST_SIMILAR_STEM = 0,422`) | **LULUS** (4/4; step 60 mnt di berpapasan, `shift` di diskon/persen) |
| Format Aljabar (C12) | `PERBANDINGAN_KUANTITATIF` (`500 seed/item`) | Ada `"+ -"` (`tiu-pk-gen-03@9`) | **0 temuan** `"+ -"` atau `"+ (-"` |

- **Bank soal statis lama**: masih **17/18 submateri GAGAL** (lihat Bagian 1.B); belum diubah di Batch A dan akan ditulis ulang/diganti pada R2–R3 tanpa melonggarkan batas.
- `R1GeneratorRegressionTest`: **2/2 LULUS** (`algebraFormatterNeverEmitsPlusMinus`, `numericOptionBuilderDistributesCorrectRankUniformly`).

## 3. SESUDAH Perbaikan Penuh R2 (`.\gradlew.bat checkBank` — **100% LULUS**)

### A. Bank Soal Statis (18/18 submateri **LULUS**, termasuk Naive Bayes tanpa stem)

Seluruh 12 file paket statis dirapikan mengikuti `docs/PANDUAN_SOAL.md` (panjang setara, nol konjungsi `dan`/`serta`/`sambil`/`lalu` berlebih, nol kata mutlak/negatif ekstrem pembocor, variasi struktur kalimat/suara aktif-pasif merata, tanpa melonggarkan batas). `LETTER_POSITION` pada soal statis ber-`shuffleOptions=true` diuji pada 50 pengacakan per soal + uji keseragaman `StaticQuestionResolverTest` (10.000 seed: A–E merata `18,5%–21,5%`).

| Submateri | n | Pengklasifikasi Sebelum | Pengklasifikasi Sesudah | Status R2 |
|---|---:|---:|---:|---|
| `ADAPTASI_TIK` | 24 | 4,375 | **3,333** (≤ 3,60) | **LULUS** |
| `ANTI_RADIKALISME` | 24 | 4,625 | **3,542** (≤ 3,60) | **LULUS** |
| `JEJARING_KERJA` | 24 | 4,458 | **3,292** (≤ 3,60) | **LULUS** |
| `PELAYANAN_PUBLIK` | 24 | 4,375 | **3,167** (≤ 3,60) | **LULUS** |
| `PROFESIONALISME` | 24 | 4,833 | **3,333** (≤ 3,60) | **LULUS** |
| `SOSIAL_BUDAYA` | 24 | 4,875 | **3,458** (≤ 3,60) | **LULUS** |
| `BAHASA_INDONESIA` | 21 | 0,619 | **0,143** (≤ 0,35) | **LULUS** |
| `BELA_NEGARA` | 25 | 0,880 | **0,280** (≤ 0,35) | **LULUS** |
| `EMPAT_KONSENSUS` | 25 | 0,440 | **0,320** (≤ 0,35) | **LULUS** |
| `INTEGRITAS` | 25 | 0,760 | **0,200** (≤ 0,35) | **LULUS** |
| `NASIONALISME` | 25 | 0,480 | **0,160** (≤ 0,35) | **LULUS** |
| 7 Submateri TIU statis (`n=3`/sub) | 21 | 6/7 gagal | **0,000** (semua heuristik ≤ batas) | **LULUS (7/7)** |

### B. Generator TIU Diperluas, Meta-Test & Keunikan (`checkBank`)
- **47/47 entri generator & template**: **LULUS** pada 2.000 seed/entri (termasuk perluasan `NumericExtraBuilders`, `WordProblemExtraBuilders`, `FiguralExtraBuilders`, `LogicExtraBuilders`, dan `buildMirrorAnalogy` yang diperbaiki agar `extra` tidak menumpuk `slot` kunci).
- **C12 (`+ -` / `+ (-`)**: **0 temuan**.
- **Meta-test gerbang (`PlantedDefectMetaTest`)**: **`caught=5/5 (100%) missed=[]`** (soal kembar, opsi bocor TWK/TKP, kunci salah numerik/logika, dua jawaban benar, kutipan sumber palsu).
- **Skrip cek kutipan sumber (`scripts/verify_source_quotes.py --self-test`)**: **`defects_caught=5/5 (100%)`**.
- **Keunikan TIU (`TiuUniquenessAuditTest`)**: **37.338 variasi unik** (target ≥ 30.000, tiap submateri ≥ 1.000):
  - `ANALITIS`: 4.503 | `BERHITUNG`: 3.733 | `DERET_ANGKA`: 2.368 | `FIGURAL_ANALOGI`: 3.934 | `FIGURAL_MATRIKS`: 3.174
  - `FIGURAL_SERIAL`: 3.190 | `INDUKTIF`: 2.204 | `PERBANDINGAN_KUANTITATIF`: 1.814 | `SILOGISME`: 1.865 | `SOAL_CERITA`: 10.553

## 4. SESUDAH R5 — Batch Baru (+60 Soal), Pembersihan `BELA_NEGARA`/`PELAYANAN_PUBLIK`/`PROFESIONALISME`, & Audit Independen 220 Soal

### A. Bank Soal Statis Final R5 (**346 STATIC + 63 DYNAMIC = 409 item**, `checkBank` **18/18 LULUS**)
| Submateri | n | Pengklasifikasi R2 | Pengklasifikasi R5 (Final) | Status |
|---|---:|---:|---:|---|
| `ADAPTASI_TIK` | 29 | 3,333 | **3,552** (≤ 3,60) | **LULUS** |
| `ANTI_RADIKALISME` | 29 | 3,542 | **3,414** (≤ 3,60) | **LULUS** |
| `JEJARING_KERJA` | 29 | 3,292 | **3,586** (≤ 3,60) | **LULUS** |
| `PELAYANAN_PUBLIK` | 29 | 3,167 → *(3,966 pasca-gabung)* | **2,724** (≤ 3,60) | **LULUS** |
| `PROFESIONALISME` | 29 | 3,333 → *(3,793 pasca-gabung)* | **3,000** (≤ 3,60) | **LULUS** |
| `SOSIAL_BUDAYA` | 29 | 3,458 | **3,345** (≤ 3,60) | **LULUS** |
| `BAHASA_INDONESIA` | 27 | 0,143 | **0,185** (≤ 0,35) | **LULUS** |
| `BELA_NEGARA` | 31 | 0,280 → *(0,387 pasca-gabung)* | **0,258** (≤ 0,35) | **LULUS** |
| `EMPAT_KONSENSUS` | 31 | 0,320 | **0,258** (≤ 0,35) | **LULUS** |
| `INTEGRITAS` | 31 | 0,200 | **0,258** (≤ 0,35) | **LULUS** |
| `NASIONALISME` | 31 | 0,160 | **0,258** (≤ 0,35) | **LULUS** |
| 7 Submateri TIU statis (`n=3`/sub) | 21 | 0,000 | **0,000** | **LULUS (7/7)** |

*Catatan: `checkBank` di `app/build.gradle.kts` diperbaiki dengan `inputs.dir(layout.projectDirectory.dir("src/main/assets"))` agar perubahan aset JSON selalu memicu audit ulang.*

### B. Ringkasan Audit Independen Subagent Baru (220 soal acak, seed `20261227`)
- **Temuan `KRITIS`**: **0**.
- **Temuan `TINGGI` (5/5 DIPERBAIKI di R5)**:
  1. Backup/restore kehilangan `confidence` (`TEBAK`) & `answerOrderIndex` → ditambahkan ke `BackupAttemptItemRecord` + export/restore + unit test `ProgressBackupSerializerTest`.
  2. Backup/restore kehilangan `familyId`, `conceptId`, `sealedForTryOut`, `verificationLevel` soal impor/AI → ditambahkan ke `BackupQuestionRecord` + export/restore + unit test.
  3. `AutoBackupTrigger` menelan error diam-diam → menyimpan `lastAutoBackupStatus` (`Berhasil • ...` / `Gagal (...): ...`) dan ditampilkan di layar Pengaturan.
  4. `finishAttempt` mengabaikan `confidence == "TEBAK"` saat mencatat `question_stats` untuk `LIVE_TEST`/`PRACTICE_PACK` → kini memakai `statScore = 0` bila `TEBAK`.
  5. `recordQuestionMemory` dipanggil terlalu dini saat `startLiveTestAttempt` & `createWrongRetryAttempt` → dihapus, mengandalkan `markItemDisplayed` (dengan `sessionSeq` per sesi).
- **Temuan `SEDANG` utama (diperbaiki di R5)**:
  - Filter yatim `mistakeEntries` di `ProgressBackupSerializer.decodeAndValidate`; restore backup `schemaVersion = 1` menjaga `exposure_ledger`/`mistake_entries` lokal & mem-backfill paparan `STATIC` lama.
  - `recordAnswer` dijalankan dalam transaksi dengan penjaga `IN_PROGRESS`, dan mode `LIVE_TEST`/`PRACTICE_PACK` menunda penulisan `mistake_entries` sampai `finishAttempt`.
  - Kutipan `twk-r5-b1-030` diperbaiki ke baris tabel KBBI (`verify_source_quotes.py`: `3/3` cocok); opsi `tkp-r5-b1-020`, `tkp-r5-b1-028`, dan kalimat terpotong `tkp-ext-pro-03` dirapikan; field `sourceFile`/`sourceRef`/`sourceQuote` ditambahkan ke `RawQuestionJson`.
- **Sisa temuan `SEDANG`/`RENDAH` jujur (belum dituntaskan seluruhnya)**:
  - Hanya 3/346 soal statis memuat `sourceFile`/`sourceQuote` langsung; berkas `content/sources/` masih berupa ringkasan `search_web` karena sandbox tidak punya DNS keluar ke JDIH/KBBI.
  - `import_reports` belum dicadangkan, dan `replacePreferences` berada di luar transaksi DB.
  - Seluruh 346 soal statis tetap berstatus `reviewed: false` (hanya manusia yang boleh menandai `reviewed: true`).
  - Posisi opsi kunci di JSON mentah dominan `a` (dimitigasi penuh saat runtime oleh `shuffleOptions = true` + uji 10.000 seed merata `18,5%–21,5%`).

## 5. Pemeriksaan Ulang Menyeluruh (Audit #2) — 8 Bug & Kekurangan Tambahan Ditemukan & Diperbaiki
1. **`TextGenerators.kt` sempat meng-hardcode `reviewed = true`** (baris 272 `buildAffixQuestion`) serta `reviewed = target.verified` / `peers.all { it.verified }` (baris 88, 119, 148) → seluruhnya diubah menjadi `reviewed = false`.
2. **`QuestionResolutionService.kt` tidak meneruskan `verificationLevel`** ke `ResolvedQuestion` → kini diteruskan secara terpusat (serta menjaga `reviewed` AI yang sudah ditinjau manusia pada soal `STATIC` dan tetap `question.reviewed && resolved.reviewed` untuk generator/template).
3. **`LessonRepositoryImpl.kt` (`QuestionEntity.toStored`)** lupa menyalin `familyId`, `conceptId`, `sealedForTryOut`, `verificationLevel` → sudah dilengkapi.
4. **`SettingsSections.kt`** menampilkan `"Belum diatur"` saat `examDateEpochDay == null` walau Beranda menghitung mundur ke `2 Feb 2027` → kini menampilkan **`"2 Feb 2027 (bawaan)"`** (terverifikasi screenshot `r5f_settings_default_date.png`).
5. **`AttemptRepositoryImpl.kt`** masih menyimpan fungsi mati `recordQuestionMemory` → dihapus.
6. **`ProgressBackupRepositoryImpl.kt`** belum membersihkan paket impor/AI lama sebelum restore cadangan `v2` → ditambahkan `deleteNonAssetQuestions()` + `deleteNonAssetPacks()` (hanya untuk `schemaVersion >= 2`, paket `ASSET:%` aman).
7. **Fitur Bagian 10 terlewat**: kartu **`Perkiraan Stok per Submateri (Hari)`** ditambahkan di `LiveTestScreen` melalui `LiveTestComposer.computeStockBySubCategory` (terverifikasi screenshot `r5f_livetest_stock_days.png`).
8. **9 soal TWK/TKP lama berpengecoh terlalu jelas + 32 opsi skor-5 TKP berkoma-tiga tidak alami** (`twk-bn-001`, `tkp-ext-pro-04`, `twk-v2-bn-13`, `twk-v2-int-03`, `twk-v2-int-08`, `twk-v2-nas-06`, `twk-v2-nas-13`, `twk-v2-nas-16`, `twk-v2-nas-21`, serta 5 di `pack_dasar_skd_2026.json` + 27 di 6 pack TKP) → seluruhnya ditulis ulang. Pemeriksaan ulang: **`REMAINING CARTOON HITS: 0 []`**, **`REMAINING TKP SCORE-5 COMMA TRIPLETS: 0 []`**.
9. **Tangkapan kritis build/cache di emulator**: race daemon Gradle sempat menyebabkan `hiltJavaCompileDebug` tidak sinkron (`NoClassDefFoundError: SkdMasterApp_GeneratedInjector`). Diatasi tuntas dengan **`clean assembleDebug --no-build-cache`**, diverifikasi via `dexdump` (`SkdMasterApp_GeneratedInjector` ada di `classes3.dex`), dan diuji hidup di `Pixel_7_Pro` (**`LaunchState: COLD`, Logcat 0 crash**).

### Skor `checkBank` Final Pasca Audit #2
- `ADAPTASI_TIK` `3,552` | `ANTI_RADIKALISME` `3,483` | `JEJARING_KERJA` `3,345` | `PELAYANAN_PUBLIK` `2,310` | `PROFESIONALISME` `3,138` | `SOSIAL_BUDAYA` `3,448`
- `BAHASA_INDONESIA` `0,185` | `BELA_NEGARA` `0,323` | `EMPAT_KONSENSUS` `0,258` | `INTEGRITAS` `0,323` | `NASIONALISME` `0,323` | 7 TIU statis `0,000`
- **47/47 generator & template PASS**, C12 `'+ -'` = 0, meta-test `5/5`, **37.338 variasi unik TIU**.

## 6. Audit & Penyempurnaan Menyeluruh WP0–WP7 (28 Desember 2026 — Final V4)

### A. Ringkasan Bank Soal Statis Final (`586 STATIC + 65 DYNAMIC = 651` item, `checkBank` **18/18 LULUS**)
| Submateri | n | Pengklasifikasi NB (Final WP7) | Bersegel Try Out | Sisa Latihan | Status |
|---|---:|---:|---:|---:|---|
| `ADAPTASI_TIK` | 48 | **3,479** (≤ 3,60) | 21 | 27 | **LULUS** |
| `ANTI_RADIKALISME` | 50 | **3,380** (≤ 3,60) | 24 | 26 | **LULUS** |
| `JEJARING_KERJA` | 48 | **3,583** (≤ 3,60) | 21 | 27 | **LULUS** |
| `PELAYANAN_PUBLIK` | 50 | **3,520** (≤ 3,60) | 24 | 26 | **LULUS** |
| `PROFESIONALISME` | 50 | **3,320** (≤ 3,60) | 24 | 26 | **LULUS** |
| `SOSIAL_BUDAYA` | 48 | **3,562** (≤ 3,60) | 21 | 27 | **LULUS** |
| `BAHASA_INDONESIA` | 53 | **0,321** py / **0,302** kt (≤ 0,35) | 18 | 35 | **LULUS** |
| `BELA_NEGARA` | 54 | **0,333** (≤ 0,35) | 18 | 36 | **LULUS** |
| `EMPAT_KONSENSUS` | 54 | **0,315** (≤ 0,35) | 18 | 36 | **LULUS** |
| `INTEGRITAS` | 55 | **0,345** (≤ 0,35) | 18 | 37 | **LULUS** |
| `NASIONALISME` | 55 | **0,345** (≤ 0,35) | 18 | 37 | **LULUS** |
| 7 Submateri TIU statis (`n=3`/sub) | 21 | **0,000** | 0 | 21 | **LULUS (7/7)** |

- **Generator & Template (`checkBank`)**: **49/49 entri generator & template PASS** (2.000 seed/entri) + **3/3 pengklasifikasi teks generator PASS** (`logic.syllogism 0,256`, `twk.fact_table 0,034`, `twk.bahasa_indonesia(efektif) 0,219`).
- **C12 (`+ -`)**: **0** temuan. **Trigram lintas paket ≥ 0,70 tanpa `familyId` sama**: **0** temuan.
- **Kutipan sumber resmi (`scripts/verify_source_quotes.py`)**: **`58/58 OK, issues=0`**; self-test **`5/5 (100%)`**.
- **Meta-test (`PlantedDefectMetaTest`)**: **`caught=5/5 (100%) missed=[]`**.
- **Variasi unik TIU (`TiuUniquenessAuditTest`)**: **`37.455`** (`ANALITIS 4.488`, `BERHITUNG 3.732`, `DERET_ANGKA 2.188`, `FIGURAL_ANALOGI 3.934`, `FIGURAL_MATRIKS 3.324`, `FIGURAL_SERIAL 3.049`, `INDUKTIF 2.285`, `PERBANDINGAN_KUANTITATIF 1.731`, `SILOGISME 1.911`, `SOAL_CERITA 10.813`).

### B. Kerjakan Buta (WP6) & Penyegelan 3 Try Out Penuh (225 Soal)
- **TWK (150 soal R5 Batch 1–5)**: 2 pemeriksa buta independen + 2 *Devil's Advocate* → **149/150 LULUS langsung**; **1 cacat hukum tertangkap (`twk-r5-b4-014`)**: UU 23/2019 Pasal 4 ayat (2)-(3) & Penjelasan mendefinisikan *ancaman hibrida* sebagai perpaduan militer + nonmiliter, sehingga peretasan tanpa unsur bersenjata adalah **ancaman nonmiliter**. Redaksi ditulis ulang dan diverifikasi ulang oleh 2 pemeriksa buta (keduanya memilih kunci tepat tanpa jawaban alternatif; catatan kecil redaksi memakai frasa `"Bentuk nonmiliter ... sektor"` demi menjaga keseimbangan Naive Bayes `BELA_NEGARA = 0,333`).
- **TKP (206 soal: 150 R5 Batch 1–5 + 56 `v2`)**: 2 penilai buta (`rank 5 == key`, `rank 1 == key`, `Spearman ≥ 0,80`) → **150/206 LULUS** (Wave 2: `125/168`, gagal B4–B5 `14/60 = 23,3% < 40%`; V2-extra: `25/38`). **56 soal TKP gagal ditahan berstatus `UNVERIFIED` dan TIDAK disegel**.
- **Sebaran `verificationLevel` (586 statis)**: `OFFICIAL_SOURCE = 43`, `AI_DUAL_CHECKED = 276`, `UNVERIFIED = 267`, **`reviewed: true = 0`**.
- **Try Out bersegel**: **`225` soal terverifikasi** (`90 TWK + 135 TKP`, `familyId` unik per submateri, `sealedTryOutPoolIsVerifiedAndSupportsThreeFreshTryOuts` LULUS → **3 Try Out penuh segar**).

### C. Temuan Jujur **GAGAL** — Uji Tanpa Stem LLM (Batch 4+5)
- **TWK Batch 4+5**: **`57/60 = 0,950`** (batas ≤ `0,35` → **GAGAL**). *(Catatan: file gabungan awal sempat menyimpan duplikat kunci `tkp-` yang memunculkan angka palsu `17/60`; kesalahan ini terdeteksi dan diuji ulang bersih terhadap 60/60 TWK.)*
- **TKP Batch 4+5**: **`234/60 = 3,900`** (batas ≤ `3,60` → **GAGAL**).
- **Akar masalah & tindak lanjut**: walau seluruh 18/18 heuristik + Naive Bayes `checkBank` lulus, LLM mampu menebak secara semantik karena pola *"1 opsi konstitusional/baik vs 4 opsi buruk/menyimpang"* pada TWK dan sifat inheren SJT pada TKP. **`docs/PANDUAN_SOAL.md` Bagian 2.1** telah diperbarui dengan aturan wajib *distraktor setara nilai* untuk Batch 6+ dan revisi TWK Batch 4+5.

### D. Audit Independen Akhir WP7 (`Final V4 Independent Auditor`, 220 Soal Acak + >50 Baca Penuh)
- **Temuan awal**: `0 KRITIS`, `2 TINGGI`, `2 SEDANG`, `3 RENDAH`.
  - **`TINGGI #1` (DIPERBAIKI di commit `8f114bf`)**: cacat logika *modus tollens* pada `tiu-sil-002` (`pack_dasar_skd_2026.json`, unsealed) — kunci sebelumnya mempersempit `~p` menjadi *"Curah hujan ... ringan atau sedang"* padahal bisa tidak hujan sama sekali. Diperbaiki menjadi *"Kondisi hari ini tidak mengalami hujan deras."* beserta pembahasan *modus tollens* yang benar.
  - **`TINGGI #2` (TERCATAT JUJUR, BELUM DIREVISI)**: pola semantik *"1 baik vs 4 buruk"* pada TWK Batch 1–5 & v2 (sejalan dengan hasil No-Stem LLM `0,950`).
  - **`SEDANG #1` (DIPERBAIKI di commit `8f114bf`)**: 10 penjelasan TKP Batch 4–5 (6 bersegel, 4 non-segel) sempat menyebut rincian *"plus ..."* yang telah dipotong dari teks opsi; seluruhnya diselaraskan 1-untuk-1 dengan teks opsi aktual.
  - **`SEDANG #2` (DIPERBAIKI di commit `8f114bf`)**: frasa kaku/kurang tepat pada `tiu-sil-001` (`Nol` → `Tidak ada`, hapus `resmi`), `tiu-sil-003`, `tkp-r5-b5-015`, `twk-r5-b4-016`, `twk-r5-b4-017`, dan `twk-r5-b4-029` (`sesuai arus`).
  - **`RENDAH` (tercatat)**: 3 soal statis `PERBANDINGAN_KUANTITATIF` memang ber-4 opsi (sesuai aturan §8); `recordAnswer` memperbarui `timesSeen` tiap kali pilihan diubah di mode non-deferred; kutipan `twk-r5-b4-014` merujuk klausa umum Pasal 4 ayat (3).
- **Invarian kode**: seluruhnya **LULUS** (`0` `import android.` di `domain/` & `core/`, `0` izin `INTERNET`, `0` `TODO()`/`@Ignore`, `0` `reviewed: true`, `0` referensi huruf opsi A–E di pembahasan, isolasi segel `LiveTestComposer`, `finishAttempt` atomik `IN_PROGRESS`, `TEBAK` tidak menaikkan penguasaan, `exposure_ledger` hanya dicatat saat tampil, backup/restore v2 lengkap).

### E. Catatan Penandatanganan & Lingkungan Lokal
- `rilis\sebelum-v4.apk` **tidak ada** di mesin lokal ini (`C:\Users\user\Documents\SKDMaster`), sehingga uji timpa dari APK pra-V4 tidak bisa diulang di sini (uji migrasi Room v1→v7 tetap lulus di `connectedDebugAndroidTest`).
- Sertifikat debug APK (`rilis\skd-master-v4-final.apk`, `73.223.132` byte) di mesin ini memiliki SHA-256 **`ae1f71cf00160b445795a387999c609597056f5d52bb9489f649807e34e15ba0`**, berbeda dari catatan mesin sebelumnya (`C:\Users\nesar`: `bbf97ba48e7aa77537aa869cbdcd5dc72bea717f6708f82c2dd7cd2d58d5f6af`) karena debug build memakai `~/.android/debug.keystore` masing-masing komputer.

## 7. Audit Pabrik Soal Batch 6 & Batch 7 + Segel Try Out ke-4 (2 Januari 2027)

### A. Ringkasan Bank Soal Statis Final (`706 STATIC + 65 DYNAMIC = 771` item, `checkBank` **18/18 LULUS**)
| Submateri | n | Pengklasifikasi NB (`checkBank`) | Bersegel Try Out | Sisa Latihan | Status |
|---|---:|---:|---:|---:|---|
| `ADAPTASI_TIK` | 58 | **3,241** (≤ 3,60) | 28 | 30 | **LULUS** |
| `ANTI_RADIKALISME` | 59 | **3,119** (≤ 3,60) | 32 | 27 | **LULUS** |
| `JEJARING_KERJA` | 56 | **3,304** (≤ 3,60) | 28 | 28 | **LULUS** |
| `PELAYANAN_PUBLIK` | 58 | **3,448** (≤ 3,60) | 32 | 26 | **LULUS** |
| `PROFESIONALISME` | 60 | **3,000** (≤ 3,60) | 32 | 28 | **LULUS** |
| `SOSIAL_BUDAYA` | 63 | **3,302** (≤ 3,60) | 28 | 35 | **LULUS** |
| `BAHASA_INDONESIA` | 66 | **0,273** (≤ 0,35) | 24 | 42 | **LULUS** |
| `BELA_NEGARA` | 66 | **0,273** (≤ 0,35) | 24 | 42 | **LULUS** |
| `EMPAT_KONSENSUS` | 66 | **0,273** (≤ 0,35) | 24 | 42 | **LULUS** |
| `INTEGRITAS` | 66 | **0,288** (≤ 0,35) | 24 | 42 | **LULUS** |
| `NASIONALISME` | 67 | **0,269** (≤ 0,35) | 24 | 43 | **LULUS** |
| 7 Submateri TIU statis (`n=3`/sub) | 21 | **0,000** | 0 | 21 | **LULUS (7/7)** |

- **Total statis**: **`706`** (`TWK: 331`, `TKP: 354`, `TIU: 21`).
- **Sebaran `verificationLevel`**: `OFFICIAL_SOURCE = 81` (+38), `AI_DUAL_CHECKED = 336` (+60), `UNVERIFIED = 289`, **`reviewed: true = 0`**.
- **Try Out bersegel**: **`300` soal terverifikasi** (`120 TWK + 180 TKP`, `familyId` unik/submateri, sisa Latihan `26–43` soal/submateri) → **`4 Try Out penuh segar`**.

### B. Perkembangan Uji Tanpa Stem LLM (`docs/PANDUAN_SOAL.md` §2.2)
| Batch | TWK (batas ≤ 0,350) | TKP (batas ≤ 3,600) | Catatan Jujur |
|---|---:|---:|---|
| Batch 4+5 (riwayat) | `57/60 = 0,950` **FAIL** | `234/60 = 3,900` **FAIL** | Pola lama *1 baik vs 4 buruk* (belum direvisi) |
| Batch 6 | **`5/30 = 0,167` PASS** (R3) | `R4 3,733` / `R5 4,133` (**rerata `3,933` FAIL**) | TWK turun di bawah acak (`0,200`). TKP mencatat variansi tinggi `n=30` (submateri tak tersentuh melonjak `3,25→5,00`). |
| Batch 7 | **`9/30 = 0,300` PASS** (R2) | **`95/30 = 3,167` PASS** (draf 1!) | Resep **Sumbu Kontinum Tunggal & Kontradiksi Tegas Skor 1** mencetak sebaran `{1:6, 2:5, 3:6, 4:4, 5:9}` (acak = `3,000`). |

### C. Hasil Kerjakan Buta (Batch 6, Batch 7, & PRO-7)
- **TWK Batch 6**: 2 Blind Solver **`30/30`**, Pembantah menangkap **1 FATAL** (`twk-r5-b6-019`: *"kekuasaan rakyat atas hukum dasar"* → diperbaiki menjadi *"menurut hukum dasar"* sesuai Pasal 1 ayat (2) UUD 1945) + poles 6 catatan ringan; re-verify 2 penjawab **`7/7`**, `0` fatal → **`18 OFFICIAL_SOURCE` + `12 AI_DUAL_CHECKED`**.
- **TKP Batch 6**: 2 Blind Ranker → **`13/30` LULUS** penuh (`rank5`, `rank1`, `Spearman ≥ 0,80`; **29/30** tepat skor 5). **17 soal gagal** ditahan `UNVERIFIED` dan **tidak disegel**.
- **TWK Batch 7**: 2 Blind Solver **`30/30`**, Pembantah menangkap **1 FATAL** (`twk-r5-b7-027`: stem mencampur orientasi pelayanan & akuntabilitas → diperbaiki fokus ramah/solutif/kepastian layanan) + poles `023`/`029`; re-verify 2 penjawab **`3/3`**, `0` fatal → **`20 OFFICIAL_SOURCE` + `10 AI_DUAL_CHECKED`**.
- **TKP Batch 7**: 2 Blind Ranker → **`20/30` LULUS** (`SOSIAL_BUDAYA +6, ANTI_RADIKALISME +4, ADAPTASI_TIK +4, PROFESIONALISME +3, PELAYANAN_PUBLIK +2, JEJARING_KERJA +1`). **10 soal gagal** ditahan `UNVERIFIED` dan **tidak disegel**.
- **PRO-7 lama (`pack_dasar_skd_2026.json` & `pack_tkp_lengkap_2026.json`)**: **`5/7` LULUS** (`tkp-ext-pro-01..04`, `tkp-pro-001`, `rho = 0,90–1,00`); `tkp-pro-002/003` tetap `UNVERIFIED`.

### D. Bukti Gerbang Wajib Penuh (`assembleDebug testDebugUnitTest lintDebug checkBank`)
- **`BUILD SUCCESSFUL in 3m 48s`** (62 actionable tasks: 34 executed, 28 up-to-date).
- **`testDebugUnitTest`**: **`92/92 PASS`** (31 suite, 0 fail, 0 skip).
- **`lintDebug`**: **`0 error`** (`107 warning`).
- **`checkBank`**: **`18/18` statis PASS**, **`49/49` GEN+TPL + `3/3` pengklasifikasi teks PASS**, `C12 = 0`, trigram lintas paket `≥ 0,70` = **`0`**, **`verify_source_quotes = 96/96 OK`**, **`PlantedDefectMetaTest = 5/5 (100%)`**, **`TiuUniquenessAuditTest = 37.455 variasi unik TIU`**, **`sealedTryOutPoolIsVerifiedAndSupportsThreeFreshTryOuts` PASS**.
