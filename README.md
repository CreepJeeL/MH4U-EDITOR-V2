# MH4U Save Editor Android — 0.2.1

Editor save **Monster Hunter 4 Ultimate (3DS)** untuk Android, berbasis source `mh4edit 1.0.2` (Rokumaehn, MIT).

> ## Status jujur
> **APK belum pernah dibuild dari kode ini.** Lingkungan tempat kode ini ditulis tidak punya Android SDK, Gradle, kompiler
> Kotlin, maupun internet. Yang sudah terbukti dan yang belum dirinci di [`VALIDATION.md`](VALIDATION.md).
> Ringkasnya: logika data terbukti pada save MH4U asli, tetapi **build Gradle, APK, tampilan di Android, dan perilaku di game
> belum diuji**. Build pertama bisa saja menemui galat kecil (lihat "Build APK").

## Fitur

| Fitur | Status | Catatan |
|---|---|---|
| Buka `user1`, dekripsi, validasi header + checksum | ✅ dipertahankan | Sistem crypto lama tidak diubah; terbukti round-trip identik byte-per-byte pada save asli |
| Profil (nama, HR, HR Points, Zenny) | ✅ baca saja | |
| **Item Box**: cari, edit, tambah, kosongkan, "semua jumlah = 99" | ✅ | ID harus ada di tabel nama; jumlah 1–99; bit tak dikenal pada word ID dipertahankan |
| **Equipment Box**: lihat, tambah, ganti jenis/ID, jewel slot, hapus (rekaman terakhir) | ✅ | Gear terpasang disinkronkan otomatis ke salinannya |
| Talisman: jumlah slot, 2 skill + poin (0–20) | ✅ | Aturan konsistensi (slot ≤ jumlah slot, skill kosong = poin 0) |
| **Palico**: nama (≤12 karakter) dan EXP | ✅ | Byte lain tidak disentuh; rekaman sisa flag tidak dianggap Palico |
| **Guild Quest**: pemilik, level, bias senjata/armor, monster A/B | ⚠️ ditulis, **belum teruji pada data nyata** | Save contoh tidak punya Guild Quest aktif; hanya quest yang sudah ada yang bisa diedit |
| Validasi sebelum ekspor, penjaga byte, ekspor terverifikasi | ✅ | Lihat bagian Keamanan |
| Relic (statistik senjata/armor) | ❌ terkunci | Tabel statistik relic tidak tersedia; relic hanya bisa dilihat/dihapus bila terakhir |
| Edit Zenny/HR, buat Guild Quest dari nol, ubah ID quest | ❌ tidak ada | Sengaja di luar cakupan |
| "Hapus duplikat Item Box" milik mh4edit desktop | ❌ belum di-port | |

## Keamanan data (validasi)
- **File asal tidak pernah ditimpa.** Hasil selalu ke file baru.
- Setiap edit divalidasi *sebelum* byte ditulis (ID di tabel, rentang, relic terkunci, kategori gear terpasang, dst.); bila gagal, buffer dikembalikan persis.
- Sebelum ekspor: validator membandingkan hasil dengan save asli. **Masalah yang sudah ada di save asli tidak memblokir**; hanya masalah **baru** akibat edit, atau byte di luar area yang boleh diedit (mis. profil, indeks terpasang, data tak dikenal), yang membatalkan ekspor.
- Hasil dienkripsi, didekripsi ulang, dan dibandingkan (`encryptVerified`); setelah ditulis, file tujuan dibaca ulang dan dibandingkan lagi.
- Edit Equipment memakai patch byte mentah: byte yang tidak dikenal (mis. byte 4–5 armor) tidak hilang.
- **ID placeholder ditolak** (0.2.1): tabel nama berisi entri `dummy…` untuk ID yang tidak terpakai di game (190 pada tabel equipment, 40 pada daftar item). Entri itu tidak muncul di picker, ditolak oleh inti bila dipaksa, dan rekaman yang sudah memuatnya dikunci serta ditandai peringatan oleh validator.

