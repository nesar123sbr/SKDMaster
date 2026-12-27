---
name: lanjut-skd
description: Lanjutkan pengerjaan TUGAS V4 atau pabrik soal SKD Master dari titik terakhir saat pengguna mengetik "lanjutkan" atau "lanjutkan pabrik soal".
---

# Skill: Lanjut SKD Master (V4)

Ketika pengguna mengetik **"lanjutkan"** atau **"lanjutkan pabrik soal"**, kerjakan langkah berikut secara berurutan tanpa mengulang bagian yang sudah `SELESAI`:

1. Pastikan branch aktif adalah `main` di worktree utama (`git branch --show-current; git worktree list`). Jika bukan, berhenti dan beri tahu pengguna.
2. Baca tiga berkas acuan utama:
   - `docs/TUGAS_V4.md` (sumber kebenaran)
   - `docs/CHECKLIST_V4.md` (cari ID pertama yang masih `BELUM`)
   - `content/STATE.json` (status stok per submateri, batch diterima/ditolak, dan batch berikutnya)
3. Jika perintahnya **"lanjutkan pabrik soal"**:
   - Baca juga `docs/PANDUAN_SOAL.md` (bila sudah ada).
   - Pilih submateri dengan stok hari paling tipis terlebih dahulu (mengutamakan target M1 lalu M2).
   - Jalankan alur batch 25–30 soal: validator → linter → cek kembar seluruh bank → Tebak Curang → subagent tanpa stem → Kerjakan Buta (2 penjawab + pembantah untuk TWK, 2 penilai Spearman ≥ 0,8 untuk TKP) → verifikasi kutipan sumber di `content/sources/` → commit.
   - Jika tingkat penolakan batch > 40%, perbaiki `docs/PANDUAN_SOAL.md` terlebih dahulu sebelum batch berikutnya.
   - Perbarui `content/STATE.json` dan `docs/CHECKLIST_V4.md`.
4. Jika perintahnya **"lanjutkan"**:
   - Lanjutkan dari item `BELUM` pertama di `docs/CHECKLIST_V4.md` sesuai urutan rilis R1 → R2 → R3 → R4 → R5.
   - Gunakan subagent hanya dalam mode `inherit` (workspace sama), pastikan dua subagent tidak menulis file yang sama.
   - Sebelum menandai selesai sebuah rilis, jalankan gerbang penuh:
     `$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"; .\gradlew.bat assembleDebug testDebugUnitTest lintDebug checkBank`
   - Commit kecil per butir, perbarui `docs/CHECKLIST_V4.md`, `docs/PROGRESS.md`, dan `content/STATE.json`.
5. Saat konteks/kuota menipis: commit rapi, perbarui `content/STATE.json` dan `docs/PROGRESS.md`, tulis langkah berikutnya secara konkret, lalu berhenti rapi.
