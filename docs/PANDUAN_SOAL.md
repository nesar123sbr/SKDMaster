# PANDUAN SOAL SKD MASTER V4

Acuan resmi: **KepmenPANRB 674/2026** (ditetapkan 20 November 2026) dan **UU 20/2023** (nilai dasar ASN). Sumber kebenaran proyek: `docs/TUGAS_V4.md`.

## 1. Aturan Keras Mutu & Kejujuran
1. **Kunci tidak boleh salah.** Ragu = buang, jangan menebak.
2. **Dilarang menyalin** soal dari buku, bimbel, situs try out, atau "bocoran". Semua soal orisinal.
3. **Sumber resmi wajib disimpan di `content/sources/`.** Setiap soal TWK faktual wajib menyertakan `sourceFile`, `sourceRef` (pasal/bagian), dan `sourceQuote` yang **cocok persis** saat dicek oleh `python scripts/verify_source_quotes.py`.
4. **`reviewed: false` wajib** untuk semua soal buatan AI/agen. Hanya manusia yang boleh mengubah `reviewed: true`.
   - `verificationLevel`:
     - `"OFFICIAL_SOURCE"` — fakta dicocokkan persis ke `content/sources/` oleh skrip.
     - `"AI_DUAL_CHECKED"` — lolos Kerjakan Buta dua subagent + pembantah (TWK) atau dua penilai Spearman ≥ 0,8 (TKP).
     - `"UNVERIFIED"` — belum diverifikasi (tidak boleh masuk Try Out bersegel).
5. **Pembahasan dilarang menyebut huruf opsi** (`A`, `B`, `C`, `D`, `E`) karena posisi opsi diacak.

## 2. Anti-Tebak Curang (Wajib Lolos `checkBank`)
Setiap batch wajib lolos semua penebak otomatis dan pengklasifikasi teks opsi (`GuessabilityAuditor` + `OptionTextClassifier`):
- **TWK / TIU (5 opsi)**: tiap heuristik ≤ **0,30**; pengklasifikasi tanpa stem ≤ **0,35**; subagent tanpa stem ≤ **0,35**.
- **Perbandingan Kuantitatif (4 opsi)**: tiap heuristik ≤ **0,35**.
- **TKP (skala 1–5)**: rata-rata skor tiap heuristik ≤ **3,30** (acak = 3,00); pengklasifikasi tanpa stem ≤ **3,60**.

### Aturan Penulisan Opsi Anti-Bocor (WAJIB Dipatuhi!)
1. **Panjang setara.** Selisih panjang karakter opsi terpanjang dan terpendek dalam satu soal maksimal **±12 karakter** (idealnya ≤ 8 karakter). Jangan pernah membuat kunci sebagai opsi paling panjang atau paling detail!
   - Sebar peringkat panjang kunci merata di posisi 1..5 (sekitar 20% terpendek, 20% terpanjang, 60% tengah).
2. **Jumlah kata penghubung setara.** Hitung kata `dan`, `serta`, `sambil`, `lalu` di tiap opsi. Jangan biarkan kunci punya lebih banyak konjungsi daripada pengecoh. Terbaik: **0 atau 1** konjungsi di semua opsi secara merata.
3. **Hindari kata mutlak dan kata kerja negatif di pengecoh.**
   - Daftar rawan mutlak: `selalu`, `tidak pernah`, `semua`, `seluruh`, `pasti`, `hanya`, `mutlak`, `sama sekali`, `tanpa kecuali`, `tidak ada`, `selamanya`.
   - Daftar rawan negatif: `menolak`, `mengabaikan`, `membiarkan`, `menunda`, `menghindari`, `membantah`, `menyalahkan`, `tidak mau`, `melarang`, `memarahi`, `menyerahkan sepenuhnya`, `memutuskan sendiri`, `menyebarkan`, `membocorkan`, `menerima uang`, `menerima hadiah`, `tidak peduli`, `menuntut`, `memaksa`.
   - Pada **TWK**: buat pengecoh sebagai **kekeliruan konsep yang masuk akal** bagi peserta yang sudah belajar (tertukar pasal/sila/asas/fungsi), bukan kalimat ekstrem yang jelas salah.
   - Pada **TKP**: **kelima opsi harus terdengar wajar, sopan, dan profesional** dari sudut pandang pegawai sungguhan — perbedaannya ada pada **tingkat inisiatif, tanggung jawab, prosedur, dan dampak**, BUKAN "yang satu sopan, empat lainnya malas/marah".
