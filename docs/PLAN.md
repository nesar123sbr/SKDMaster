# Rencana Teknis & Audit Awal — SKD Master

Dokumen ini merupakan hasil **Fase 0 (Audit)** untuk proyek Android **SKD Master** sebelum perubahan kode dilakukan.

## 1. Hasil Audit Proyek Existing

| Komponen | Nilai Saat Ini | Catatan |
|---|---|---|
| Nama Proyek | `SKD Master` | Modul tunggal `:app` |
| `namespace` / `applicationId` | `id.projectLatihan.skdmaster` | **Dilarang diubah** |
| Android Gradle Plugin (AGP) | `9.5.3` | Menggunakan built-in Kotlin (tanpa plugin `kotlin-android`), **dilarang diubah** |
| Gradle Wrapper | `9.6.0` | **Dilarang diubah** |
| Kotlin (Plugin Compose) | `2.2.10` | **Dilarang diubah** |
| Daemon JVM | Java 25 (`toolchainVersion=25`) | Tersedia di Android Studio JBR: `C:\Program Files\Android\Android Studio\jbr` (OpenJDK 25.0.4.1) |
| `compileSdk` / `targetSdk` | `37` / `37` | **Dilarang diubah** |
| `minSdk` | `30` | `>= 26`, sehingga `java.time` tersedia secara bawaan tanpa core library desugaring |
| Compose BOM | `2026.02.01` | Sudah terpasang dengan Material 3 |
| Git | Belum diinisialisasi | Akan diinisialisasi agar setiap fase dapat di-commit rapi |
| Perangkat/Emulator (`adb devices`) | Tidak ada perangkat terhubung | Status pengujian perangkat: **BELUM DIUJI DI PERANGKAT** (uji manual dicatat di `docs/UJI_MANUAL.md`) |
| Izin Manifest | Kosong (tanpa `INTERNET`) | Pertahankan tanpa izin internet, iklan, atau analytics |

## 2. Rencana Versi Dependensi Stabil (Fase 1)

Semua versi dipilih stabil (tanpa alpha/beta) dan cocok dengan AGP 9.5.3 + Gradle 9.6.0 + Kotlin 2.2.10:

| Library / Plugin | Versi Target | Alasan Pemilihan |
|---|---|---|
| KSP (`com.google.devtools.ksp`) | `2.3.6` / `2.3.16` (diverifikasi saat sinkronisasi Fase 1) | AGP 9 built-in Kotlin membutuhkan KSP2 (`>= 2.3.1`); sejak 2.3.0 KSP terpisah dari prefix versi Kotlin |
| Kotlin Serialization Plugin | `2.2.10` | Cocok persis dengan versi Kotlin proyek |
| `kotlinx-serialization-json` | `1.8.1` / `1.9.0` | Stabil dan kompatibel dengan Kotlin 2.2 |
| Dagger Hilt (`com.google.dagger.hilt.android`) | `2.59.2` (atau `2.61` jika kompatibel penuh dengan Kotlin 2.2.10 metadata) | Hilt `>= 2.59` adalah versi minimum yang mendukung AGP 9 |
| AndroidX Hilt (`hilt-navigation-compose`, `hilt-work`, `hilt-compiler`) | `1.3.0` / `1.4.0` | Diverifikasi terhadap kompatibilitas Kotlin 2.2.10 saat build Fase 1 |
| Room (`room-runtime`, `room-ktx`, `room-paging`, `room-compiler`, `room-testing`) | `2.8.5` (atau `2.7.x` bila metadata 2.8 butuh Kotlin lebih baru) | Stabil, mendukung KSP2 dan export schema |
| Navigation Compose (`navigation-compose`) | `2.9.x` / `2.10.2` | Mendukung route type-safe berbasis `@Serializable` |
| Lifecycle (`lifecycle-runtime-ktx`, `lifecycle-runtime-compose`, `lifecycle-viewmodel-compose`) | `2.9.x` / `2.10.x` / `2.11.1` | Untuk `collectAsStateWithLifecycle` dan ViewModel Compose |
| Coroutines (`kotlinx-coroutines-android`, `kotlinx-coroutines-test`) | `1.10.2` / `1.11.0` | Stabil untuk Flow dan unit test coroutine |
| DataStore (`datastore-preferences`) | `1.1.7` / `1.2.x` / `1.3.0` | Penyimpanan preferensi pengguna & profil ambang batas |
| Paging 3 (`paging-runtime`, `paging-compose`) | `3.3.6` / `3.5.3` | Menjamin kelancaran daftar hingga 20.000 soal |
| WorkManager (`work-runtime-ktx`) | `2.10.x` / `2.12.0` | Impor bank soal di background & pengingat belajar harian |
| Material Icons Extended | Dari Compose BOM | Ikon navigasi dan kontrol UI tanpa dependensi pihak ketiga |
| Pengujian (`junit`, `kotlinx-coroutines-test`, `robolectric` opsional) | Stabil terbaru yang kompatibel JDK 25 / Kotlin 2.2.10 | Unit test domain, parser, fuzz, ViewModel, migrasi Room |

