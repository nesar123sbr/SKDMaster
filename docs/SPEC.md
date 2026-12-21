# Spesifikasi SKD Master

Dokumen ini menyimpan salinan lengkap spesifikasi acuan proyek SKD Master (Bagian B dari instruksi awal) agar selalu tersedia lintas sesi.

## 1. Produk

| Mode | Isi | Umpan balik |
|---|---|---|
| Belajar (pembelajaran awal) | Materi per submateri, rumus/trik, contoh dinamis, mini-kuis, progres | langsung |
| Latihan | Pilih materi, jumlah, tingkat, sumber; adaptif | langsung per soal |
| Latihan Soal | Paket tetap seperti buku soal; bisa diulang dengan acakan baru | di akhir |
| Live Test | Simulasi CAT: timer, nomor soal, ragu-ragu, skor, status ambang | di akhir |

Ditambah Statistik (total benar, salah, kosong, nilai semuanya, tren) dan Riwayat.

Prinsip:
1. Jawaban kunci tidak boleh salah, lebih baik soal dibuang.
2. Progres tidak boleh hilang.
3. Tidak membosankan.
4. Menambah soal tidak boleh butuh ubah kode.

## 2. Aturan SKD 2026

Acuan: KepmenPANRB Nomor 674 Tahun 2026 (20 November 2026).

| Tes | Soal | Nilai | Maks |
|---|---|---|---|
| TWK | 30 | benar 5; salah/kosong 0 | 150 |
| TIU | 35 | benar 5; salah/kosong 0 | 175 |
| TKP | 45 | tiap opsi 1–5; kosong 0 | 225 |
| Total | 110 | | 550 |

Durasi 100 menit (130 menit untuk penyandang disabilitas sensorik netra pada kebutuhan khusus disabilitas).

Ambang batas menurut jenis kebutuhan (dipilih di Pengaturan):
- `UMUM` (default): TWK ≥ 65 DAN TIU ≥ 80 DAN TKP ≥ 166
- `CUMLAUDE_DIASPORA`: total ≥ 311 DAN TIU ≥ 85
- `DISABILITAS_PAPUA`: total ≥ 286 DAN TIU ≥ 60

Di UI sebut "Memenuhi ambang batas", bukan "Lulus CPNS": lolos ke SKB juga ditentukan peringkat.

### 2.1 Kode submateri (resmi) dan kuota simulasi

Kuota per submateri tidak diatur resmi; disimpan di `assets/config/skd_config.json` agar dapat diubah, dengan keterangan pada layar pra-tes:
- **TWK (30):** `NASIONALISME` 6, `INTEGRITAS` 6, `BELA_NEGARA` 6, `EMPAT_KONSENSUS` 6, `BAHASA_INDONESIA` 6.
- **TIU (35):**
  - Verbal (11): `SILOGISME` 4, `INDUKTIF` 3, `ANALITIS` 4
  - Numerik (17): `BERHITUNG` 4, `DERET_ANGKA` 5, `PERBANDINGAN_KUANTITATIF` 3 (2 atau 3 data), `SOAL_CERITA` 5
  - Figural (7): `FIGURAL_SERIAL` 3, `FIGURAL_ANALOGI` 2, `FIGURAL_MATRIKS` 2
- **TKP (45):** `PELAYANAN_PUBLIK` 8, `JEJARING_KERJA` 7, `SOSIAL_BUDAYA` 7, `ADAPTASI_TIK` 7, `PROFESIONALISME` 8, `ANTI_RADIKALISME` 8

Analogi kata dan ketidaksamaan gambar tidak tercantum lagi di kisi-kisi 2026: jangan dibuat.

## 3. Teknis

- Kotlin, Jetpack Compose, Material 3, Navigation Compose (route type-safe), Hilt + KSP, Coroutines/Flow, Room (export schema + migrasi), kotlinx.serialization, DataStore, Paging 3, WorkManager.
- Satu modul `app`, paket:
  - `core/`: `SkdConfig`, `Clock`, dispatcher, seed
  - `data/`: `db/`, `pack/`, `repo/`, `prefs/`
  - `domain/`: `model/`, `scoring/`, `selector/`, `usecase/`, `engine/` (`expr/`, `template/`, `generator/`, `figural/`, `verify/`)
  - `ui/`: `theme/`, `nav/`, `components/`, `home/`, `learn/`, `practice/`, `livetest/`, `result/`, `stats/`, `settings/`

## 4. Data (Room)

- `Question(id, packId, kind, category, subCategory, tagsJson, difficulty 1..3, payloadJson, contentHash, reviewed, active, reportedWrong)` dengan index `(category, subCategory, active)`, `difficulty`, `packId`.
- `Pack(packId, title, version, source, questionCount, importedAt, active)`
- `Lesson(...)`, `LessonProgress(lessonId, status, scrollPos, completedAt)`
- `Attempt(id, mode, title, startedAt, endsAtEpochMs?, finishedAt?, status, profile, thresholdsJson, scoreTwk, scoreTiu, scoreTkp, total, passed)`
- `AttemptItem(id, attemptId, position, questionId, seed, resolvedJson, selectedOptionId?, scoreEarned, flagged, timeSpentMs, answeredAt?)`
- `Bookmark`, `QuestionStat(questionId, timesSeen, timesBest, lastSeenAt, lastWasWrong)`

