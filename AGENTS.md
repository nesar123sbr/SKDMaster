# AGENTS.md — Aturan Kerja SKD Master

Proyek ini adalah **SKD Master** (`id.projectLatihan.skdmaster`), aplikasi belajar dan simulasi SKD CPNS 2026 offline-first. Pemilik bukan ahli Android, jadi tulis laporan dalam Bahasa Indonesia sederhana.

## Dokumen Acuan Wajib
Sebelum bekerja di sesi baru atau lanjutan, WAJIB baca:
1. `docs/TUGAS_V4.md` — **Sumber kebenaran utama V4 (menang jika bertentangan dengan dokumen lain)**.
2. `docs/CHECKLIST_V4.md` — Status ID butir (`BELUM`/`SELESAI`/`TERBLOKIR`) dan bukti nyata.
3. `content/STATE.json` — Progres pabrik soal, stok per submateri, batch berikutnya.
4. `docs/PLAN_V4.md`, `docs/SPEC.md`, `docs/PROGRESS.md`, `docs/UJI_MANUAL.md`.

## Aturan Keras
- Hanya branch `main` di worktree utama. Dilarang membuat branch, worktree, atau PR. Dilarang `reset --hard`, `clean -fd`, force push, menulis ulang riwayat, atau push tanpa diminta. Commit kecil, satu per butir.
- Subagent wajib mode `inherit` (workspace sama), dua subagent tidak menulis file sama.
- Jangan ubah `applicationId`, signing, AGP (`9.5.3`), Gradle (`9.6.0`), Kotlin (`2.2.10`), `compileSdk` (`37`), atau `minSdk` (`30`).
- Tetap 100% offline (tanpa izin internet, iklan, analytics), Material 3, mode terang & gelap.
- Jangan hapus, `@Ignore`, atau longgarkan tes/lint. Jangan klaim berhasil tanpa output nyata.
- Tanpa `TODO()`, data palsu, tombol kosong, `eval`, atau soal/materi di dalam Kotlin.
- Jangan muat seluruh JSON soal ke konteks; gunakan pencarian dan skrip.
- Jangan mengarang fakta. `reviewed:true` hanya oleh manusia. Sumber resmi wajib disimpan di `content/sources/` dan kutipan dicocokkan persis.

## Gerbang Wajib Setiap Rilis
Jalankan di Windows PowerShell:
`$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"; .\gradlew.bat assembleDebug testDebugUnitTest lintDebug checkBank`
- Tes >15 menit: `.\gradlew.bat --stop`, cari tes macet. Error sama 3×: ganti cara, lalu catat `TERBLOKIR` dan lanjut.
- Perangkat (`adb devices`/AVD): uji upgrade dari `rilis/sebelum-v4.apk`, semua mode, screenshot terang/gelap, Logcat, process death, rotasi, font besar. Jika tidak ada perangkat, tulis `BELUM DIUJI DI PERANGKAT`.
- Perbarui `docs/PROGRESS.md`, `docs/CHECKLIST_V4.md`, `docs/UJI_MANUAL.md`, lalu commit.

## Standar Kode & Kualitas
- Arsitektur `ui -> domain -> data`; paket `domain` dan `core` **tanpa** import `android.*`.
- MVVM dengan `StateFlow<UiState>`; suntikkan `Clock` dan `Random`; teks UI di `strings.xml`; angka aturan di `SkdConfig`.
- File maksimal ±300 baris (pecah jika membesar); di tes ViewModel pakai jam palsu `start + testScheduler.currentTime` dan batalkan `viewModelScope` di `finally`.
- Jika pengguna mengetik **"lanjutkan"** atau **"lanjutkan pabrik soal"**, ikuti skill `.agents/skills/lanjut-skd/SKILL.md`.