4. **Jangan bocorkan kata kunci TKP di skor 5.**
   - Kata rawan: `koordinasi`, `lapor`, `atasan`, `inisiatif`, `segera`.
   - Pakai variasi kata kerja alami yang setara di skor 1–5 (atau sebar kata tersebut secara seimbang ke skor 2–4 juga). Contoh: alih-alih selalu menulis "Segera berkoordinasi dengan atasan", tulis "Menghimpun bukti lebih dulu sebelum berdiskusi dengan pimpinan unit" atau tempatkan kata "lapor"/"koordinasi" juga pada opsi skor 3–4 (mis. sekadar melapor tanpa tindakan nyata).
5. **Hindari kemiripan stem (trigram).** Jangan menyalin frasa khas dari stem hanya ke opsi kunci.
6. **Sebar variasi awalan kata.** Jangan selalu memulai skor 5 dengan pola yang sama (mis. "Menyusun...", "Mengajak...") agar pengklasifikasi `OptionTextClassifier` (unigram + bigram + bucket panjang) tidak bisa menebak.

### 2.1 Pelajaran Uji Tanpa Stem LLM (Batch 4+5) — Aturan Distraktor Setara Nilai
Pada audit Uji Tanpa Stem memakai subagent LLM (Batch 4+5, tanpa melihat stem/bacaan), diperoleh hasil **jujur GAGAL** meski seluruh 18/18 submateri lulus heuristik dan Naive Bayes di `checkBank`:
- **TWK Batch 4+5**: `57/60 = 0,950` (batas ≤ `0,35` → **GAGAL**).
- **TKP Batch 4+5**: `234/60 = 3,900` (batas ≤ `3,60` → **GAGAL**).

**Akar masalah**: Pada TWK, banyak soal masih memakai pola *"1 tindakan konstitusional/etis yang jelas baik vs 4 tindakan yang jelas menyimpang/buruk"* (mis. mengembalikan dana dinas vs menyimpan/mengalihkan dana). Model bahasa besar memahami semantik moral Bahasa Indonesia walaupun tidak melihat soal. Pada TKP (Situational Judgment Test), opsi terbaik secara inheren cenderung paling komprehensif, proaktif, dan sesuai nilai ASN meski tanpa konteks kasus.

**Aturan wajib untuk Batch 6+ dan revisi TWK Batch 4+5**:
1. **TWK Wajib Setara Nilai (Equal-Valence Distractors)**: Kelima opsi TWK harus **sama-sama bernada positif, profesional, legal, atau konstitusional secara permukaan** — misalnya lima penerapan sila/pasal/asas yang semuanya baik, atau lima istilah konsep resmi yang sama-sama sah — sehingga **satu-satunya cara memilih kunci adalah membaca stem/bacaan dan memahami konsepnya**. Dilarang membuat pengecoh yang jelas terdengar "curang", "egois", "malas", atau "menyimpang" bila stemnya tidak menuntut pilihan itu.
2. **TKP Wajib Menjaga Ketegangan Dilema**: Hindari opsi skor 5 yang menggabungkan dua tindakan positif sekaligus sementara opsi lain hanya satu tindakan sederhana. Usahakan kelima opsi sama-sama terdengar wajar dan beritikad baik dengan panjang/kerumitan seimbang; pembeda skor berasal dari ketepatan **prioritas, batas kewenangan, prosedur, dan dampak** terhadap situasi spesifik di stem (bukan sekadar kebaikan umum).
3. **Audit ganda wajib**: Setiap batch baru (Batch 6+) tetap dicek dengan Naive Bayes (`checkBank`) **dan** subagent Tanpa Stem LLM sebagai gerbang tambahan.

