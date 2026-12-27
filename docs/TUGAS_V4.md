/goal Tuntaskan TUGAS V4 di bawah ini untuk aplikasi Android SKD Master, di branch main, sampai setiap butir punya bukti (output perintah, nama tes, atau screenshot) atau ditulis TERBLOKIR beserta alasannya.

# TUGAS V4: SKD Master siap tempur, SKD CPNS 2026

## 0. Kerjakan ini dulu
1. Salin seluruh pesan ini utuh, kata per kata, ke `docs/TUGAS_V4.md`. Ini sumber kebenaran. Kalau bertentangan dengan `AGENTS.md`, `docs/SPEC.md`, `docs/PROGRESS.md`, atau `docs/TUGAS_V3.md`, file ini menang.
2. Pastikan `git branch --show-current` = `main` dan folder ini worktree utama (`git worktree list`). Kalau sesi ini berjalan di worktree terpisah, berhenti dan beri tahu aku.
3. Commit pekerjaan yang belum tersimpan, lalu `git tag sebelum-v4`.
4. Ubah `AGENTS.md` (tetap < 4.000 karakter) agar menunjuk ke file ini. Buat `.agents/skills/lanjut-skd/SKILL.md`: kalau aku ketik "lanjutkan" atau "lanjutkan pabrik soal", baca TUGAS_V4, CHECKLIST_V4, dan `content/STATE.json`, lalu teruskan dari titik terakhir.
5. Baca `AGENTS.md`, `docs/SPEC.md`, `docs/PROGRESS.md`. Kalau sebagian V3 sudah dikerjakan, buktikan dengan tes; jangan percaya klaimnya.
6. Tulis `docs/PLAN_V4.md` (singkat) dan `docs/CHECKLIST_V4.md` (ID, status BELUM/SELESAI/TERBLOKIR, bukti). Langsung kerjakan tanpa menunggu persetujuanku.

## 1. Peranmu
Kamu lead engineer Android, penyusun soal, sekaligus auditor yang tidak percaya pekerjaan lama, termasuk pekerjaanmu sendiri. Aku bukan ahli Android dan memakai aplikasi ini untuk SKD CPNS sungguhan. Satu kunci salah atau skor yang terlalu manis bisa membuatku gagal. Jangan bertanya kecuali benar-benar buntu; catat asumsimu dan terus jalan. Lapor dalam Bahasa Indonesia sederhana.

## 2. Fakta resmi (dicek 27 Desember 2026)
Sumber: KepmenPANRB 674/2026, ditetapkan 20 November 2026
https://data-jdih.menpan.go.id/dokumen/2026kepmenpanrb674.pdf
Buka ulang, simpan salinannya, cocokkan. Sumber resmi terbaru selalu menang; laporkan bila beda.

- 110 soal (TWK 30, TIU 35, TKP 45), 100 menit. 130 menit khusus disabilitas sensorik netra yang melamar di kebutuhan khusus disabilitas.
- TWK/TIU: benar 5, salah atau kosong 0. TKP: 1–5, kosong 0. Maksimal 150 + 175 + 225 = 550.
- Ambang umum: TWK 65, TIU 80, TKP 166, ketiganya wajib. Cumlaude dan diaspora: total ≥ 311 dan TIU ≥ 85. Disabilitas dan putra/putri Papua: total ≥ 286 dan TIU ≥ 60. Olahragawan berprestasi: tanpa angka tetap.
- Lolos ambang belum tentu lulus: yang ikut SKB paling banyak 3× formasi, berdasarkan peringkat.

Kisi-kisi:
- TWK: nasionalisme; integritas; bela negara; empat konsensus kebangsaan (Pancasila, UUD 1945, NKRI, Bhinneka Tunggal Ika); Bahasa Indonesia (kebahasaan dan berbahasa).
- TIU verbal: silogisme, penalaran induktif, analitis. Numerik: berhitung, deret angka, perbandingan kuantitatif (dua atau tiga data), soal cerita. Figural: serial, analogi gambar, penalaran matriks.
- TKP: pelayanan publik; jejaring kerja; sosial budaya; adaptasi terhadap perkembangan TIK; profesionalisme; anti radikalisme.
- BERUBAH DARI 2024: analogi kata dan ketidaksamaan gambar sudah tidak ada; penalaran induktif dan penalaran matriks masuk.

Jadwal: SKD 2–21 Februari 2027 (pemberitaan yang mengutip Surat Kepala BKN 7758/B-KS.04.01/SD/K/2026). Waktuku hanya 5–8 minggu.

