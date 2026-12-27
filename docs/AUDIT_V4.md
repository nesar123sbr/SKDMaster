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
*(Diperbarui setelah perbaikan R1, R2, dan R3–R5.)*
