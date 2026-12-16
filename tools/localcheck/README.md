# tools/localcheck — verifikasi tanpa Android SDK

Folder ini **bukan bagian aplikasi** dan tidak ikut di-build oleh Gradle.

| Isi | Fungsi |
|---|---|
| `android-stubs/` | Stub tipis API Android (hanya anggota yang dipakai UI) agar `MainActivity`/`Picker`/`Ui` bisa dicek tipe oleh `javac`. Ditulis tangan: ini menangkap typo, tipe salah, dan impor hilang, **bukan** pengganti kompilasi terhadap `android.jar` sungguhan. |
| `junit-stubs/` | Stub JUnit minimal agar pembungkus JUnit ikut terkompilasi. |
| `shim/` | Port Java 1:1 dari `Mh4uSave.kt` supaya tes bisa jalan tanpa kompiler Kotlin. Kebenaran Kotlin aslinya tetap harus dibuktikan oleh build Gradle/CI. |
| `run.sh` | Mengompilasi semuanya lalu menjalankan `CoreSelfTest` (199 pemeriksaan sintetis; plus 19 pemeriksaan pada save asli bila `MH4U_USER1` diset). |