### 2.2 Aturan Anti-Kebocoran Generasi ke-2 (Pelajaran Audit Batch 6)
Audit Uji Tanpa Stem LLM pada Batch 6 putaran 1–2 membuktikan bahwa menghapus frasa buruk/tunda saja **belum cukup** (TWK R2 `16/30 = 0,533 > 0,35`; TKP R2 `145/30 = 4,833 > 3,60`). Auditor LLM bersih tetap mampu menebak kunci melalui **sinyal sintaksis halus** pada TWK dan **rekonstruksi skenario** dari tindakan yang kalah secara universal pada TKP. Karena batas resmi (`TWK ≤ 0,35`, `TKP ≤ 3,60`) dan kekuatan auditor tidak boleh dilonggarkan, terapkan dua teknik wajib berikut:

1. **TWK — 5 Syarat Anti-Sinyal Sintaksis & Kesetaraan Konsep**:
   - **Setara cakupan**: dilarang membuat 1 opsi payung luas/holistik vs 4 contoh sempit (semua spesifik setara atau semua tematik setara).
   - **Bingkai sintaksis identik**: seluruh 5 opsi wajib memiliki pola kelas kata dan struktur sama (semua frasa nomina atau semua frasa verba; semua memakai klausa tujuan `agar...` atau tidak satu pun memakainya).
   - **Tanpa kata pengisi buatan**: dilarang menambahkan kata pengisi seperti `baru`, `lain`, atau `luar` khusus pada pengecoh.
   - **5-dari-5 sejajar resmi**: bila kunci berupa istilah/ketentuan undang-undang (mis. Nilai Dasar Bela Negara UU 23/2019, nilai BerAKHLAK UU 20/2023, ruang perisai Garuda UU 24/2009, jenis ancaman Pasal 4 UU 23/2019), keempat pengecoh **wajib** sesama ketentuan resmi sejajar dengan gaya penulisan identik.
   - **Gilir kunci non-stereotip**: jangan selalu menjadikan istilah paling populer/modern (`netralitas`, `ancaman hibrida`, `digitalisasi`, `verifikasi`) sebagai kunci; arahkan kasus pada nilai/konsep lain yang sama sahnya agar tidak bisa ditebak dari prior "paling sering keluar".

2. **TKP — Pola "5 Moda Praktik Terbaik Berbalik Konteks" (*Context-Inverted Best-Practice Modes*)**:
   - **Dilarang** memasukkan tindakan yang secara universal berisiko, lemah, atau melanggar etika bila dibaca tanpa `stem` (mis. membuka akses penuh basis data, memakai antivirus gratis, menyalin data warga ke PC loket, mendahulukan karena iba, pindah gedung mendadak saat acara besok, siaran debat konflik).
   - **Wajib** kelima opsi (skor `5, 4, 3, 2, 1`) merupakan **5 tindakan ASN aktif, legal, sopan, dan berstandar skor 5 pada konteks yang berbeda** dalam ranah kerja yang sama:
     - *Contoh ranah dokumen digital*: (A) olah luring internal, (B) kolaborasi awan resmi, (C) cetak ringkasan untuk pertemuan tatap muka, (D) kirim terenkripsi ke pejabat berwenang, (E) tautan baca-saja di portal publik.
     - *Contoh ranah loket layanan*: (A) nomor bukti manual, (B) pandu anjungan daring, (C) loket prioritas, (D) cek syarat urut antrean, (E) ruang konsultasi tertutup.
   - **Kendala tajam di `stem`**: `stem` wajib memuat kondisi penentu tegas (mis. *server padam total*, *data medis rahasia NIK*, *warga lansia tanpa ponsel*, *tekanan calo menyelak antrean*, *tarif publik untuk 1.000 warga*) yang secara langsung membentuk tangga kesesuaian tegas `5 > 4 > 3 > 2 > 1` saat `stem` dibaca (agar kedua penilai Kerjakan Buta sepakat pada skor 5 & 1 + Spearman ≥ 0,80), namun tetap tak tertebak (~3,0–3,4) bila `stem` disembunyikan.
   - **Simetri objek skenario**: dalam satu soal, **seluruh 5 opsi** wajib menyebut objek skenario yang sama pada tingkat kekhususan yang sama persis — dilarang hanya opsi skor 5 yang menyelipkan kata benda khusus dari `stem` sementara opsi 1–4 memakai kata generik (`berkas`, `dokumen`, `kegiatan`). Selain itu, **objek bersama di opsi harus netral** (mis. `dokumen`, `permohonan`, `info jadwal`), bukan kata yang sudah membocorkan sifat kendala di `stem` (seperti `bukti`, `aduan`, atau `ralat`).
   - **Sumbu kontinum tunggal & kontradiksi tegas skor 1**: susun kelima moda pada satu sumbu logis yang jelas (mis. *privat 1-lawan-1 ↔ loket ↔ anjungan ↔ papan ↔ siaran publik*; *luring terisolasi ↔ terenkripsi ↔ cetak tatap muka ↔ awan tim ↔ portal publik*; *klarifikasi empat mata ↔ rambu grup ↔ panduan kanal ↔ fakta resmi ↔ arsip pengawas*; *dialog tokoh adat ↔ pendamping bahasa ↔ visual terstruktur ↔ pembagian sesi ↔ standar umum seragam*), sehingga **skor 5 menjawab tepat kendala `stem`** dan **skor 1 secara langsung bertentangan dengan kendala `stem`** — dilarang menaruh dua opsi yang sama-sama tidak relevan di posisi 1 dan 2.