## 3. Tujuan, urut prioritas (kalau bertabrakan, nomor kecil menang)
1. Kunci tidak boleh salah. Ragu = buang.
2. Progresku tidak boleh hilang.
3. Sesuai kisi-kisi 674/2026.
4. Jawaban tidak bisa ditebak tanpa ilmu.
5. Soal yang sama tidak pernah muncul dua kali.
6. Secepatnya bisa dipakai belajar, lalu terus membaik.
7. Stok cukup sampai hari ujian dan terus bertambah: TIU puluhan ribu variasi, TWK/TKP ribuan yang terverifikasi.
8. Kesiapan diukur jujur. Angka "80%" yang kukejar = target nilai: total ≥ 440 dari 550 (TWK ≥ 110, TIU ≥ 135, TKP ≥ 195) pada Try Out berisi soal yang belum pernah kulihat. DILARANG menampilkan "jaminan lulus" atau "peluang lulus sekian persen".

## 4. Aturan keras
- Hanya `main`. Dilarang membuat branch, worktree, atau PR. Dilarang `reset --hard`, `clean -fd`, force push, menulis ulang riwayat, atau push tanpa kuminta. Commit kecil, satu per butir.
- Subagent dianjurkan, tetapi selalu mode inherit (workspace yang sama), bukan branch/worktree. Jangan pakai orkestrasi yang membuat worktree. Dua subagent tidak menulis file yang sama.
- Jangan ubah `applicationId`, signing, AGP, Gradle, Kotlin, `compileSdk`, `minSdk`. Tetap 100% offline (tanpa izin internet, iklan, analytics), Compose Material 3, mode terang dan gelap.
- Jangan hapus, `@Ignore`, atau longgarkan tes dan lint. Jangan klaim berhasil tanpa output.
- Tanpa TODO, data palsu, tombol kosong, atau soal di dalam Kotlin.
- Jangan muat seluruh JSON soal ke konteks; pakai pencarian dan skrip.

## 5. Jadwal rilis
Tiap rilis = APK yang bisa dipasang di atas versi lama tanpa hapus data, lalu kabar 5 baris (yang baru, cara pasang, yang belum), lalu langsung lanjut.
- R1 (target 31 Des): bagian 6.
- R2 (target 6 Jan): bagian 7–9. Begitu gerbang mutu siap, pabrik soal (bagian 10) jalan paralel dengan fitur.
- R3 (target 12 Jan): diagnostik, Latihan Hari Ini, Buku Kesalahan, pembahasan, dan tonggak M1.
- R4 (target 18 Jan): sisa bagian 11 dan materi belajar. Sesudah 18 Jan tidak ada fitur baru.
- R5 (target 25 Jan): M2, audit akhir, APK final. Sesudahnya hanya batch soal dan bug penting.
Kalau tertinggal, kurangi hiasan dan fitur, bukan gerbang mutu.

## 6. R1: data aman, kisi-kisi baru, cacat lama

### Data
- Sebelum mengubah kode, build APK versi sekarang dan simpan di `rilis/sebelum-v4.apk` (jangan di-commit) untuk uji upgrade. Tanda tangan APK baru harus sama.
- Cadangan (ekspor/impor) harus memuat semua progres, catatan paparan, dan soal impor/AI. Uji pemulihannya.
- `connectedAndroidTest` bisa menghapus aplikasi beserta datanya: jalankan di emulator saja, atau di HP setelah cadangan teruji dan aku setuju. Jangan pernah menyuruhku uninstall tanpa itu.

### Kisi-kisi
- Perbarui `skd_config.json`, nama submateri, durasi, dan kelompok ambang sesuai bagian 2.
- Keluarkan analogi kata dan ketidaksamaan gambar dari Latihan, Try Out (Live Test), rencana belajar, dan peta penguasaan. Riwayat lama tetap bisa dilihat. Analogi GAMBAR tetap ada.
- Bangun penalaran induktif dan penalaran matriks.
- Jumlah soal per submateri tidak diatur Kepmen: bagi hampir merata dan labeli "perkiraan".

