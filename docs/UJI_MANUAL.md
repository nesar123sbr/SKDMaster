# Panduan Uji Manual di Perangkat — SKD Master

Status saat ini: **BELUM DIUJI DI PERANGKAT** (tidak ada perangkat Android atau emulator yang terhubung pada `adb devices` saat pengembangan).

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
