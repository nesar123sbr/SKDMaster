# Panduan Uji Manual di Perangkat — SKD Master

Status saat ini: **V4 FINAL (`rilis\skd-master-v4-final.apk`, `73.223.132` byte) DIUJI DI EMULATOR `Medium_Phone_API_37.0` (AVD Android 17)** — `connectedDebugAndroidTest` 3/3 PASS, `adb install -r` berhasil, `Try Out segar tersisa: 3` (225 soal bersegel terverifikasi), stok 34–38 hari (20 soal/hari), terang/gelap, font 1,3×, rotasi lanskap, dialog `"tidak ada pengurangan nilai (minus)"`, ketahanan process death (`force-stop`), Logcat **0 crash `skdmaster`**. *Catatan: `rilis\sebelum-v4.apk` tidak ada lokal dan SHA-256 keystore debug mesin ini (`ae1f71cf...`) berbeda dari mesin lama `C:\Users\nesar` (`bbf97ba4...`).* Perangkat HP fisik belum diuji.

Gunakan daftar berikut saat mencoba aplikasi di HP Android atau Emulator Android Studio:

## Persiapan
1. Buka proyek `SKDMaster` di Android Studio atau bangun APK debug dengan:
   ```powershell
   $env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
   .\gradlew.bat assembleDebug
   ```
2. Pasang APK dari `app\build\outputs\apk\debug\app-debug.apk` ke HP/Emulator (`minSdk 30` / Android 11 ke atas).
3. Aktifkan mode pesawat (tanpa internet) untuk memastikan aplikasi berjalan 100% offline.

## Daftar Uji Per Fase
*(Akan dilengkapi secara bertahap seiring setiap fase selesai.)*

### Fase 0 — Baseline Proyek
- [ ] Proyek bawaan berhasil di-build dan dipasang tanpa error.

### Fase 1 — Fondasi & Navigasi 5 Tab
- [ ] Aplikasi terbuka langsung ke tab **Beranda** tanpa crash dan tanpa izin internet.
- [ ] Ketuk kelima tab di bilah bawah: **Beranda**, **Belajar**, **Latihan**, **Live Test**, **Statistik**; pastikan perpindahan lancar dan state terjaga.
- [ ] Dari **Beranda**, ketuk tombol aksi cepat (Pelajari Materi, Latihan Soal, Simulasi Live Test) dan ikon **Pengaturan** di pojok kanan atas, lalu tekan tombol kembali.
- [ ] Putar layar (portrait ↔ landscape) pada tiap tab; pastikan tidak crash dan konten tetap rapi.
- [ ] Uji mode gelap (Dark Mode) di pengaturan sistem HP; pastikan kontras teks dan kartu jelas.

### Fase 2 — Irisan Tipis (Pack JSON → Room → Latihan 10 Soal → Pembahasan → Hasil)
- [ ] Buka tab **Latihan**; pastikan jumlah soal aktif dari `pack_dasar_skd_2026.json` tampil (54 soal: TWK 15, TIU 21, TKP 18) tanpa macet saat startup.
- [ ] Ketuk **Mulai Latihan 10 Soal**; kerjakan satu per satu, pilih opsi, ketuk **Periksa Jawaban**, dan pastikan pembahasan langsung muncul (untuk TKP, skor 1–5 setiap opsi muncul).
- [ ] Putar layar saat berada di tengah sesi latihan; pastikan posisi soal dan jawaban yang sudah diperiksa tidak hilang.
- [ ] Selesaikan sampai soal ke-10 dan ketuk **Lihat Hasil**; pastikan total skor, rincian TWK/TIU/TKP, rincian submateri, dan ulasan soal tampil sesuai snapshot jawaban.
- [ ] Coba filter ulasan (`Semua` / `Perlu Diperbaiki` / `Optimal`) dan tombol **Laporkan soal salah** pada salah satu soal; pastikan jumlah soal aktif berkurang 1.