**Batas konservatif yang saya pilih sendiri (bukan aturan game yang terverifikasi):** EXP Palico ≤ 9.999.999 (`Palicos.EXP_MAX_EDIT`) dan level Guild Quest ≤ 140 (`GuildQuests.LEVEL_MAX`).
**Tidak divalidasi:** kecocokan jewel dengan jumlah slot gear (datanya tidak tersedia).

**Akurasi nama armor (Waist dan Legs):** tabel nama berasal dari mh4edit, yang README-nya sendiri mengakui ID armor Waist "meleset di sebagian ID". Pada save contoh, nama terbukti cocok untuk set Velociprey di Head (180), Chest (181), Arms (176), dan Legs (177), serta tidak ada satu pun ID di save yang namanya placeholder. Selebihnya **belum terverifikasi**: tanpa data game, saya tidak bisa menentukan ID mana yang meleset. Tabel Legs tidak memuat "Brachydios Leggings S" yang ada di jenis armor lain (belum jelas apakah memang tidak ada di game); jangkar di ID 177 cocok, jadi tidak terlihat pergeseran bersih sampai titik itu. Selalu periksa hasil di game dan laporkan contoh ID yang salah (nama di aplikasi vs nama di game) agar tabel bisa dikoreksi.

## Build APK
Gradle wrapper tidak disertakan (tidak bisa dibuat tanpa internet).

**A. GitHub Actions (tanpa instal apa pun):** push folder ini ke repositori GitHub → tab *Actions* → *Build APK* → *Run workflow*.
Alur ini menjalankan unit test lalu `assembleDebug`, dan mengunggah `app-debug.apk` (sudah ditandatangani kunci debug, bisa dipasang manual) sebagai artifact.

**B. Android Studio** (Ladybug atau lebih baru, JDK 17): *Open* folder ini → tunggu sync → *Build > Build APK(s)*. Atau dengan Gradle 8.9 terpasang: `gradle testDebugUnitTest assembleDebug`.

Jika build gagal, kirim log galatnya; kemungkinan terbesar ada di kode Kotlin atau UI yang belum pernah dikompilasi terhadap SDK asli.

## Cara pakai
1. Ekstrak backup save 3DS; pilih file **`user1`** (81.408 byte), bukan `system`/`cardbox`/`quest*`.
2. Edit pada tab Item / Equipment / Palico / Quest. Perubahan hanya ada di memori.
3. **Ekspor save** → baca ringkasan perubahan → pilih lokasi file baru.
4. Beri nama hasil ekspor `user1` saat menaruhnya di folder save. **Cadangkan save asli dulu** dan uji pada save salinan.

Edit di Android ini **belum pernah dicoba di game/emulator**. Anggap hasil ekspor eksperimental.

## Struktur
- `app/src/main/java/.../Mh4uSave.kt` — crypto + kontainer (Kotlin, dipertahankan; ditambah `encryptVerified`, `buffer`, `fromPlain`).
- `app/src/main/java/.../core/` — logika data murni Java (tanpa Android): tata letak, Item/Equipment/Palico/Quest, validator.
- `app/src/main/java/.../MainActivity.java`, `Picker.java`, `Ui.java` — antarmuka.
- `app/src/main/assets/` — `itemlist.txt` dan `names/*.txt` (dihasilkan oleh `tools/extract_names.py` dari source mh4edit).
- `app/src/test/` — tes (fixture sintetis + mode save asli opsional lewat `MH4U_USER1`).
- `tools/localcheck/` — verifikasi JVM tanpa Android SDK (`bash tools/localcheck/run.sh`).

Logika data dan UI ditulis dalam Java (bukan Kotlin) karena Java bisa dikompilasi dan diuji langsung di lingkungan pengembangan ini; Kotlin hanya tersisa untuk crypto lama.

## Atribusi
Format save, offset, dan tabel nama berasal dari `mh4edit 1.0.2` oleh Rokumaehn (MIT; lihat `LICENSE`). Utilitas APM editor/SaveCrypt hanya dipakai sebagai referensi.