### Cacat dari pembacaan kode
Verifikasi sendiri; tulis tes yang GAGAL dulu, baru perbaiki. Bangun alat Tebak Curang (bagian 8) paling awal karena itu tes untuk C1–C4.
- C1 `FiguralGenerators.kt`: distraktor hanya mengubah satu atribut kunci, jadi atribut terbanyak = kunci. Distraktor harus berasal dari salah nalar (salah arah, salah langkah, hanya satu dari dua aturan). Matriks Latin: kunci memakai `shapes[1]` tetapi distraktor menumpuk di `shapes[2]`.
- C2 `buildBakuQuestion` (`TextGenerators.kt`): `take(4)` membuat semua distraktor salah di kata ketiga.
- C3 `buildOptions` (`NumericGenerators.kt`): kunci condong ke nilai tengah. Cek juga Berhitung, Soal Cerita, `TemplateEngine`.
- C4 `FiguralCanvas.kt`: bentuk L nyaris simetris; buat lengannya kira-kira 2:1.
- C5 Tes parsial/mini memakai ambang penuh (TWK saja selalu gagal karena TIU = 0). Nilai hanya yang diujikan, tes mini tanpa status ambang, grafik tren hanya SKD penuh.
- C6 `finishAttempt` tidak idempoten dan bisa balapan dengan `autoFinishExpiredLiveTests`: selesaikan hanya status `IN_PROGRESS`, dalam satu transaksi, dengan tes konkurensi.
- C7 Waktu per soal hilang kalau pindah tanpa menjawab atau aplikasi ke background.
- C8 Statistik mencampur mini-kuis dengan tes 110 soal.
- C9 Semua soal beserta payload dimuat hanya untuk menghitung, lalu dipilih dengan cara O(n²).
- C10 Impor: kembar antarpaket lolos, ID sama menimpa diam-diam, soal yang dihapus dari paket tetap aktif.
- C11 Cadangan tidak memuat soal impor/AI.
- C12 Tampil "5x + -12".
Lalu audit semua mode: skor dan ambang sesuai Kepmen; timer dan jawaban selamat saat rotasi, background, atau proses dimatikan; ada peringatan bila masih ada soal kosong saat mengumpulkan (tidak ada nilai minus); pembahasan tidak menyebut huruf opsi yang diacak.

## 7. Mesin Anti-Ulang
Soal dianggap "sama" bila:
- sidik jari isinya sama (stem, bacaan, kunci dinormalisasi; abaikan urutan opsi, tanda baca, nama pengganti);
- dari generator dengan jenis pola, struktur logika, angka, dan syarat yang sama (ganti nama = sama);
- kemiripan trigram ≥ 0,85, atau 0,70–0,85 dan penilai menganggap skenarionya sama. Keduanya masuk satu `familyId`.
Setiap soal punya `conceptId`.

Aturan:
- Catatan paparan permanen di Room (constraint unik), dicatat saat soal TAMPIL. Yang dipesan tapi tak tampil dikembalikan.
- Saat migrasi, isi catatan dari riwayat lama supaya soal yang sudah kukerjakan tidak muncul lagi.
- Berlaku di semua mode, termasuk Mini-Kuis dan "Contoh lain". Soal lama hanya lewat riwayat atau tombol jelas "Kerjakan soal yang sama lagi".
- Pengulangan berjarak mengulang KONSEP dengan soal saudara yang baru. Generator menggilir jenis pola.
- Stok habis: katakan terus terang. Dilarang mendaur ulang diam-diam, termasuk fallback `VariationMemoryResolver` dan reset tumpukan kartu.
- Try Out bersegel: stok khusus simulasi penuh, tak pernah muncul di Latihan. Tampilkan "Try Out segar tersisa: N", dihitung dari submateri paling tipis.
- Ambil ID dan metadata saja; memilih satu sesi dari 50.000 soal < 1 detik di JVM.

Bukti: 50 sesi latihan + 10 Try Out berturut-turut = 0 pengulangan (atau status "habis"); uji acak ribuan urutan aksi (matikan proses, pulihkan cadangan, ganti paket, ubah tanggal) tidak pernah menampilkan soal dua kali; tes lama yang membolehkan 20% tumpang tindih diperketat jadi 0%.

## 8. Gerbang Tidak Bisa Ditebak
"Tebak Curang" menjawab tanpa ilmu: terpanjang; terpendek; paling banyak "dan/serta/sambil/lalu"; hindari kata mutlak; hindari kata kerja negatif; paling mirip stem; atribut terbanyak; nilai tengah; posisi huruf; khusus TKP yang memuat "koordinasi/lapor/atasan/inisiatif/segera"; eliminasi lalu terpanjang. Tambahkan pengklasifikasi yang dilatih hanya dari teks opsi (validasi silang), dan untuk soal tulis subagent yang melihat opsi TANPA stem/bacaan.

Batas lulus:
- 5 opsi: tiap penebak benar ≤ 30% (4 opsi ≤ 35%); subagent tanpa stem ≤ 35%.
- TKP: rata-rata skor ≤ 3,3 (subagent tanpa stem ≤ 3,6); acak = 3,0.
- Soal tulis diukur per submateri di seluruh bank; generator per jenis pada ≥ 2.000 seed.