### Fase 3 — Bank Soal, Impor SAF, Paging 3 & Laporan
- [ ] Buka **Pengaturan** → **Kelola Bank Soal & Impor**; pastikan `Paket Dasar SKD 2026` tampil di tab **Paket**.
- [ ] Pindah ke tab **Daftar Soal**; uji pencarian (misal ketik `SILOGISME` atau `tkp-pel`) dan filter kategori `TWK/TIU/TKP`, gulir daftar dengan mulus.
- [ ] Jika ada soal yang pernah dilaporkan salah, pastikan tombol **Aktifkan Lagi** dapat mengembalikannya ke bank soal aktif.
- [ ] Siapkan berkas JSON pack yang sengaja berisi 1 soal valid dan 1 soal rusak di penyimpanan HP, lalu tekan **Impor Paket JSON dari Penyimpanan** (SAF); pastikan aplikasi tidak crash, soal valid masuk, dan tab **Laporan** menampilkan ID soal rusak beserta alasannya.
- [ ] Uji menonaktifkan/mengaktifkan sakelar paket dan menghapus paket hasil impor.

### Fase 4 — Mesin Soal Numerik Dinamis
- [ ] Buka tab **Latihan** → **Latihan TIU (10 Soal)** sebanyak 2 kali berturut-turut; pastikan soal numerik dinamis (berhitung, deret angka, perbandingan kuantitatif, soal cerita berpapasan/diskon/kerja sama) memunculkan angka, nama, dan urutan opsi yang berbeda pada sesi kedua.
- [ ] Pastikan hasil latihan sebelumnya di layar hasil tidak berubah angka maupun opsinya (membaca snapshot).

### Fase 5 — Mesin Logika & Teks Dinamis
- [ ] Uji **Latihan TWK (10 Soal)**; pastikan muncul variasi soal fakta (langsung, dibalik, "yang BUKAN") dan soal Bahasa Indonesia (kata baku KBBI, peluluhan imbuhan meN-, kalimat efektif).
- [ ] Uji **Latihan TIU (10 Soal)**; pastikan soal silogisme, penalaran analitis (urutan/jadwal/kursi), dan penalaran induktif berubah nama/pola antar sesi dan pembahasannya konsisten.
- [ ] Uji **Latihan TKP (10 Soal)**; pastikan soal dengan variasi `slots` dan `stemVariants` menampilkan kalimat alami tanpa tanda kurung `{...}` yang tertinggal.

### Fase 6 — Figural Berbasis Canvas & Galeri Debug
- [ ] Buka **Pengaturan** → **Galeri Inspeksi Figural (Debug)**; pastikan contoh **Figural Serial** (4 gambar + `?`), **Figural Analogi** (`A : B = C : ?`), dan **Figural Matriks** (kisi 3×3 dengan `?`) tergambar tajam tanpa gambar bitmap eksternal.
- [ ] Ketuk ikon **Acak Seed Baru** berkali-kali; periksa dengan mata bahwa tidak ada 2 opsi yang tampak identik dan kunci bertanda `★` sesuai pola pembahasan.
- [ ] Uji tampilan Galeri Figural di **Mode Gelap (Dark Mode)** dan pastikan pola isian (kosong, arsir garis, titik-titik, penuh) tetap mudah dibedakan tanpa bergantung pada warna saja.
- [ ] Uji **Latihan TIU** dan pastikan soal figural tampil rapi saat mengerjakan maupun pada layar **Hasil & Pembahasan**.

### Fase 7 — Mode Belajar (Lesson Blocks, Contoh Dinamis & Mini-Kuis)
- [ ] Buka tab **Belajar**; pastikan tampil **21 materi** (5 TWK, 10 TIU, 6 TKP) beserta bilah progres belajar (`0 dari 21 materi selesai`).
- [ ] Uji kotak pencarian (misal ketik `Berpapasan` atau `Silogisme`) dan filter chip (`TWK`, `TIU`, `TKP`, `Bookmark`).
- [ ] Buka materi **Soal Cerita** dan **Figural Serial**; pastikan blok heading, paragraf, bullets, tabel, gambar Canvas (`figure`), callout (`RUMUS`/`TIPS`/`JEBAKAN`/`INGAT`), contoh dinamis, dan mini-kuis tampil lengkap.
- [ ] Ketuk **A+** dan **A-** di pojok kanan atas untuk mengubah ukuran huruf bacaan; ketuk ikon **Bookmark** dan pastikan muncul di filter Bookmark.
- [ ] Pada kartu contoh dinamis, ketuk **Lihat Jawaban** lalu **Contoh lain**; pastikan angka/gambar berubah otomatis.
- [ ] Ketuk **Mulai Mini-Kuis (3 Soal)** dan selesaikan sampai layar hasil; kembali ke materi dan ketuk **Tandai Materi Selesai**, lalu pastikan progres di tab Belajar naik menjadi `1 dari 21`.

