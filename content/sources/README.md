# Sumber Resmi (`content/sources/`)

Catatan kejujuran lingkungan (27 Desember 2026):
- Shell PowerShell pada sesi ini **tidak memiliki resolusi DNS keluar** (`data-jdih.menpan.go.id` gagal diakses langsung lewat `Invoke-WebRequest`), sehingga berkas PDF mentah tidak dapat diunduh langsung dari shell.
- Ringkasan dan kutipan yang disimpan di folder ini diambil dari **penelusuran indeks web resmi** (`search_web` ke `jdih.menpan.go.id`, `peraturan.bpk.go.id`, `kbbi.web.id`, dsb.).
- Untuk setiap soal faktual baru berstatus `"Sumber resmi dicek"`, skrip verifikasi wajib mencocokkan kutipan bukti secara persis terhadap teks di folder ini. Bila berkas PDF/sumber resmi belum dapat dibuka langsung untuk suatu detail pasal/tahun tertentu, soal **tidak dibuat** atau diberi tanda eksplisit tidak terverifikasi.