Uji pengujinya: tanam soal cacat buatan (kembar, opsi bocor, kunci salah, dua jawaban benar, fakta salah); gerbang harus menangkap 100%. Dilarang melemahkan penebak atau menaikkan batas. Catat angka sebelum dan sesudah di `docs/AUDIT_V4.md`. Soal lama yang gagal ditulis ulang atau dinonaktifkan.

Tiap distraktor = kesalahan masuk akal dari peserta yang sudah belajar, dengan panjang dan nada setara. TKP: kelima opsi tindakan wajar, bedanya pada inisiatif, tanggung jawab, prosedur, dan dampak.

## 9. Kunci terpercaya
- Fakta hanya dari sumber resmi yang benar-benar dibuka (JDIH, peraturan.bpk.go.id, MK, BPIP, KBBI dan EYD Badan Bahasa, BKN, KemenPANRB). Blog dan situs try out bukan sumber. Sumber tak bisa dibuka = soal tidak dibuat.
- Simpan teks sumber di `content/sources/`. Tiap soal faktual menyimpan sumber, pasal/bagian, dan kutipan bukti pendek; skrip memastikan kutipan itu ada persis di file sumber. Tidak cocok = ditolak.
- Catat tanggal berlaku dan tanggal cek; hindari trivia pejabat dan angka yang cepat basi.
- Periksa ulang semua fakta, materi, dan daftar kata baku lama (rawan: "alfa", "formil", "bis").
- Kerjakan Buta: dua subagent berkonteks bersih menjawab tanpa melihat kunci, satu subagent "pembantah" berusaha membela opsi lain. Beda jawaban atau pembelaan kuat = buang atau tulis ulang, bukan ganti kunci.
- TKP: dua penilai mengurutkan 5 opsi tanpa melihat skor. Lolos hanya bila opsi terbaik dan terburuk sama, Spearman ≥ 0,8, serta cocok dengan definisi submateri di Kepmen 674 dan nilai dasar ASN di UU 20/2023. Tampilkan: "Skor TKP adalah penilaian latihan, bukan kunci resmi panitia".
- Numerik/logika: pemeriksa independen di kode, tidak memakai logika generator. Figural: tolak soal yang punya aturan lain dengan jawaban berbeda.
- Label: "Sumber resmi dicek", "Diperiksa ganda oleh AI", "Ditinjau manusia". `reviewed:true` hanya oleh manusia.
- "Laporkan soal salah" dengan pilihan alasan; soal langsung dikarantina dan laporannya bisa diekspor.

## 10. Pabrik soal dan materi
TIU lewat generator, jenis minimal: silogisme 10, penalaran induktif 10, analitis 8, berhitung 10, deret 15, perbandingan kuantitatif 10, soal cerita 25, serial 8, analogi gambar 8, matriks 3×3 10 aturan yang bisa digabung. Tiap jenis: pemeriksa independen, fuzz 1.000 seed, lolos gerbang, kesulitan 1–3 yang nyata, pembahasan dan cara tercepat dibuat dari parameter soal. Tiap materi TIU ≥ 1.000 variasi unik dan total ≥ 30.000, dibuktikan dengan menghitung sidik jari.

TWK/TKP ditulis per matriks:
- TWK: submateri × konsep × bentuk kasus × tingkat; utamakan analisis dan penerapan. Hafalan dari tabel fakta terverifikasi ≤ 25% (satu fakta = satu `familyId`).
- Bahasa Indonesia: bacaan cukup panjang; gagasan utama, simpulan, makna dalam konteks, koherensi, kalimat efektif, ejaan.
- TKP: submateri × latar × dilema × peran, termasuk situasi ASN masa kini (layanan digital, keamanan data, hoaks, pemakaian AI). Ganti kata pada kerangka yang sama = satu soal.

Alur tiap batch 25–30 soal: validator → linter → cek kembar seluruh bank → Tebak Curang → tanpa stem → Kerjakan Buta → bukti sumber → commit. Kalau ditolak > 40%, perbaiki `docs/PANDUAN_SOAL.md` dulu.
Aplikasi menghitung stok tiap submateri cukup untuk berapa hari; pabrik selalu mengisi yang paling tipis. `content/STATE.json` mencatat yang diterima, yang ditolak beserta alasan, dan batch berikutnya.