### Fase 8 — Latihan Penuh (Topik | Paket, Selector & Ulangi yang Salah)
- [ ] Buka tab **Latihan**; uji segmen **Topik**: pilih kategori (mis. `TIU`), pilih submateri tertentu, ubah jumlah soal, tingkat kesulitan, sumber (`Semua`/`Belum Pernah`/`Pernah Salah`/`Bookmark`), dan timer opsional (`10 Menit`), lalu periksa angka **Soal cocok tersedia** yang tampil jujur tanpa penggandaan.
- [ ] Mulai latihan, uji tombol **Bookmark** di pojok kanan atas, dan selesaikan sampai layar **Hasil & Pembahasan**.
- [ ] Pada layar Hasil, jika ada soal salah/kurang optimal, ketuk **Ulangi yang Salah** dan pastikan sesi baru hanya berisi soal-soal tersebut dengan acakan baru.
- [ ] Pindah ke segmen **Paket**; kerjakan salah satu paket hingga akhir (tanpa umpan balik per soal, bisa bolak-balik **Sebelumnya/Berikutnya**, lalu **Kumpulkan Paket**). Pastikan status paket berubah menjadi `Sudah dikerjakan 1× • Skor terbaik: ...` dan tombol berubah menjadi **Ulangi (Acakan Baru)**.

### Fase 9 — Live Test CAT (Timer, Grid, Ragu-ragu, Resume, Auto-Submit & Ekspor)
- [ ] Buka tab **Live Test**; pilih **SKD Penuh (110)**, ubah profil ambang batas (`Umum` / `Cumlaude` / `Disabilitas-Papua`), uji sakelar durasi 130 menit, dan pastikan keterangan kuota simulasi + catatan "Memenuhi ambang batas" tampil jelas.
- [ ] Ketuk **Mulai Live Test CAT**; pastikan layar tetap menyala (`KEEP_SCREEN_ON`), timer berjalan mundur di atas, dan tidak ada umpan balik jawaban selama ujian.
- [ ] Jawab beberapa soal, tandai **Ragu-ragu**, buka **Grid Nomor** di pojok kanan atas, dan lompat ke nomor 65 (bagian TKP); pastikan warna status grid membedakan aktif, dijawab, ragu-ragu, dan belum dijawab.
- [ ] Putar layar (portrait ↔ landscape) dan coba tutup paksa aplikasi (force close), lalu buka lagi tab **Live Test**; pastikan kartu **Lanjutkan Live Test** muncul dengan sisa waktu sebenarnya dan posisi soal terakhir tetap terjaga.
- [ ] Uji tombol **Back** saat ujian (harus muncul dialog konfirmasi); uji **Kumpul** (dialog harus menampilkan jumlah terjawab, kosong, dan ragu-ragu).
- [ ] Pada layar **Hasil**, pastikan status ambang batas sesuai profil, waktu pengerjaan tampil, dan laporkan 1 soal statis serta 1 soal generator/template (pastikan label berubah menjadi *Variasi dilaporkan & diblokir* tanpa menonaktifkan seluruh generatornya), lalu ketuk **Ekspor Daftar Soal Dilaporkan (JSON)** dan pastikan file JSON berisi daftar ID statis & snapshot variasi.
- [ ] Pada soal **Figural** di **Latihan** maupun **Live Test**, pastikan opsi jawaban A–E hanya menampilkan gambar Canvas tanpa teks deskripsi di samping gambar (deskripsi tetap terbaca oleh TalkBack).

