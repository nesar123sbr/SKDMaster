# PLAN V4 — SKD Master Siap Tempur (SKD CPNS 2026)

Acuan utama: `docs/TUGAS_V4.md` (menang bila bertentangan dengan dokumen lain).
Branch: `main` di worktree utama `C:\Users\nesar\Documents\SKDMaster`. Tag pra-V4: `sebelum-v4`.
Salinan APK pra-V4 (tidak di-commit): `rilis/sebelum-v4.apk`.

## Strategi Rilis Berurutan

### R1 — Data Aman, Kisi-Kisi Baru & Cacat Lama (C1–C12)
1. **Gerbang `checkBank` & Alat "Tebak Curang" (`domain/quality/`) lebih dulu** — sebagai tes gagal untuk C1–C4 sekaligus pengukur sebelum/sesudah di `docs/AUDIT_V4.md`.
2. **Kisi-kisi 674/2026** — tambah profil `OLAHRAGAWAN_BERPRESTASI` (tanpa angka tetap), perbarui `skd_config.json`, beri label `"perkiraan"` pada pembagian kuota submateri, pastikan `ANALOGI_KATA` & `KETIDAKSAMAAN_GAMBAR` tidak pernah muncul di alur aktif sambil menjaga riwayat lama terbaca.
3. **Perbaikan C1–C12 (TDD: tes gagal dulu → perbaiki)**:
   - C1 `FiguralGenerators.kt`: distraktor dari salah nalar (salah arah/langkah/sebagian aturan), hapus bias `shapes[2]` di Matriks Latin.
   - C2 `TextGenerators.kt`: acak pola salah di ketiga kata `buildBakuQuestion` (hilangkan bias kata ke-3 selalu salah).
   - C3 `NumericGenerators.kt`, `WordProblemGenerator.kt`, `TemplateEngine.kt`: geser rentang distraktor secara acak agar kunci tidak condong ke nilai tengah.
   - C4 `FiguralCanvas.kt`: proporsi lengan `L_SHAPE` ≈ 2:1 agar kiralitas langsung jelas.
   - C5 `SkdScorer.kt` & `ResultScreen.kt`: tes parsial/mini tanpa status ambang penuh; grafik tren hanya SKD penuh 110 soal.
   - C6 `AttemptDao.completeAttemptIfInProgress` & `AttemptRepositoryImpl.finishAttempt`: idempoten atomik `WHERE status = 'IN_PROGRESS'` dalam satu transaksi + tes konkurensi.
   - C7 `LiveTestSessionViewModel` & `PracticeSessionViewModel`: catat waktu per soal saat pindah tanpa menjawab dan saat aplikasi ke background (`ON_STOP`/`ON_PAUSE`).
   - C8 `StatsDao` & `StatsAggregator`: pisahkan metrik Try Out SKD penuh (110 soal) dari mini-kuis/latihan/parsial.
   - C9 `QuestionDao` projection ringan tanpa `payloadJson` + pemilihan berbobot O(n log n) (Efraimidis-Spirakis / prefix tree).
   - C10 `PackImportProcessor`: deteksi kembar antarpaket, cegah timpa diam-diam ID beda `packId`, nonaktifkan soal yang dihapus dari paket baru.
   - C11 `ProgressBackupPayload` v2: ikutkan paket & soal impor/AI + tabel paparan/kesalahan + backward-compatible v1.
   - C12 Format aljabar `AlgebraFormatter` untuk menghilangkan tampilan `"5x + -12"`.
4. **Perbaikan audit alur**: peringatan soal kosong tanpa minus, tidak ada huruf opsi di pembahasan.
5. Gerbang penuh (`assembleDebug testDebugUnitTest lintDebug checkBank`) + uji upgrade emulator dari `rilis/sebelum-v4.apk`.

### R2 — Mesin Anti-Ulang, Gerbang Kualitas Penuh, Kunci Terpercaya & Awal Pabrik Soal
1. **Room v6 → v7** (ekspor skema & migrasi):
   - Kolom `familyId`, `conceptId`, `sealedForTryOut`, `verificationLevel` pada `questions`.
   - Tabel `exposure_ledger` permanen dengan constraint unik (`exposureKey`) + migrasi otomatis dari `attempt_items`, `question_deck_seen`, `seen_variations`.
   - Tabel `mistake_entries` (Buku Kesalahan), `session_meta` (confidence/urutan/tempo).
2. **Mesin Anti-Ulang**: sidik jari dinormalisasi (abaikan urutan opsi, tanda baca, nama pengganti), generator key (jenis pola + struktur + angka + syarat), trigram ≥ 0,85 / 0,70–0,85 satu `familyId`, pengembalian reservasi yang tak tampil, hapus fallback daur ulang diam-diam, Try Out bersegel + tampilan `"Try Out segar tersisa: N"`, performa < 1 detik untuk 50.000 soal di JVM.
3. **Gerbang Tidak Bisa Ditebak + Penanaman Cacat Buatan (Meta-Test 100%)**: seluruh 11 heuristik Tebak Curang + pengklasifikasi teks opsi (validasi silang) + uji subagent tanpa stem.
4. **Kunci Terpercaya**: simpan sumber di `content/sources/`, skrip cek kutipan persis, perbaiki kata baku rawan (`alfa`, `formil`, `bis`), label verifikasi (`Sumber resmi dicek`, `Diperiksa ganda oleh AI`, `Ditinjau manusia`), karantina + alasan pada "Laporkan soal salah".
5. **Perluas Generator TIU** memenuhi kuota jenis minimum (Silogisme ≥ 10, Induktif ≥ 10, Analitis ≥ 8, Berhitung ≥ 10, Deret ≥ 15, Perbandingan Kuantitatif ≥ 10, Soal Cerita ≥ 25, Serial ≥ 8, Analogi Gambar ≥ 8, Matriks 3×3 ≥ 10 aturan gabungan) → ≥ 1.000 variasi unik/submateri, total ≥ 30.000.

### R3 — Diagnostik, Latihan Hari Ini, Buku Kesalahan, Pembahasan & M1
- Isian tanggal ujian bawaan 2 Feb 2027, diagnostik awal & peta penguasaan (soal baru saja), tombol "Latihan Hari Ini", Yakin/Ragu/Tebak, Buku Kesalahan satu ketukan, pembahasan terstruktur + cara cepat.
- Pabrik soal TWK/TKP menuju **M1** (TWK ≥ 750, TKP ≥ 900, tiap submateri ≥ 150) melalui `docs/PANDUAN_SOAL.md` + `content/STATE.json`.

### R4 — Tempo, Analisis Jujur, Cadangan Otomatis SAF & Materi Belajar
- Indikator tempo ±54 dtk/soal (bisa dimatikan), laporan jenis lambat, latihan "lewati dulu", analisis ambang vs target 440 (110/135/195), indikator "Siap" (3 Try Out penuh berturut-turut), cadangan otomatis SAF tiap selesai sesi, penguatan materi belajar per konsep, audit ilustrasi batch 1 & 2.

### R5 — M2, Audit Akhir Independen & APK Final
- Lanjutkan pabrik soal sampai **M2** (TWK ≥ 1.500, TKP ≥ 1.800) bila kuota/sumber memungkinkan (atau catat jujur angka akhir & `TERBLOKIR`).
- Subagent independen audit ≥ 200 soal acak, perbaiki temuan kritis/tinggi, gerbang penuh + uji upgrade emulator + laporan akhir jujur.
