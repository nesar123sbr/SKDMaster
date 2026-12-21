# SKD MASTER V2: tuntaskan Live Test, soal tidak membosankan, statistik lengkap

## Konteks
Proyek Android ini sudah ada. Fase 0-8 selesai, Fase 9 (Live Test) terpotong. Jangan buat proyek baru.
Baca AGENTS.md, docs/SPEC.md, docs/PROGRESS.md. Aturan lama tetap berlaku (tanpa izin internet, tanpa
mengarang fakta, tanpa menghapus/melonggarkan tes, versi toolchain tetap). Jika bertentangan, file ini menang.
Pertama, simpan salinan tugas ini ke docs/TUGAS_V2.md dan arahkan AGENTS.md ke sana.
Kerjakan Tahap 0-5 berurutan tanpa menunggu persetujuan. Tiap tahap: assembleDebug testDebugUnitTest
lintDebug hijau, update PROGRESS.md, commit. Jika sesi terputus, lanjut dari PROGRESS.md.

## Aturan anti-macet (wajib)
- Di app/build.gradle.kts tambahkan:
  tasks.withType<Test>().configureEach {
      timeout.set(java.time.Duration.ofMinutes(10))
      testLogging { events("started", "passed", "failed") }
  }
- Perintah yang berjalan >15 menit dihentikan (gradlew --stop). Cari tes yang STARTED tanpa PASSED,
  jalankan sendiri dengan --tests, lalu perbaiki.
- Error sama gagal 3 kali: coba 1 cara lain, lalu catat TERBLOKIR dan lanjut.

## Tahap 0: tes yang menggantung (kerjakan paling dulu)
- Cek git status. Pekerjaan Fase 9 mungkin belum di-commit: jangan dibuang, commit dulu sebagai "wip fase 9".
- Dugaan penyebab, verifikasi dulu: LiveTestSessionViewModel memakai while(true)+delay(1000) yang hanya
  berhenti saat clock mencapai endsAtEpochMs. Di tes liveTestPersistsAnswerFlag..., jam palsu beku dan
  viewModelScope tidak dibatalkan, sehingga runTest menjalankan scheduler tanpa akhir.
- Perbaiki: jam palsu = waktu awal + testScheduler.currentTime, dan batalkan viewModelScope semua
  ViewModel di blok finally. Periksa juga tes ViewModel lain. Jangan kurangi assertion.

## Tahap 1: tuntaskan Live Test (Fase 9 di SPEC)
- Pindah ke layar Hasil harus tepat sekali. Sekarang event bisa terkirim dua kali (dari submitExam dan
  dari status COMPLETED). Jadikan state di UiState dan buat tesnya.
- Lengkapi semua butir Fase 9: timer, resume, auto-submit, grid, ragu-ragu, hasil, review.

## Tahap 2: Statistik (StatsScreen masih kosong)
- TWK dan TIU: total dikerjakan, benar, salah, kosong, akurasi.
- TKP: jumlah jawaban skor 5, 3-4, 1-2, dan kosong (TKP tidak punya benar/salah).
- Nilai: TWK, TIU, TKP, total per sesi; terbaik, rata-rata, terakhir, dan jumlah semua poin.
- Per submateri, 3 terlemah, grafik tren Live Test dengan garis ambang (Canvas), riwayat yang bisa
  diketuk menuju layar Hasil. Beranda menampilkan ringkasan benar/salah dan Live Test terakhir.
- Aturan hitung: sesi selesai dihitung penuh; di Latihan Topik, soal yang sudah diperiksa ikut dihitung
  walau sesi ditinggal; sesi belum selesai tidak masuk daftar nilai.
- Agregasi lewat query (tambah kolom category, subCategory, maxScore di attempt_items, migrasi Room
  beserta pengisian data lama). Tes dengan angka yang dihitung manual.

## Tahap 3: mesin soal "semi-AI", offline
1. Ingatan soal. Soal tulis tangan: sistem tumpukan kartu, tidak muncul lagi sebelum soal lain yang cocok
   di submateri itu sudah muncul. Soal generator/template: simpan sidik jari (stem, bacaan, gambar, jawaban
   benar; tanpa urutan opsi) dan hindari yang muncul di 10 sesi terakhir. Jika semua tertolak, ambil yang
   paling lama tidak muncul.
2. Tingkat kesulitan harus nyata. Sekarang difficulty cuma label: pakai untuk rentang angka, jumlah
   langkah, dan jumlah syarat.
3. Jawaban tidak boleh tertebak dari pola. Di QuantCompareGenerator, varian x<0 selalu "P > Q" dan
   x² vs kx selalu "tidak dapat ditentukan". Variasikan domain dan bentuknya, perbarui pemeriksanya.
4. Angka harus benar-benar berubah. tiu-cerita-tpl-kerjasama-01 hanya punya pasangan 3&6, 4&12, 6&12.
   Audit semua template/generator.