### V2 Tahap 2 — Statistik Lengkap & Ringkasan Beranda
- [ ] Kerjakan 1 Latihan Topik lalu tinggalkan di tengah jalan setelah memeriksa 2 soal; buka tab **Statistik** dan pastikan 2 soal yang sudah diperiksa masuk ke hitungan soal, tetapi sesi yang belum selesai tidak masuk daftar nilai maupun riwayat.
- [ ] Selesaikan minimal 1 simulasi **Live Test**; buka tab **Statistik** dan pastikan tampil: ringkasan TWK & TIU (benar/salah/kosong/akurasi/waktu rata-rata per soal), TKP (skor 5 / 3–4 / 1–2 / kosong / rata-rata / waktu rata-rata per soal), tabel nilai Terbaik/Rata-rata/Terakhir + Jumlah Semua Poin, **3 Submateri Terlemah**, **Grafik Tren Live Test** dengan garis ambang batas, rincian per submateri, dan **Riwayat**.
- [ ] Ketuk salah satu item pada **Riwayat Sesi Selesai** di Statistik serta kartu **Hasil Live Test Terakhir** di **Beranda**; pastikan langsung membuka layar Hasil & Pembahasan sesi tersebut.

### V2 Tahap 3 — Mesin Soal "Semi-AI", Keragaman & Memori Soal
- [ ] Jalankan **Latihan Topik TIU → Soal Cerita** dengan tingkat `Mudah (1)` lalu `Sulit (3)`; pastikan muncul beragam jenis soal baru (saling susul, campuran, untung-rugi, bunga tunggal, rata-rata gabungan, peluang, himpunan, pipa/kran) dengan angka berbeda dan tingkat kerumitan berbeda.
- [ ] Jalankan **Latihan Topik TIU → Perbandingan Kuantitatif**; pastikan soal dengan syarat `x < 0` maupun `x²` tidak lagi memiliki jawaban yang sama terus-menerus.
- [ ] Jalankan **Latihan Topik TKP** 2 sesi berturut-turut; pastikan soal tulis tangan tidak berulang sebelum semua soal lain pada submateri tersebut muncul, sedangkan pada mode **Paket** dan filter **Bookmark / Pernah Salah** semua soal yang sesuai tetap muncul.

### V2 Tahap 4 — Bank Soal Diperbanyak & 21 Materi Mendalam
- [ ] Tutup dan buka ulang aplikasi; pastikan startup cepat tanpa menumpuk laporan impor ulang untuk pack bawaan yang tidak berubah.
- [ ] Buka tab **Belajar**, pilih beberapa materi (mis. Nasionalisme, Soal Cerita, Pelayanan Publik); pastikan tampil **Contoh Langkah demi Langkah** dan kotak **JEBAKAN**, lalu ketuk **Contoh lain** berkali-kali untuk memastikan contoh bergilir ke soal-soal berbeda dalam submateri yang sama.
- [ ] Jalankan **Live Test Penuh (110 soal)** beberapa kali; pastikan ragam skenario TKP, bacaan Bahasa Indonesia, dan soal TWK sangat beragam.

### V2 Tahap 5 — "Buat Soal dengan AI" Offline
- [ ] Buka **Pengaturan** → **Kelola Bank Soal & Impor** → tab **Buat AI**.
- [ ] Pilih submateri non-figural (mis. `PELAYANAN_PUBLIK`) dan jumlah `5 soal`; ketuk **Salin Prompt** lalu tempel di aplikasi AI eksternal mana pun.
- [ ] Tempel kembali jawaban JSON dari AI (termasuk jika masih dibungkus pagar kode ```` ```json ... ``` ````) ke kotak tempel, lalu ketuk **Validasi & Impor Soal AI**; pastikan laporan validasi/lint muncul dan ID soal otomatis berawalan `ai-`.
- [ ] Pastikan soal AI yang baru diimpor tampil di daftar **Periksa Kunci Soal AI** dan **belum** masuk hitungan ketersediaan Live Test sebelum pengguna membaca kunci/pembahasannya lalu menekan **"Sudah kucek"**.
- [ ] Uji tombol **"Sudah kucek"** (soal hilang dari daftar belum dicek dan boleh masuk Live Test) serta tombol **"Tolak"** (soal ditandai bermasalah dan disembunyikan).