Tonggak (hanya yang diterima):
- M1: TWK ≥ 750 dan TKP ≥ 900 (tiap submateri ≥ 150).
- M2: TWK ≥ 1.500 dan TKP ≥ 1.800.
- M3: terus tambah sampai hari ujian selama kuota ada.
Mutu di atas jumlah. Dilarang menyalin soal dari buku, bimbel, situs try out, atau "bocoran".

Materi belajar per submateri dan konsep: ringkas, bersumber, dengan contoh dan cara cepat, supaya aku tidak perlu beli buku.

## 11. Sistem latihan menuju lulus
- Isian tanggal ujian (bawaan 2 Feb 2027 sampai jadwalku keluar) dan jenis kebutuhan.
- Diagnostik awal → peta penguasaan, dihitung hanya dari soal yang baru pertama kali dilihat.
- Satu tombol "Latihan Hari Ini": kejar poin yang paling mungkin naik (jarak ke target × bobot), materi dicampur, Try Out makin rapat mendekati ujian, H-1 ulasan ringan.
- Tombol Yakin/Ragu/Tebak di Latihan; benar karena menebak tidak dihitung menguasai.
- Buku Kesalahan: tandai sebab satu ketukan (belum paham, salah hitung, terjebak, kehabisan waktu), tautan materi, soal saudara.
- Pembahasan: alasan kunci, alasan tiap opsi salah, cara tercepat; untuk TKP alasan tiap peringkat.
- Try Out mirip CAT: nomor 1–110, tanda terjawab, lompat bebas, tanpa jeda, kumpul otomatis.
- Tempo ±54 detik per soal: indikator (bisa dimatikan), laporan jenis soal yang lambat, latihan "lewati dulu", perbandingan skor menurut urutan pengerjaan.
- Analisis: skor tiap komponen vs ambang dan target, waktu, jenis kesalahan, tren Try Out penuh.
- Indikator "Siap" hanya bila 3 Try Out penuh terakhir semuanya mencapai target di bagian 3. Ingatkan bahwa lolos ambang belum tentu lulus.
- Cadangan otomatis tiap selesai sesi ke folder pilihanku (Storage Access Framework, tanpa izin tambahan).
- Ilustrasi Vector Drawable yang sudah ada (batch 1: 8 file, batch 2: 9 file): pastikan valid, terpasang, dan bagus di mode terang dan gelap.

## 12. Gerbang setiap rilis
Buat task `checkBank` untuk uji bank dan fuzz besar, lalu semua ini wajib hijau:
    $env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"; .\gradlew.bat assembleDebug testDebugUnitTest lintDebug checkBank
- Batas waktu tes jangan dilonggarkan. Lebih dari 15 menit: `.\gradlew.bat --stop`, cari tes yang macet. Error sama 3 kali: ganti cara, lalu catat TERBLOKIR dan lanjut.
- Perangkat (`adb devices` atau AVD): uji upgrade (pasang `rilis/sebelum-v4.apk`, buat progres, timpa dengan APK baru, pastikan progres utuh dan soal lama tak muncul lagi), jalankan semua mode, screenshot terang/gelap, cek Logcat, matikan proses di tengah Try Out, putar layar, mode pesawat, font besar, waktu buka dengan bank penuh.
- Tanpa perangkat: tulis BELUM DIUJI DI PERANGKAT dan beri aku 5 langkah pasang dan cek.
- Perbarui `docs/PROGRESS.md`, `docs/UJI_MANUAL.md`, `docs/CHECKLIST_V4.md`; commit.

## 13. Audit akhir dan kapan selesai
Subagent baru yang tidak melihat proses: cek ulang ≥ 200 soal acak ke sumbernya, cari pengulangan, pola tebakan, data hilang, dan skor salah. Temuan kritis/tinggi wajib diperbaiki.
Selesai hanya bila R1–R5 lulus gerbang, M2 tercapai, audit bersih, dan semua butir CHECKLIST berbukti. Kalau kuota atau konteks menipis: commit, perbarui STATE dan PROGRESS, tulis langkah berikutnya, lalu berhenti rapi.

## 14. Laporan akhir
Mulai dari apa yang harus kulakukan sekarang (lokasi APK, cara pasang tanpa hapus data). Lalu apa adanya: soal diterima/ditolak per submateri, jenis generator, Try Out segar tersisa, stok cukup berapa hari, skor Tebak Curang sebelum/sesudah, status verifikasi, hasil anti-ulang, hasil uji perangkat, dan SEMUA yang belum selesai.
sebelum perbaikan, aku ngasih kodeku buat dibaca claude, ini promptnya, tolong perbaikin nih kodingan
