# UFE3 Revived

Peluncur Android untuk memainkan **Ultraman Fighting Evolution 3** (PS2, NTSC-J, `SLPS-25421` atau `SLPS-25441`) dari ISO milikmu sendiri. Alurnya: pilih ISO dari file manager, disc diperiksa dan disalin sekali ke dalam aplikasi, lalu tombol MULAI membuka game di emulator PS2 **ARMSX2** (open source, GPL-3.0). Emulasinya dikerjakan ARMSX2; aplikasi ini mengurus disc dan peluncurannya.

## Syarat
1. Android 10+ (arm64).
2. **ARMSX2** terpasang (GitHub atau Play Store).
3. **BIOS PS2** dari konsol milikmu, dipasang di pengaturan ARMSX2 (sekali saja). Aplikasi ini tidak menyertakan atau mengimpor BIOS.
4. Ruang kosong sebesar ISO (aplikasi menyimpan satu salinan).

## Cara pakai
1. Buka UFE3 Revived, pilih file `.iso` (hanya sektor 2048 byte; bukan .bin/.cue/.chd/.cso/.zip).
2. Tunggu pemeriksaan dan penyalinan. Disc selain `SLPS-25421` dan `SLPS-25441` ditolak.
3. Tekan **MULAI**. Kontrol sentuh, gamepad, dan grafis diatur di ARMSX2.

## Cara kerja peluncuran
- Salinan disc disajikan read-only lewat `IsoDocsProvider` (content URI, tanpa izin penyimpanan, tidak muncul di aplikasi File).
- `EmulatorLauncher` mengirim intent `ACTION_VIEW` dengan URI itu ke ARMSX2. Urutan: komponen ARMSX2 yang dikenal (`come.nanodata.armsx2/com.armsx2.MainActivity` dan varian lama/nightly), lalu aplikasi launcher yang namanya mengandung armsx2/pcsx2, lalu galat yang jelas.
- Pengaturan > Emulator: **Otomatis**, **Pilih aplikasi** (daftar aplikasi yang bisa membuka ISO), atau **Kustom** (isi nama paket dan activity sendiri).

## Jika game tidak mulai
- Pastikan BIOS terpasang di ARMSX2.
- Bantuan > **Bagikan file log**: berisi komponen yang dicoba dan galatnya.
- Coba mode **Pilih aplikasi** atau **Kustom**. Nama paket/activity ARMSX2 bisa berubah antarversi; cara meluncurkannya dari aplikasi lain tidak dijamin stabil.
- Cadangan: tambahkan file ISO asli secara manual di perpustakaan ARMSX2.

## Build lewat GitHub Actions (tanpa komputer)
1. Unggah seluruh isi proyek ke repo GitHub dengan struktur foldernya (termasuk `.github/workflows/build.yml`). Di browser HP, buat tiap file lewat *Add file > Create new file* dan ketik path lengkap di kolom nama (mis. `app/src/main/java/app/ufe3revived/Ui.kt`), atau pakai Termux + git.
2. Tab **Actions > Build APK > Run workflow** (juga otomatis tiap push ke `main`).
3. Unduh artefak `UFE3Revived-debug`, pasang `app-debug.apk`.

Toolchain: JDK 17, AGP 8.5.2, Kotlin 1.9.24, Gradle 8.7, compileSdk 34, minSdk 29. Murni Kotlin (tanpa NDK), tanpa file biner di repo.

## Struktur
```
app/src/main/java/app/ufe3revived/
  LauncherActivity.kt   UI: Main, Pengaturan, Bantuan
  IsoCheck.kt           validasi ISO9660 + serial SYSTEM.CNF
  DiscImport.kt         impor SAF -> salinan -> verifikasi
  IsoDocsProvider.kt    menyajikan salinan disc ke emulator
  EmulatorLauncher.kt   deteksi dan peluncuran ARMSX2
  Settings.kt, Ui.kt, CrashReport.kt, LogProvider.kt
```

## Legal
Aplikasi tidak menyertakan game, BIOS, maupun emulator. Gunakan hanya salinan disc dan BIOS yang kamu miliki secara sah.