### V2 Tahap 6 — Pengaturan Lengkap, Backup/Restore JSON & Beranda Lengkap
- [ ] Buka **Pengaturan**; uji mengganti **Tema** (`Sistem` / `Terang` / `Gelap`) dan **Ukuran Huruf** (`Kecil` / `Normal` / `Besar` / `Sangat Besar`) dan pastikan seluruh layar berubah seketika.
- [ ] Atur **Profil Ambang Batas Bawaan**, **Target Harian**, dan **Tanggal Ujian SKD** lewat pemilih tanggal; kembali ke **Beranda** dan pastikan tampil **Hitung Mundur Ujian (`H-...`)**, bilah **Target Harian (`X / Y soal hari ini`)**, dan **Streak Belajar**.
- [ ] Mulai 1 sesi Latihan atau buka 1 materi Belajar lalu kembali ke **Beranda**; pastikan kartu **Lanjutkan Terakhir** muncul dan tombol **Lanjutkan** langsung membawa kembali ke sesi/materi tersebut.
- [ ] Di **Pengaturan**, ketuk **Cadangkan Progres (JSON)** dan simpan berkas `skd_master_backup.json`.
- [ ] Uji **Reset Seluruh Progres**; pastikan muncul **2 langkah dialog konfirmasi berurutan** (tidak langsung terhapus pada ketukan pertama), setelah dikonfirmasi semua riwayat & statistik kosong sementara bank soal tetap utuh.
- [ ] Ketuk **Pulihkan Progres (JSON)** dan pilih kembali `skd_master_backup.json`; pastikan seluruh riwayat, statistik, bookmark, progres materi, dan pengaturan kembali utuh.

### V4 R2 — Anti-Ulang Room v7, Gerbang Mutu & Perluasan TIU
- [ ] Pasang `rilis/skd-master-r2.apk` di atas versi lama **tanpa uninstall** (`adb install -r` atau ketuk APK); pastikan streak, target harian, `Lanjutkan Terakhir`, dan riwayat tetap utuh.
- [ ] Buka tab **Live Test**; pastikan tampil **`Try Out segar tersisa: N (berdasarkan submateri paling tipis)`** dan label **`Perkiraan Kuota Simulasi`**.
- [ ] Buka hasil sebuah sesi → ketuk **Laporkan soal salah**; pastikan muncul dialog pilihan alasan, soal langsung dikarantina, dan tombol ekspor JSON laporan memuat alasan tersebut.
- [ ] Pada hasil sesi TKP, pastikan tampil catatan **`Skor TKP adalah penilaian latihan, bukan kunci resmi panitia`**.
- [ ] Kerjakan 2 sesi latihan/Try Out berurutan; pastikan soal statis yang sudah tampil tidak muncul lagi.

### V4 R3 — Diagnostik Awal, Latihan Hari Ini, Yakin/Ragu/Tebak & Buku Kesalahan
- [ ] Buka **Beranda** tanpa mengatur tanggal ujian; pastikan tampil hitung mundur menuju **2 Feb 2027**.
- [ ] Ketuk **Diagnostik Awal (21)** dan jawab beberapa soal; pastikan muncul 1 soal segar per submateri.
- [ ] Pada mode Latihan, pilih opsi lalu pilih **Yakin** / **Ragu** / **Tebak** sebelum **Periksa Jawaban**; pastikan muncul catatan bahwa **Tebak** tidak dihitung sebagai penguasaan.
- [ ] Buka **Buku Kesalahan** dari Beranda; tandai sebab 1 ketukan (`Belum paham`, `Salah hitung`, `Terjebak`, `Kehabisan waktu`), coba **Buka Materi**, **Soal Saudara**, dan **Tandai Paham**.
- [ ] Ketuk **Mulai Latihan Hari Ini**; pastikan campuran soal mengutamakan submateri dengan jarak terbesar ke target.

