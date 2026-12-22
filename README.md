# SKD Master — Aplikasi Belajar & Simulasi SKD CPNS 2026 (Offline)

**SKD Master** (`id.projectLatihan.skdmaster`) adalah aplikasi Android offline penuh (tanpa izin internet, iklan, maupun pelacakan) untuk belajar materi, berlatih soal dinamis, dan simulasi CAT SKD CPNS 2026.

## Aturan SKD 2026 yang Digunakan
Acuan: **KepmenPANRB Nomor 674 Tahun 2026**.
- **TWK**: 30 soal (benar +5, salah/kosong 0, maksimal 150) — 5 submateri resmi.
- **TIU**: 35 soal (benar +5, salah/kosong 0, maksimal 175) — 10 submateri resmi (Verbal, Numerik, Figural; **tanpa** analogi kata & ketidaksamaan gambar).
- **TKP**: 45 soal (skor 1–5 per opsi, kosong 0, maksimal 225) — 6 submateri resmi.
- **Total**: 110 soal, maksimal 550, durasi 100 menit (130 menit untuk disabilitas sensorik netra).
- **Profil ambang batas**: `UMUM`, `CUMLAUDE_DIASPORA`, dan `DISABILITAS_PAPUA` (status ditampilkan sebagai *"Memenuhi ambang batas"*, bukan *"Lulus CPNS"*).
- **Catatan kuota per submateri**: Kuota pembagian jumlah soal per submateri disimpan di `app/src/main/assets/config/skd_config.json` sebagai asumsi simulasi (tidak diatur resmi).

## Fitur Utama
1. **Beranda**: Hitung mundur ujian, target harian, streak belajar, kartu **Lanjutkan**, ringkasan benar/salah/TKP/waktu rata-rata, hasil Live Test terakhir, dan 3 submateri terlemah.
2. **Belajar**: 21 materi mendalam mencakup seluruh submateri resmi SKD 2026 (penjelasan, contoh langkah demi langkah, jebakan umum, contoh dinamis bergilir lewat tombol *Contoh lain*, mini-kuis, bookmark, ukuran huruf, dan progres).
3. **Latihan (Topik | Paket)**: Pemilihan soal adaptif (tumpukan kartu anti-ulang, memori variasi 10 sesi, pengulangan berjarak 1/3/7 hari untuk soal salah), mode buku soal per paket, timer opsional, dan *Ulangi yang Salah*.
4. **Live Test CAT**: Timer tahan rotasi & tutup paksa, resume otomatis, auto-submit saat waktu habis, grid nomor soal, ragu-ragu, opsi figural berbasis Canvas, hasil + ulasan snapshot tetap, serta *Laporkan soal salah* (per variasi untuk generator/template).
5. **Statistik & Riwayat**: Rekap TWK/TIU & distribusi skor TKP (5 / 3–4 / 1–2 / kosong), waktu rata-rata per soal, nilai Terbaik/Rata-rata/Terakhir + total poin, 3 submateri terlemah, grafik tren Live Test dengan garis ambang batas, dan riwayat yang bisa diketuk.
6. **Bank Soal & "Buat Soal dengan AI" Offline**: Impor berkas JSON via Storage Access Framework (SAF), validasi + linter otomatis, pembuat prompt AI siap salin + tempel hasil JSON (ID berawalan `ai-`, `reviewed: false`, tidak masuk Live Test sebelum menekan **"Sudah kucek"**).
7. **Pengaturan & Backup/Restore**: Tema (Sistem/Terang/Gelap), ukuran huruf, profil ambang bawaan, target harian, tanggal ujian, filter soal ditinjau, cadangkan/pulihkan progres ke berkas JSON, serta reset progres dengan konfirmasi ganda 2 langkah.

## Cara Build & Menjalankan Tes (Windows PowerShell)
Pastikan Android Studio (dengan JBR) sudah terpasang:
```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat assembleDebug testDebugUnitTest lintDebug
```
Berkas APK debug hasil build berada di:
`app\build\outputs\apk\debug\app-debug.apk` (`minSdk 30` / Android 11 ke atas).

## Cara Menambah Soal Tanpa Mengubah Kode
1. **Lewat fitur "Buat Soal dengan AI" (paling mudah)**:
   - Buka **Pengaturan → Kelola Bank Soal & Impor → tab Buat AI**.
   - Pilih submateri non-figural dan jumlah soal, lalu tekan **Salin Prompt**.
   - Tempel prompt ke AI mana pun, salin hasil JSON-nya, lalu tempel balik ke aplikasi dan tekan **Validasi & Impor Soal AI**.
   - Baca kunci & pembahasannya di daftar bawah, lalu tekan **"Sudah kucek"** agar soal boleh masuk ke Live Test.
2. **Lewat impor berkas JSON (SAF)**:
   - Buka **Pengaturan → Kelola Bank Soal & Impor → Impor Paket JSON dari Penyimpanan**.
   - Format berkas JSON mengikuti skema `PackFileJson` (`schemaVersion: 1`, `syllabus: "2026"`, `packId`, `title`, `version`, `questions: [...]`).
   - Validator akan otomatis memeriksa kelengkapan opsi, aturan skor (TWK/TIU tepat satu skor 5; TKP tepat satu tiap skor 1–5), placeholder, dan keamanan gambar (gambar pada pack impor eksternal harus berupa data base64 di dalam JSON).

## Batasan Aplikasi & Di Luar Lingkup
- Seluruh soal baru dan 21 materi belajar ditandai `reviewed: false` sebagai bahan belajar awal yang dapat ditinjau mandiri.
- Fitur pengingat notifikasi, ikon kustom khusus, dan penandatanganan APK release (`keystore`) berada di luar lingkup rilis saat ini.
- Aplikasi belum diuji langsung di HP fisik/emulator melalui `adb` selama proses pengembangan; panduan uji manual tersedia di `docs/UJI_MANUAL.md`.
