# Verifikasi KBBI & EYD — Daftar Kata Baku Rawan (V4-R2.KEY1)

Tanggal cek: 2026-12-27

## Status Akses Sumber Resmi
- Percobaan akses langsung dari shell PowerShell ke `https://kbbi.kemdikbud.go.id/entri/alpa` **gagal** karena sandbox tidak memiliki resolusi DNS keluar (`The remote name could not be resolved: 'kbbi.kemdikbud.go.id'`).
- HTML mentah dari `kbbi.kemdikbud.go.id` maupun `ejaan.kemdikbud.go.id` tidak diunduh langsung pada sesi ini.
- Seluruh pemeriksaan dilakukan lewat penelusuran indeks web (`search_web`) pada lema KBBI daring dan artikel referensi bahasa. Tautan yang dikembalikan `search_web` berupa URL redirect Google grounding, sehingga hanya domain sumber yang ditampilkan di bawah ini agar tetap jujur terhadap apa yang benar-benar terbaca.

## 1. Tiga Pasangan Rawan yang Dihapus / Diganti dari `app/src/main/assets/facts/bahasa_indonesia.json`

| Pasangan Lama | Hasil Cek KBBI | Keputusan |
|---|---|---|
| `alpa` vs `alfa` | Kedua kata berstatus **baku** di KBBI dengan arti berbeda: `alpa` = lalai dalam kewajiban / kurang memperhatikan / tidak hadir tanpa keterangan (bolos); `alfa` = huruf pertama abjad Yunani ($\alpha$), permulaan, atau bintang utama (*Astron*). Tanpa konteks kalimat, menandai `alfa` sebagai "tidak baku" rawan salah/membingungkan. | **Diganti** dengan `kuesioner` / `kuisioner`. |
| `bus` vs `bis` | `bus` baku untuk kendaraan bermotor angkutan umum besar. `bis` tidak baku bila merujuk kendaraan, **tetapi berstatus kata baku** di KBBI untuk arti lain: kotak kecil tempat memasukkan surat (kotak pos), tempat hinggap (*base*) sofbol/bisbol, tambahan pada pasal undang-undang, pipa saluran, atau pita pelisir tepi baju. | **Diganti** dengan `masjid` / `mesjid`. |
| `formal` vs `formil` | Di KBBI umum, `formal` adalah bentuk baku ("sesuai peraturan yang sah; resmi") dan `formil` umumnya dianggap tidak baku. Namun dalam terminologi hukum/perundang-undangan Indonesia, istilah teknis `formil` (mis. "cacat formil", "hukum formil") lazim dan sah dipakai secara yuridis. | **Diganti** dengan `saksama` / `seksama` agar soal tanpa konteks hukum tetap 100% tegas. |
| `intelijen` vs `inteligen` | Kedua kata berstatus **baku** di KBBI dengan kelas kata dan arti berbeda: `intelijen` (nomina) = dinas rahasia / informasi rahasia keamanan negara; `inteligen` (adjektiva) = cerdas, berakal. Menandai `inteligen` sebagai tidak baku tanpa konteks keliru. | **Diganti** dengan `kuantitas` / `kwantitas`. |

## 2. Pasangan Pengganti yang Jelas (Tanpa Homonim Baku)

| `baku` | `tidakBaku` | Panjang | Ringkasan Status KBBI |
|---|---|---:|---|
| `kuesioner` | `kuisioner` | 9 / 9 | `kuesioner` baku (daftar pertanyaan alat riset/survei); `kuisioner` bentuk tidak baku. |
| `masjid` | `mesjid` | 6 / 6 | `masjid` baku (bangunan tempat sembahyang umat Islam); `mesjid` bentuk tidak baku. |
| `saksama` | `seksama` | 7 / 7 | `saksama` baku (teliti, cermat, tepat benar); `seksama` dirujuk sebagai bentuk tidak baku ke `saksama`. |
| `kuantitas` | `kwantitas` | 9 / 9 | `kuantitas` baku (banyaknya benda/jumlah); `kwantitas` bentuk tidak baku. |

Kandidat cadangan lain yang juga ikut dicek dan tidak memiliki homonim baku: `februari` / `pebruari` (8 / 8).

## 3. Domain Referensi yang Muncul pada `search_web`
- `kbbi.web.id` (entri `alpa`, `alfa`, `bis`, `bus`, `formal`, `formil`, `saksama`, `trampil`)
- `kemendikdasmen.go.id` (rujukan `alfa` sebagai huruf pertama abjad Yunani)
- `kompas.id` (catatan Badan Bahasa/KBBI tentang `formal` vs istilah hukum `cacat formil`)
- `wiktionary.org` (catatan turunan `alpa`: `mengalpakan`, `kealpaan`, `teralpa`)
- `artikata.com` (`kuesioner`/`kuisioner`, `terampil`, `februari`/`pebruari`)
- `kemenkeu.go.id`, `mitrajasahukum.com` (penggunaan istilah yuridis `cacat formil`)
- `kompasiana.com`, `zonautara.com`, `kumparan.com`, `kakakiky.id`, `idntimes.com`, `newsikal.com`, `detik.com` (ringkasan baku vs tidak baku)

## 4. Pemeriksaan Keseimbangan Data
- Jumlah `bakuPairs` tetap **108** pasangan, tanpa duplikat kata.
- Ketiga pasangan lama dan ketiga pasangan pengganti memiliki panjang yang sama persis (`4/4 -> 9/9`, `3/3 -> 6/6`, `6/6 -> 7/7`), sehingga selisih rata-rata panjang `baku` dan `tidakBaku` tetap seimbang.
- Catatan EYD: karena halaman `ejaan.kemdikbud.go.id` tidak dapat dibuka langsung dari shell, audit ulang kaidah EYD mendalam perlu dicek saat akses jaringan ke laman resmi Badan Bahasa tersedia.