*(Catatan: pada Fase 1, setiap versi akan diuji langsung dengan `.\gradlew.bat assembleDebug testDebugUnitTest lintDebug` untuk memastikan nol konflik metadata Kotlin 2.2.10 atau AGP 9.5.3).*

## 3. Risiko Utama & Mitigasi

1. **Kompatibilitas AGP 9.5.3 + Kotlin 2.2.10 dengan KSP/Hilt/Room**
   - *Risiko*: Library yang dikompilasi dengan Kotlin 2.4+ bisa memicu error incompatible Kotlin metadata; versi Hilt <2.59 gagal di AGP 9; KSP1 tidak didukung AGP 9.
   - *Mitigasi*: Gunakan Hilt >=2.59.2, KSP2 (`>= 2.3.1`), dan cek kompatibilitas metadata saat kompilasi Fase 1 sebelum menulis fitur besar.
2. **Lingkungan shell tanpa `JAVA_HOME` & tanpa perangkat ADB**
   - *Risiko*: `gradlew.bat` gagal jika `JAVA_HOME` kosong; fitur visual/rotasi tidak bisa diuji di emulator otomatis.
   - *Mitigasi*: Selalu set `$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"` saat menjalankan Gradle; catat langkah uji manual terstruktur di `docs/UJI_MANUAL.md` dan perkuat unit test ViewModel/Room/Canvas logic.
3. **Kebenaran Kunci Jawaban pada Mesin Soal Dinamis**
   - *Risiko*: Generator menghasilkan soal ambigu (misalnya deret multi-pola, silogisme ambigu tanpa asumsi eksistensial, atau opsi figural kembar karena simetri).
   - *Mitigasi*: Terapkan arsitektur dual-path (Generator + Independent Verifier) dan uji fuzz minimal 1.000 seed per template/generator pada CI/unit test.
4. **Kinerja pada Skala 20.000 Soal**
   - *Risiko*: Startup lambat atau kehabisan memori jika memuat seluruh JSON ke RAM.
   - *Mitigasi*: Impor latar belakang dengan parsing streaming/batch transaksi per 500 soal, indeks komposit Room, Paging 3 pada daftar soal/riwayat, serta menyimpan snapshot `resolvedJson` agar review tidak pernah membangkitkan ulang soal.
5. **Ketepatan Fakta TWK / Materi Belajar**
   - *Risiko*: Fakta keliru (pasal/tahun/tokoh) merugikan peserta belajar.
   - *Mitigasi*: Hanya muat fakta dasar yang mapan dan terverifikasi umum; tandai `reviewed: false` pada pack & lesson awal; tandai fakta meragukan dengan `verified: false` (otomatis dikecualikan dari Live Test).
6. **Ketahanan Timer Live Test saat Rotasi / Process Death**
   - *Risiko*: Timer berhenti atau kehilangan jawaban saat aplikasi ditutup sistem.
   - *Mitigasi*: Simpan `endsAtEpochMs` dan setiap perubahan jawaban/ragu-ragu/posisi langsung ke Room; saat dibuka kembali hitung sisa waktu dari `Clock` terinjeksi dan lakukan auto-submit bila waktu habis.