5. Tambah jenis soal cerita: saling susul, campuran, untung-rugi, bunga tunggal, rata-rata gabungan,
   peluang, himpunan, pipa/kran. Soal analitis: susun syarat acak lalu saring dengan brute force.
6. Semua jawaban tetap dibuktikan pemeriksa independen. Tambah tes: tiap generator/template numerik
   menghasilkan >=50 variasi angka unik dari 500 seed (nama orang diabaikan).

## Tahap 4: perbanyak bank soal
- TKP: minimal 24 skenario per submateri, situasinya benar-benar berbeda (bukan ganti kata). Skor 1-5
  ditulis per opsi, semua opsi masuk akal, panjangnya mirip.
- TWK: minimal 30 butir berbeda per submateri (soal tulis tangan + baris fakta).
- Bahasa Indonesia: >=80 pasangan kata baku, >=30 kalimat efektif, >=15 soal bacaan.
- Fakta, pasal, tanggal: verified:true hanya jika kamu membuka sumber resminya dan mencatat URL di
  sourceNote. Selain itu verified:false. Soal baru diberi reviewed:false.
- Kerjakan per batch sekitar 20 soal, validasi, commit.
- Jangan impor ulang pack bawaan jika isinya tidak berubah (sekarang diimpor tiap app dibuka).
- Lulus jika: 3 Live Test penuh berturut-turut dari data asli, tiap dua tes berbagi maksimal 20% soal.
  Buktikan dengan unit test.

## Tahap 5: "Buat soal dengan AI" (tanpa izin internet)
- Di Bank Soal: pilih submateri dan jumlah, app menyusun teks prompt (templatenya di assets: format JSON,
  aturan validator, daftar singkat soal yang sudah ada) dengan tombol Salin.
- Pengguna menempelkannya di AI mana pun, lalu menempel balik JSON-nya. Lewatkan validator dan linter
  yang ada, tampilkan laporan, impor sebagai reviewed:false. Hanya soal STATIC non-figural.
- Soal ini tidak masuk Live Test sebelum pengguna membaca kunci dan menekan "Sudah kucek".

## Penutup
Audit ulang sebagai reviewer yang tidak percaya PROGRESS.md. Jika adb devices ada perangkat, install dan
cek Logcat; jika tidak, tulis BELUM DIUJI DI PERANGKAT. Laporkan dalam Bahasa Indonesia sederhana:
yang selesai, yang belum, jumlah soal per submateri, hasil tes keragaman, dan cara uji di HP.
Di luar lingkup: pengingat, backup/restore, ikon, APK release.

## TAMBAHAN (menang jika bertentangan dengan teks di atas)

Tahap 0
- Sesi lalu sudah mengganti ke runCurrent() dan tetap menggantung. viewModelScope wajib dibatalkan.
- Jalankan gradlew --stop dan matikan proses tes sisa sesi lalu (jangan Android Studio).
- Tinjau diff LiveTestSessionViewModel; kembalikan perubahan yang dibuat hanya demi meluluskan tes.
- Jangan tulis "lulus" sebelum perintah selesai. Sertakan baris BUILD SUCCESSFUL dan jumlah tes.

Tahap 1
- Opsi figural hanya menampilkan gambar. Deskripsinya cukup jadi contentDescription
  (cek layar Latihan dan Live Test).
- "Laporkan soal salah" pada generator/template hanya memblokir variasi itu (sidik jari + snapshot
  disimpan untuk diperiksa), bukan seluruh generatornya.
- Setelah tahap ini, bangun app-debug.apk, beri lokasi file dan cara pasangnya, lalu lanjut.

Tahap 2
- Tambahkan waktu rata-rata per soal.

Tahap 3
- Tumpukan kartu tidak berlaku untuk Paket, Ulangi yang Salah, dan filter Pernah Salah/Bookmark.
- Latihan memunculkan lagi soal yang salah setelah 1, 3, dan 7 hari (angka baru jika generator).

Tahap 4
- Perdalam 21 materi Belajar: penjelasan, contoh langkah demi langkah, jebakan umum.
  Aturan sumber fakta sama.
- "Contoh lain" bergilir ke soal lain di submateri yang sama.

Tahap 5
- App membuat sendiri ID soal dan packId (awalan ai-), abaikan ID dari AI. Paksa reviewed:false.
  Bersihkan pagar kode markdown dari teks yang ditempel.

Tahap 6 (baru)
- Backup dan restore progres ke file JSON.
- Pengaturan: tanggal ujian, target harian, profil ambang bawaan, ukuran huruf, tema,
  reset progres dengan konfirmasi ganda.
- Beranda: hitung mundur ujian, target harian, streak, tombol Lanjutkan.
- Di luar lingkup tinggal: pengingat, ikon, APK release.