### V4 R4 — Tempo ±54 dtk, Target 440 & "Siap", Banding Urutan & Cadangan Otomatis SAF
- [ ] Mulai **Live Test**; pastikan tampil chip **`Tempo: Xd / 54d`** (hijau ≤54 dtk, kuning 55–75 dtk, merah >75 dtk) dan chip **`Lewati`** (menandai ragu-ragu lalu lompat ke soal kosong berikutnya), sementara bilah bawah berisi 3 tombol rapi (`Sebelumnya`, `Ragu-ragu`, `Lanjut`).
- [ ] Buka **Statistik**; pastikan tampil kartu **`Status Kesiapan`** dengan target Total ≥ 440 (TWK ≥ 110, TIU ≥ 135, TKP ≥ 195), pesan `"Lolos ambang belum tentu lulus."`, dan kartu **`Laporan Tempo Lambat (>54 dtk/soal)`**.
- [ ] Selesaikan 1 **Live Test** (≥ 4 soal dijawab); buka layar **Hasil** dan pastikan tampil kartu **`Perbandingan Skor Menurut Urutan Pengerjaan`** (Awal vs Akhir).
- [ ] Buka **Pengaturan**; uji sakelar **`Tampilkan indikator tempo (±54 dtk/soal)`** serta tombol **`Pilih Folder`** pada **`Cadangan Otomatis (Folder SAF)`**, lalu selesaikan 1 sesi dan cek file `skd_master_auto_backup.json` di folder tersebut.

### V4 R5 — Pemulihan Lengkap, Status Cadangan Otomatis & Batch Soal R5
- [ ] Pasang `rilis/skd-master-r5.apk` di atas versi lama **tanpa uninstall**; cek `Try Out segar tersisa: 3` di tab Live Test.
- [ ] Uji ekspor/pulihkan cadangan JSON sesudah menjawab soal bertanda **Tebak**; pastikan hitungan tebakan dikecualikan pada Beranda tetap sama setelah dipulihkan.
- [ ] Atur folder SAF Cadangan Otomatis di Pengaturan, selesaikan 1 sesi singkat, lalu cek baris status **`Berhasil • ...`** (atau pesan error bila izin dicabut) di bawah tombol **Pilih Folder**.

### V4 Final (WP6–WP7) — 5 Langkah Pasang & Cek Manual di HP Fisik
1. **PENTING (cek asal APK lama)**: Jika APK di HP sebelumnya dibuat di komputer/akun ini (`SHA-256 ae1f71cf...`), langsung pasang `rilis\skd-master-v4-final.apk` tanpa uninstall. Jika dibuat di komputer/akun lama (`C:\Users\nesar`, `SHA-256 bbf97ba4...`), buka **Pengaturan → Cadangkan Progres (JSON)** dulu agar seluruh riwayat aman (Android menolak timpa beda sertifikat debug).
2. Salin `rilis\skd-master-v4-final.apk` ke HP dan ketuk untuk memasang (aktifkan mode pesawat agar memastikan 100% offline).
3. Buka **Beranda**: pastikan hitung mundur menuju **2 Feb 2027** tampil dan **Pengaturan** menampilkan **`2 Feb 2027 (bawaan)`**.
4. Buka tab **Live Test**: pastikan **`Try Out segar tersisa: 3 (berdasarkan submateri paling tipis)`** dan kartu **Perkiraan Stok per Submateri (Hari)** menampilkan `50 soal statis (~34 hari)` / `48 soal statis (~38 hari)`.
5. Mulai 1 Try Out lalu tekan **Kumpul**: pastikan dialog menampilkan **`tidak ada pengurangan nilai (minus)`**; uji putar layar, kunci layar lalu buka ulang, dan selesaikan sesi untuk mengecek kartu **Statistik** (`Status Kesiapan`, target 440, `Lolos ambang belum tentu lulus`).