Skor = jumlah skor opsi yang dipilih. Huruf A–E dibuat saat render, tidak pernah disimpan. Perubahan jawaban, ragu-ragu, dan posisi soal langsung ditulis ke DB.

## 5. Bank soal (JSON)

- Lokasi: `app/src/main/assets/packs/*.json` + import Storage Access Framework (SAF).
- Jenis soal: `STATIC`, `TEMPLATE`, `GENERATOR`.
- Validasi error (soal dilewati): `id` unik, submateri dikenal, `explanation` ada, tepat 5 opsi (perbandingan kuantitatif boleh 4 opsi tetap), TWK/TIU tepat satu skor 5 lainnya 0, TKP skor 1..5 masing-masing sekali, teks opsi unik, semua `{placeholder}` punya sumber.
- Lint (peringatan): pembahasan menyebut huruf opsi, opsi terbaik terpanjang pada >40% soal, soal nyaris duplikat (normalisasi teks + kemiripan trigram), `reviewed:false`.
- Importer: background, decode streaming, transaksi per 500 soal, upsert bila `contentHash` berubah, pertahankan `reportedWrong` dan statistik, batas ukuran wajar, path gambar aman (base64 pada import).

## 6. Mesin soal dinamis

- Evaluator ekspresi buatan sendiri: Pratt parser, bilangan rasional (`BigInteger`), operator `+ - * / % ^`, perbandingan, `&& ||`, fungsi `abs round floor ceil sqrt min max pow gcd lcm mod`, format `int decimal:N rupiah percent fraction clock text`. Resample maks 200x; distraktor cacat diganti otomatis tanpa buang soal.
- Determinisme: FNV-1a 64-bit dari `questionId|attemptId|position`.
- Dual-path generator + independent verifier (berhitung, cerita, deret, perbandingan kuantitatif, silogisme 256 model Venn, analitis brute-force, induktif, figural).
- Figural berbasis Compose Canvas (`FIGURAL_SERIAL`, `FIGURAL_ANALOGI`, `FIGURAL_MATRIKS`), pengecekan keunikan visual kanonik dengan simetri, kontras terang/gelap, aksesibel (`contentDescription`).
- Variasi teks: tabel fakta TWK (`assets/facts/*.json`, `verified:false` tidak dipakai di Live Test), tabel Bahasa Indonesia, TKP hanya `slots` & `stemVariants`, pool netral (`assets/pools/`).

## 7. Pemilih soal

- Weighted random: belum pernah dilihat > pernah salah > lama tidak muncul; kurangi dilihat <7 hari; tambah porsi submateri lemah (Latihan).
- `reportedWrong` tidak pernah dipilih. Filter opsional "hanya soal yang sudah ditinjau".
- Tanpa soal kembar (berdasarkan hasil render) dalam satu sesi.
- Bank kurang: tampilkan kekurangan secara transparan dan tawarkan simulasi mini proporsional (jangan gandakan diam-diam).

## 8. Layar

Bottom bar: Beranda · Belajar · Latihan · Live Test · Statistik.
- Beranda, Belajar, Latihan (Topik | Paket), Live Test (CAT lengkap, timer tahan rotasi/process death, auto-submit), Hasil & Review (termasuk "Laporkan soal salah" + ekspor daftar), Statistik (agregasi, tren grafik, riwayat), Pengaturan (tema, font, profil ambang, durasi, target harian, tanggal ujian, pengingat, filter ditinjau, kelola pack/import/laporan, backup/restore JSON, reset konfirmasi ganda, versi bank soal).

## 9. Kualitas & Tes Wajib

- Lancar hingga 20.000 soal (query terindeks, Paging 3, startup cepat).
- Tahan data rusak, aksesibilitas (>=48dp, font 200%, TalkBack), tanpa izin internet.
- Tes wajib: scoring, parser ekspresi (termasuk input jahat), fuzz 1.000 seed tiap template/generator, determinisme, importer, validasi semua pack assets, composer, timer dengan jam palsu, ViewModel Latihan & Live Test, migrasi Room.

## 10. Fase (0–11) & 11. Definisi Selesai

- Fase 0 Audit → 1 Fondasi → 2 Irisan tipis → 3 Bank soal → 4 Numerik → 5 Logika & teks → 6 Figural → 7 Belajar → 8 Latihan penuh → 9 Live Test → 10 Statistik → 11 Poles & Audit akhir.
- Checklist selesai: build/tes/lint hijau, 4 mode + statistik offline, Live Test 30/35/45 soal 100 menit + profil ambang benar, semua submateri 2026 tanpa analogi kata/ketidaksamaan gambar, dinamis + snapshot riwayat utuh, impor ribuan soal tanpa rebuild, README lengkap.