## 3. Struktur Soal per Kategori
### TWK (5 submateri sesuai Kepmen 674/2026)
- `NASIONALISME`, `INTEGRITAS`, `BELA_NEGARA`, `EMPAT_KONSENSUS`, `BAHASA_INDONESIA`.
- Utamakan **analisis kasus dan penerapan** (≥ 75%). Hafalan tabel fakta terverifikasi ≤ 25% (satu fakta = satu `familyId`).
- `BAHASA_INDONESIA`: bacaan cukup panjang (≥ 2 kalimat); uji gagasan utama, simpulan, makna kontekstual, koherensi, kalimat efektif, dan ejaan KBBI/EYD. Hindari kata homonim baku (mis. `alpa`/`alfa`, `bus`/`bis`, `formal`/`formil`).

### TKP (6 submateri sesuai Kepmen 674/2026)
- `PELAYANAN_PUBLIK`, `JEJARING_KERJA`, `SOSIAL_BUDAYA`, `ADAPTASI_TIK`, `PROFESIONALISME`, `ANTI_RADIKALISME`.
- Masukkan konteks ASN masa kini: layanan digital, keamanan data, perlindungan data pribadi, hoaks/disinformasi, pemanfaatan AI yang bertanggung jawab, kolaborasi lintas unit.
- Kelima skor **unik** `5, 4, 3, 2, 1` dengan alasan peringkat yang jelas di `explanation` (urut dari prinsip dampak, bukan huruf opsi).

## 4. Alur Batch Pabrik Soal (25–30 Soal per Batch)
1. Tulis JSON ke pack terpisah (`app/src/main/assets/packs/pack_...json`), `schemaVersion: 1`, `syllabus: "2026"`, `reviewed: false`.
2. Jalankan `scripts/check_static_pack.py` (cek panjang, konjungsi, kata rawan, kembar trigram seluruh bank).
3. Jalankan `scripts/verify_source_quotes.py` untuk semua soal TWK faktual.
4. **Uji Tanpa Stem** (subagent hanya melihat 5 opsi acak tanpa stem).
5. **Kerjakan Buta**:
   - TWK: 2 subagent berkonteks bersih menjawab tanpa kunci + 1 subagent pembantah membela opsi lain. Beda = buang/tulis ulang.
   - TKP: 2 subagent mengurutkan 5 opsi tanpa melihat skor. Lolos bila peringkat **5 dan 1 identik** dan **Spearman ≥ 0,80**.
6. Jalankan `./gradlew.bat checkBank` & `testDebugUnitTest`.
7. Jika ditolak > 40%, berhenti sejenak dan perbaiki panduan ini dulu.
8. Perbarui `content/STATE.json`, lalu commit kecil per batch.