## 4. Arsitektur Paket & Urutan Fase

Struktur paket di bawah `id.projectLatihan.skdmaster`:
- `core/`: `SkdConfig`, `Clock`, `AppDispatchers`, `StableSeed` (FNV-1a 64-bit)
- `data/`: `db/` (Room entities, DAOs, migrations, schema export), `pack/` (streaming importer, validator, lint), `repo/`, `prefs/` (DataStore)
- `domain/`: murni Kotlin tanpa `android.*` — `model/`, `scoring/`, `selector/`, `usecase/`, `engine/` (`expr/`, `template/`, `generator/`, `figural/`, `verify/`)
- `ui/`: `theme/`, `nav/` (type-safe routes), `components/`, `home/`, `learn/`, `practice/`, `livetest/`, `result/`, `stats/`, `settings/`

Urutan pengerjaan:
- **Fase 0**: Audit, `AGENTS.md`, `docs/SPEC.md`, `docs/PLAN.md`, `docs/PROGRESS.md`, `docs/UJI_MANUAL.md`, baseline Gradle gate, init git.
- **Fase 1**: Dependensi, tema Material 3, Hilt, navigasi 5 tab, `SkdConfig` dari `assets/config/skd_config.json`.
- **Fase 2**: Irisan tipis end-to-end: skema Room v1, 1 pack JSON (3 soal per submateri non-figural = 54 soal), impor ke Room, latihan 10 soal → pembahasan → hasil + skoring.
- **Fase 3**: Bank soal penuh: streaming importer batch 500, validator, linter (termasuk trigram near-duplicate & longest-best check), impor SAF, laporan impor, daftar soal dengan Paging 3.
- **Fase 4**: Mesin numerik dinamis: Pratt evaluator rasional (`BigInteger`), mesin template, generator + verifier Berhitung, Deret Angka, Perbandingan Kuantitatif, Soal Cerita, serta fuzz test 1.000 seed.
- **Fase 5**: Mesin logika & teks: Silogisme (256 model Venn), Analitis (brute-force), Induktif, tabel fakta TWK (`assets/facts/`), Bahasa Indonesia, TKP slot/variants, pool (`assets/pools/`), dan verifier + fuzz test.
- **Fase 6**: Mesin figural berbasis Canvas: model `Figure`, renderer kontras terang/gelap + aksesibilitas, `FIGURAL_SERIAL`, `FIGURAL_ANALOGI`, `FIGURAL_MATRIKS`, pengecekan kanonik simetri, layar galeri debug, fuzz test 1.000 seed.
- **Fase 7**: Mode Belajar: parser JSON lesson blocks (`heading`, `paragraph`, `bullets`, `table`, `figure`, `callout`, `example`, `quiz`), 1 lesson untuk seluruh 21 submateri 2026, progres, pencarian, bookmark, pengatur ukuran font.
- **Fase 8**: Latihan penuh (segmen Topik | Paket), weighted selector, wizard konfigurasi, timer opsional, "Ulangi yang salah", ulang paket dengan acakan baru.
- **Fase 9**: Live Test CAT penuh: composer kuota 30/35/45 + penanganan bank kurang (simulasi mini proporsional), pra-tes (profil ambang + keterangan kuota asumsi), timer tahan rotasi/process death, grid nomor, ragu-ragu, keep screen on, konfirmasi back & kumpul, auto-submit, layar Hasil & Review + "Laporkan soal salah" + ekspor laporan.
- **Fase 10**: Statistik & Riwayat: agregasi lengkap, grafik tren skor Live Test dengan garis ambang, daftar riwayat (membaca snapshot), bookmark, serta Beranda dinamis penuh (hitung mundur, streak, target harian, lanjutkan, 3 materi terlemah).
- **Fase 11**: Poles akhir: Pengaturan lengkap, pengingat WorkManager, backup/restore progres JSON, reset konfirmasi ganda, aksesibilitas (48dp, font 200%, TalkBack), ikon adaptif kustom, `README.md`, `docs/QUESTION_AUTHORING.md`, panduan APK release, serta audit menyeluruh reviewer independen.
