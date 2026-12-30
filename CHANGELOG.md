# Riwayat perubahan

## 1.9.69 - 2026-12-29
- **Peringatan Merah Beban/Panas & Variasi GPU Virtual hingga 5 GHz (`HardwareHudOverlay`, `HardwareHudSampler`, `HardwareVirtualSensorControls`, `Prefs`):** Ring CPU, GPU, Baterai, dan garis tepi kartu Monitor Hardware kini otomatis berubah **oranye/merah** saat beban berat atau panas berlebih (CPU ≥70%/85% atau ≥65°C/75°C; GPU ≥70%/85% atau ≥62°C/72°C; RAM ≥78%/88% pada baris `#RAM` dan bingkai merah saat kritis; Baterai mendekati/melewati batas suhu atau ≤15%). Menambahkan preset dan batas input **GPU Virtual hingga 5 GHz (5000 MHz)** lengkap dengan format tampilan **`GHz`** otomatis di Overlay 1.

## 1.9.68 - 2026-12-29
- **Sensor Virtual GPU & Suhu Otomatis (`HardwareHudSampler`, `HardwareHudOverlay`, `HardwareVirtualSensorControls`, `Prefs`):** Menambahkan mode **Sensor Virtual (Auto-Fallback)** yang bisa dinyalakan/dimatikan pada **Overlay 1 (Monitor Hardware)** untuk chipset MediaTek Helio maupun Snapdragon lawas seperti **Redmi 5 Plus (SD625)**. Deteksi topologi otomatis menyesuaikan rumus beban GPU virtual (**Big.LITTLE** dominan core besar + rasio clock; **Octa-Core simetris** gabungan core aktif teratas + rata-rata + clock; tanpa Shizuku memakai rasio clock CPU), memindai **zona suhu GPU asli** serta menambahkan baris **`#GPU`** di Mode Detail, memakai suhu baterai sebagai acuan estimasi suhu CPU/GPU yang dihaluskan EMA, mendukung **batas maksimum GPU (MHz)** dari kernel asli maupun **preset/input manual (`0` = Auto, `200–1600` MHz)**, serta memberi penanda **`~`** dan indikator status **Asli / Virtual** agar transparan.

## 1.9.67 - 2026-12-29
- **Hapus Sisa Launcher, Mode DeX & Recents ala iPhone (`IosRecentsActivity`, `RecentAppsTracker`, `DynamicIslandController`, `WakanaAccessibilityService`, `NavigationFeature`, `OverlayController`, `Prefs`):** Menghapus pengecekan Mode DeX yang tertinggal di Dynamic Island (mencegah Dynamic Island macet tersembunyi), menghapus pengalih kartu **Recents ala iPhone** beserta perekam preview screenshot otomatis di layanan Aksesibilitas, serta membersihkan ~670 baris preferensi launcher, widget, desktop, freeform, dan utilitas lama yang tidak terpakai (pilihan kota & cache **Wakana Cuaca** tetap dipertahankan).
- **Hapus Utilitas Gaya iPhone & Jendela Mengambang Freeform (`StandByActivity`, `ProFeaturesEngine`, `ProFeatures`, `ScreenTintOverlay`, `FreeformWindowLauncher`, `FreeformControlBarOverlay`, `ProSuiteSection`):** Menghapus Waterpass & Kompas, Suara Latar, StandBy OLED, Timer Fokus, Senter/SOS & pintasan kamera, Night Shift / Extra Dim / Keep Awake, Action Button & sensor goyangan, Batas Cas / Kesehatan Baterai, Auto-Hapus Papan Klip, dan Jendela Mengambang Freeform beserta tombol terkait di Dynamic Island, `FeatureRegistry`, `MasterPowerController`, `WakanaCommandExecutor`, dan `AndroidManifest.xml`.

## 1.9.66 - 2026-12-29
- **Hapus Total Fitur Launcher & Widget Non-Cuaca (`IosLauncherActivity`, `IosLauncherWidgets`, `IosHomeWidgets`, `DesktopModeScreen`, `DesktopLiveWallpaper`, `CustomImageStore`, dll):** Menghapus tab **Launcher** (kini navigasi 4 tab: **Beranda**, **Game Space**, **Fitur**, **Profil**), alias Beranda, tema/ikon launcher, serta semua 9 widget lama (Jam/FPS, Kontrol Cepat, Foto 4×4/6×4/4×6, Android 17/18 Glance, Waifu Companion, Info Spek 4×4 & Panjang) untuk meringankan aplikasi.
- **Widget Cuaca Mandiri untuk Launcher Lain (`WeatherWidgetProvider`, `WeatherWidgetConfigActivity`, `widget_weather.xml`):** Mempertahankan dan mengekspor **Widget Cuaca Indonesia & Jepang (`Wakana Cuaca`)** sebagai Android AppWidget asli sehingga bisa langsung dipasang di launcher mana pun (dengan pembaruan otomatis tiap 30 menit, tombol muat ulang, dan pemilih kota dengan pencarian). Tombol cepat pasang/atur kota tersedia di tab **Fitur**.

## 1.9.65 - 2026-12-26
- **Optimasi Performa, Hemat Baterai & Perbaikan Bug (`NetFpsGraphOverlay`, `GameSpaceTab`, `GameSpaceActivity`, `RecorderSettingsActivity`, `StandByActivity`, `DesktopModeScreen`, `ProcessHudSampler`, `HardwareHudSampler`, `WakanaNotificationService`, `WakanaUiAutomation`, `WakanaVoiceService`, `RecentAppsTracker`, `CustomImageStore`):**
  - Menghentikan loop polling latar belakang (`Hz`, `RAM`, jam, status perekam, dan timer StandBy) secara otomatis saat layar di-pause agar lebih hemat CPU & baterai.
  - Melepas `FrameMonitor` dan listener FPS di `GameSpaceActivity` saat pengguna keluar ke game/latar belakang, lalu memasangnya kembali saat `ON_RESUME`.
  - Mengurangi beban alokasi memori & GC pada `ProcessHudSampler` dengan memakai ulang `HashMap` antar tick dan membatasi ukuran cache metadata (`metaCache <= 512`), serta menyimpan cache `BatteryManager` di `HardwareHudSampler` dan `StandByActivity`.
  - Mengompilasi ulang pola `Regex` yang sering dipakai ke konstanta `private val` (termasuk pencarian node UI di `WakanaUiAutomation`, wake-word `WakanaVoiceService`, dan sanitasi nama file di `RecentAppsTracker` & `CustomImageStore`).
  - Memperbaiki teks FPS `"-1.0"` saat data belum tersedia di `NetFpsGraphOverlay` menjadi `"–"`, menambahkan guard `isRecycled` / `maxPx <= 0` pada helper bitmap `WakanaNotificationService`, dan menyeragamkan `ContextCompat.registerReceiver(..., RECEIVER_NOT_EXPORTED)` di `GameSpaceTab` & `GameSpaceActivity`.

## 1.9.64 - 2026-12-23
- **Detail Lengkap RAM, zRAM & Swap di Game Space (`RamDetailsReader`, `RamDetailsCard`, `GameSpaceTab`):** Menambahkan kartu inspeksi memori **on-demand** (hanya membaca saat tombol **`Cek Detail RAM Sekarang`** ditekan, **0% beban latar belakang** saat ditutup). Menampilkan total dan pemakaian dalam **GB & MB** untuk **RAM Fisik** (`MemTotal`, `MemAvailable`, `MemFree`, `Cached`, `Buffers`, `AnonPages`, `Shmem`, `Slab`, `PageTables`, `KernelStack`), **Swap & zRAM** (`SwapTotal/Used/Free`, kapasitas zRAM, RAM fisik terpakai zRAM, rasio kompresi, serta daftar `/proc/swaps` termasuk file RAM Expansion), dan rincian `dumpsys meminfo` (`Used RAM`, `Free RAM`, `Lost RAM`) saat Shizuku/Root aktif.

## 1.9.63 - 2026-12-23
- **Tampilkan Baris `OS` (Sistem & Kernel) di Monitor Proses (`ProcessHudSampler`, `ProcessHudOverlay`):** Menambahkan baris tetap berlabel **`OS`** (`Sistem & Kernel`) di bagian bawah Overlay 3 (pada filter **`Semua`** & **`Bloat/Sys`**) yang menampilkan pemakaian RAM non-APK asli (`system_server`, layanan native/HAL, dan `kernel` dari `dumpsys meminfo`) dalam **MB** beserta **CPU %**, sekaligus menampilkan total RAM terpakai HP di header filter **`Semua`**.

## 1.9.62 - 2026-12-23
- **Perbaiki Perhitungan RAM Monitor Proses (`ProcessHudSampler`, `ProcessHudOverlay`):** Mengganti pembacaan **RSS** (`ps`, yang menghitung ulang library bersama Zygote/ART di setiap aplikasi sehingga total membengkak ke ~7000 MB) menjadi **PSS asli** (`dumpsys meminfo`, `Total PSS by process:`) yang membagi rata memori bersama sehingga sesuai pemakaian RAM asli HP. Label metrik (`PSS` / fallback `RSS`) kini ditampilkan jujur di header dan judul kolom Overlay 3, dengan interval polling lebih ringan (`3 dtk` normal, `5 dtk` saat merekam).

## 1.9.61 - 2026-12-23
- **Hapus Total Widget Bar Atas & Panel Tarik Kiri/Kanan (`LiquidStatusBar`, `LiquidShadeActivity`, `OriginControlCenterOverlay`, `LiquidOsTileCustomizerDialog`, `LiquidOsSystemEngine`):** Menghapus seluruh widget status bar atas di launcher, panel tarik kiri (Notifikasi) & kanan (Quick Settings), Control Center, pengatur tile, serta semua tombol/menu/picker terkait di `IosLauncherActivity`, `IosLauncherWidgets`, `ProSuiteSection`, `GameSpaceActivity`, dan `AndroidManifest.xml` agar sepenuhnya memakai status bar dan panel notifikasi bawaan OS.

## 1.9.60 - 2026-12-23
- **Monitor Proses di Tab `Alat` Menu Bola FPS & Tab `Fitur` (`HudOverlayFeatures`, `FeatureRegistry`, `MainActivity`):** Menambahkan **`Monitor Proses`** (Overlay 3: RAM MB & CPU %) tepat di bawah *Grafik FPS & Net* pada bagian **Alat** di menu bola melayang FPS — lengkap dengan tombol ganti filter cepat (`Semua` / `Bloat` / `App`) dan sakelar ON/OFF, serta panel pengaturan inline (ON/OFF, filter, ukuran, transparansi, reset posisi) di tab **Fitur**.

## 1.9.59 - 2026-12-23
- **Ganti Tab `LiquidOS` Menjadi `Game Space` (`GameSpaceTab`, `MainActivity`, `strings.xml`):** Menghapus seluruh halaman tab `LiquidOS` (termasuk kartu panduan tarik atas, pengaturan status bar, Dual SIM, gaya baterai, dan daftar izin LiquidOS) lalu menggantinya menjadi tab khusus **`Game Space`**. Halaman baru menampilkan telemetri langsung (Hz layar, RAM bebas dalam **MB**, RAM pakai, baterai & suhu), tombol cepat buka konsol Game Space horizontal, kelola **Slot Game**, bersihkan RAM, otomasi saat game dibuka, sakelar cepat semua overlay (termasuk **Overlay 3 Monitor Proses**), dan status izin terkait.

## 1.9.58 - 2026-12-23
- **Mode CFR GPU Aktif Bawaan (`Prefs`, `RecorderSettingsActivity`):** Mengaktifkan stabilisasi frame **CFR via GPU OpenGL** secara bawaan agar ritme rekaman 60 fps lebih stabil di layar 90/120 Hz.
- **Hapus Bar Status Pengganti Atas OS (`OverlayService`, `LiquidOsTab`, `OriginControlCenterOverlay`, `BootReceiver`):** Menghapus `TopEdgeShadeOverlay` beserta tombol **Bar OS: ON/OFF** dan pengaturannya agar status bar bawaan OS tetap dipakai tanpa tumpukan overlay atas.
- **Overlay 3 — Monitor Proses Aplikasi (`ProcessHudOverlay`, `ProcessHudSampler`, `OverlaySettingsActivity`):** Overlay baru bergaya kartu ringkas yang menampilkan proses aplikasi berjalan dengan **RAM dalam angka MB** (bukan persen) dan **CPU (%)** real-time via Shizuku/Root. Mendukung filter **`Semua`**, **`Bloat/Sys`** (bloatware XOS/Transsion berlabel `XOS` & aplikasi sistem `SYS`), dan **`App Sendiri`** (`APP`) — bisa diubah di *Atur Overlay FPS* atau langsung dengan mengetuk overlay. Saat dimatikan, thread pemantauan dan jendela overlay langsung berhenti total tanpa membebani RAM, CPU, GPU, maupun baterai.

## 1.9.57 - 2026-12-22
Perbaikan khusus berdasarkan laporan **`Infinix X697` (MediaTek, Android 11, 120 Hz, `OMX.MTK.VIDEO.ENCODER.AVC`, `1230×540`)**:
- **Prioritaskan Encoder Codec2 (`EncoderProbe`):** Mengutamakan encoder hardware modern **`c2.*`** (seperti `c2.mtk.avc.encoder` bila tersedia) dibanding **`OMX.*`** lama, dan menampilkan daftar *Encoder tersedia* di laporan rekaman.
- **Perataan Makroblok 16 px untuk `OMX.*` (`ScreenRecorder`):** Memilih ukuran kelipatan **16 px** terlebih dahulu untuk encoder `OMX.*` lama (misal `1230×540` → `1216×528`) agar tidak terkena beban *stride/crop* internal `OMX.MTK.VIDEO.ENCODER.AVC`.
- **Pengukuran FPS Aktif yang Akurat (`ScreenRecorder`):** Menambahkan hitungan `~XX.X fps aktif` (di luar jeda mulai & rotasi orientasi) pada *Laporan rekaman*.

## 1.9.56 - 2026-12-22
Audit menyeluruh jalur rekaman & pemantauan sistem + **kembalikan animasi bintang rekaman agar mulus**:
- **Animasi Bintang Bola Melayang (`FpsBubbleView`):** Mengembalikan interval animasi bintang RGB saat merekam dari `120 ms` kembali ke **`60 ms`** agar kembali halus dan tidak patah-patah.
- **Penulisan Muxer Asinkron (`SegmentRotator`, `ScreenRecorder`):** Memindahkan proses `MediaMuxer.writeSampleData()` dan rotasi segmen ke thread khusus **`wk-rec-mux`** (dengan pool buffer `64` sampel) agar jeda tulis penyimpanan/SAF tidak lagi menahan `wk-rec-video` (`MediaCodec.dequeueOutputBuffer()`) yang memicu backpressure dan drop FPS ke 45–50 fps.
- **Pangkas Badai `dumpsys` Saat Rekam (`FrameMonitor`, `TimeStatsDetector`):** Memakai pelacakan foreground Aksesibilitas tanpa `dumpsys window`/`activity` saat merekam, serta memberi jeda *cooldown* (`15–30 dtk`) untuk detektor `SurfaceFlinger`/`gfxinfo` yang gagal pada layar video (`SurfaceView`) agar tidak terus mengunci `mStateLock` SurfaceFlinger tiap detik.
- **Optimasi Tambahan (`WifiLowLatencyEngine`, `DynamicIslandView`):** Menyimpan cache hasil refleksi `isLowLatencyLockSupported` (sebelumnya dipanggil tiap detik) dan melewati `invalidate()` berulang di Dynamic Island bila angka FPS tidak berubah atau tidak tampil.
- **Diagnostik Laporan Rekaman (`ScreenRecorder`):** Menambahkan info jeda frame maks, waktu tulis mux maks, kedalaman antrean video maks, dan daftar komponen/filter aktif (termasuk `nightShift`/`extraDim`) ke *Laporan rekaman* untuk memudahkan pelacakan batas hardware/OEM.

## 1.9.55 - 2026-12-22
Warna **`#PWR` adaptif di Monitor Hardware** dan **pangkas beban penyebab FPS mentok ~50 fps saat merekam**:
- **Warna `#PWR` Hijau / Putih (`HardwareHudSampler`, `HardwareHudOverlay`):** Angka daya `#PWR` kini berwarna **hijau** saat arus baterai bersih **bertambah (mengisi)** dan **putih biasa** saat **berkurang (dipakai)**, termasuk ketika sedang dicas tapi beban berat membuat arus turun negatif.
- **Pangkas 120–160 Fork Shell/Detik (`HardwareHudSampler`):** Mengganti seluruh `$(cat ...)` di skrip monitoring CPU/GPU/thermal dengan `read` bawaan shell (tanpa fork subshell), menyimpan cache topologi core & path sensor suhu CPU, serta menjarangkan polling saat merekam layar (`2000 ms`).
- **Hapus Rebutan VPU di `ScreenRecorder`:** Menghentikan paksaan `KEY_PRIORITY = 0` dan `KEY_OPERATING_RATE = 90` pada rekaman `≤60 fps` agar encoder tidak mencekik decoder hardware YouTube/Cloud Gaming maupun memicu limit termal ~50 fps, serta mengatur `KEY_MAX_B_FRAMES = 0` (Android 10+).
- **Kurangi Beban Background Saat Rekam (`DynamicIslandController`, `LatencyDetector`, `FrameMonitor`, `FpsBubbleView`):** Melewati pengecekan `dumpsys display`/`media_projection` saat perekam sendiri aktif, menjarangkan pemindaian ulang layer SurfaceFlinger (`30 dtk`, maks 6 kandidat & berhenti dini), menjaga interval minimum FPS monitor `1000 ms` saat merekam, dan memperlambat animasi bintang RGB bola (`120 ms`).

## 1.9.54 - 2026-12-22
Audit lanjutan jalur rekaman layar 60 fps (`CfrSurfacePacer` & `ScreenRecorder`):
- **Hapus Spin CPU 100% di Awal CFR GL (`CfrSurfacePacer`):** Menambahkan tunggu aman (`wait`) sebelum frame pertama masuk dari `VirtualDisplay` agar tidak langsung memanaskan CPU saat mulai merekam.
- **Termal Encoder Lebih Adem (`ScreenRecorder`):** Menurunkan headroom `KEY_OPERATING_RATE` dari `120` menjadi `90` fps (bila didukung) untuk rekaman ≤60 fps agar VPU bersama tetap adem saat decode YouTube/Cloud Gaming bersamaan.
- **FPS Rata-Rata di Laporan Rekaman (`ScreenRecorder`):** Menambahkan hitungan `(~XX.X fps rata-rata)` pada laporan akhir rekaman agar mudah mengecek FPS hasil rekam asli di perangkat.

## 1.9.53 - 2026-12-22
Perbaikan **bug rekaman & performa FPS turun di bawah 60 fps** saat merekam video YouTube 60 fps maupun main Cloud Gaming:
- **Hapus Pemotongan Frame Ketat (`KEY_MAX_FPS_TO_ENCODER`) di `ScreenRecorder`:** Sebelumnya `GraphicBufferSource` membuang paksa frame yang datang sedikit lebih cepat akibat jitter decode video / WebRTC atau pulldown 3:2 di layar 90/120 Hz sehingga rekaman 60 fps ikut jatuh ke 30–48 fps.
- **Headroom Clock Encoder (`KEY_OPERATING_RATE`):** Menaikkan target clock encoder hardware (`120` / `90` fps bila didukung) agar tidak terjadi backpressure saat HP menjalankan decode video YouTube/Cloud Gaming bersamaan dengan encode rekaman.
- **Coba FPS Pilihan Terlebih Dahulu (`ScreenRecorder`):** Tidak lagi langsung menurunkan 60 fps ke 45/30 fps hanya karena tabel CTS konservatif pada layar tinggi (`1080×2400` dll.).
- **Pacing CFR OpenGL Anti-Jitter (`CfrSurfacePacer`):** Menambahkan toleransi burst 36% terkunci pada grid interval dan kompensasi slack timer Android agar video 60 fps di layar 60/90/120 Hz tetap mulus 60 fps.

## 1.9.52 - 2026-12-22
Meningkatkan tombol Power Off di bar Quick Settings menjadi **Master Power Off** untuk menghentikan seluruh layanan latar belakang & komponen melayang secara bersih:
- **Pengendali Shutdown Terpusat (`MasterPowerController`):** Menghentikan bersih seluruh layanan (`OverlayService`, `WakanaVoiceService`, `RecorderService`, `FirewallVpnService`), seluruh overlay melayang (Bola Melayang, Dynamic Island, Bar OS & Tarik Atas, HUD Monitor/Grafik, Auto Tap, Terjemah Game, Bilah Jendela Mengambang, Lapisan Night Shift/Redup/Tetap Menyala), sensor goyangan, Audio Boost DSP, Wi-Fi Low-Latency, Timer Fokus, Suara Latar, Senter/SOS, serta mengembalikan status bar bawaan OS bila Shizuku/Root aktif.
- **Dialog Konfirmasi Komponen Aktif (`OriginControlCenterOverlay`):** Tombol daya merah kini menampilkan daftar layanan dan komponen melayang yang sedang berjalan sebelum dimatikan total agar tidak tertekan tanpa sengaja.
- **Sinkronisasi `OverlayService` & `ProFeaturesEngine`:** Tombol *Hentikan* pada notifikasi overlay turut membersihkan seluruh preferensi modul overlay (termasuk tarik tepi atas, tint layar, audio boost, dan sensor goyangan) serta mematikan seluruh task aktif di `ProFeaturesEngine`.

## 1.9.51 - 2026-12-22
Menambahkan **tombol Power Off** pada bar Quick Settings agar mati sepenuhnya:
- **Tombol OFF Merah di Bar Quick Settings (`OriginControlCenterOverlay`):** Menambahkan tombol ikon daya bundar **`48.dp`** berwarna merah kaca di kanan baris bawah Quick Settings untuk langsung mematikan seluruh bar Quick Settings & overlay tepi atas lalu menutup panel.
- **Shutdown Total Pengganti Bar OS (`LiquidOsSystemEngine`):** Memperbaiki `setReplaceSystemBarMode(false)` agar turut mematikan `liquidGlobalShadeEnabled` (menghapus `TopEdgeShadeOverlay` sepenuhnya) sekaligus mengembalikan status bar bawaan OS bila Shizuku/Root aktif; mengetuk `Bar OS: ON` juga ikut mematikan dan menutup panel.

## 1.9.50 - 2026-12-21
Perbaikan **wallpaper HD tajam** dan **bilah kontrol jendela mengambang super ramping**:
- **Wallpaper Tidak Burem Lagi (`CustomImageStore`, `ImageCropDialog`, `IosLauncherActivity`, `IosLauncherWidgets`):** Menaikkan batas resolusi dari `1800 px` menjadi **`3200–4096 px`** (JPEG kualitas **`98`**) beserta `FilterQuality.High` agar wallpaper tampil tajam setara launcher bawaan HP di layar 1080p maupun QHD+. (Pilih ulang / crop ulang wallpaper sekali agar tersimpan dalam kualitas HD baru.)
- **Bilah Kontrol Jendela Mengambang Ramping (`FreeformControlBarOverlay`):** Menghapus label nama aplikasi yang boros ruang pada bilah kontrol melayang dan menggantinya dengan kapsul mikro **`⋮ [⇄] [—] [□] [✕]`** (`~27 dp` tinggi, jauh lebih sempit & tidak menutupi layar).

## 1.9.49 - 2026-12-21
Pengecilan **ukuran jendela mengambang (Freeform / Pop-Up) ~50%** agar ringkas ala Samsung One UI:
- **Preset & Mode Multi Lebih Kecil (`FreeformWindowLauncher`, `Prefs`, `DesktopWorkspace`, `ProSuiteSection`):** Memperkecil seluruh preset `Mini / Kecil / Sedang / Besar` (baik horizontal maupun vertikal di layar potret/landscape), menurunkan batas minimum kustom ke **`84 × 96 dp`** (bawaan `148 × 186 dp`), serta memperkecil skala mode multi-aplikasi & tinggi minimum DeX.

## 1.9.48 - 2026-12-21
Perbaikan **bug crop wallpaper yang ketarik/melar (`ImageCropDialog`):**
- **Rasio Asli Tanpa Melar (`requiredSize` + `ContentScale.Crop`):** Memperbaiki penyebab gambar tertarik penuh ke dalam bingkai (`Modifier.size` sebelumnya dipaksa mengecil ke ukuran bingkai oleh Compose + `ContentScale.FillBounds`). Sekarang foto tampil sesuai rasio aslinya 100%.
- **Jendela Potong Nyata + Masker Gelap di Luar:** Bagian foto di luar bingkai kini diredupkan sebagai pratinjau area yang terpotong, lengkap dengan garis sepertiga, siku putih sudut bingkai, serta geser/cubit 1:1 tepat mengikuti jari sehingga hasil simpan sesuai persis dengan bagian yang dipilih.

## 1.9.47 - 2026-12-21
Perbaikan **blur nyata (Gaussian & Cross-Window Blur)** di belakang panel **Quick Settings** dan **Notifikasi**:
- **Blur Wallpaper + Ikon di Launcher (`IosLauncherActivity`, `IosLauncherWidgets`):** Memindahkan `Modifier.blur(36.dp)` agar membungkus seluruh wallpaper (bukan hanya ikon) sehingga wallpaper terang dan ikon beranda benar-benar ikut nge-blur lembut di belakang panel Quick Settings & Notifikasi.
- **Blur Kuat Lintas Aplikasi (`LiquidShadeActivity`):** Mengaktifkan format jendela transparan penuh, menaikkan radius blur menyesuaikan kepadatan layar (`96–180 px` dengan `FLAG_BLUR_BEHIND` + `setBackgroundBlurRadius`), serta memantau dukungan blur perangkat secara langsung (`isCrossWindowBlurEnabled`).
- **Fallback Kaca Buram Otomatis (`OriginControlCenterOverlay`, `TopEdgeShadeOverlay`):** Saat perangkat/hemat daya mematikan blur sistem (atau Android < 12), latar panel otomatis memakai lapisan kaca buram pekat halus agar tetap rapi dan tidak terlihat tembus tajam; bilah atas pengganti OS juga disempurnakan lebih kaca buram.

## 1.9.46 - 2026-12-21
Mengembalikan lapisan gelap latar **hanya di dalam aplikasi utama** (`MonochromeComponents`), sementara **wallpaper Launcher & Live Wallpaper Desktop** tetap tampil terang sesuai foto aslinya (`0%` lapisan gelap).

## 1.9.45 - 2026-12-21
Perbaikan **kecerahan asli wallpaper foto** tanpa lapisan gelap bawaan:
- **Wallpaper Launcher & Aplikasi (`IosLauncherWidgets`, `MonochromeComponents`):** Menghapus lapisan gradasi hitam (`scrim` 32–68%) di atas wallpaper galeri maupun wallpaper bawaan sehingga warna dan tingkat terang foto tampil persis sesuai aslinya.
- **Live Wallpaper Desktop (`DesktopLiveWallpaper`, `Prefs`):** Mengubah bawaan gelap latar menjadi **0%** dan menghapus tambahan gelap otomatis pada bagian atas/bawah agar sesuai persis dengan pilihan pengguna.
- **Ikon Status Bar Adaptif (`OriginOs7Material`):** Menyesuaikan ambang kecerahan bagian atas (`0.72` → `0.56`) supaya foto terang otomatis menampilkan ikon/teks gelap yang jelas.

## 1.9.44 - 2026-12-21
Pemisahan penuh **Panel Notifikasi (Kiri)** dan **Quick Settings / Control Center (Kanan)** tanpa bilah tab gabungan:
- **Dua Panel Terpisah (`OriginControlCenterOverlay`):** Menghapus bilah pil gabungan `[Quick Settings | Notifikasi]` dan menggantinya dengan header khusus tiap panel, indikator **2 titik spasial** tipis (kiri = Notifikasi, kanan = Quick Settings), serta tombol ikon pintas bulat di pojok kanan atas untuk berpindah cepat.
- **Geser Horizontal & Scroll Lancar:** Geser layar **ke kiri** dari Notifikasi untuk membuka Quick Settings, atau **ke kanan** dari Quick Settings untuk kembali ke Notifikasi dengan animasi geser halus; daftar notifikasi kini dapat digulir vertikal penuh.
- **Split 50/50 Status Bar (`TopEdgeShadeOverlay`, `LiquidStatusBar`, `LiquidOsTab`):** Mengetuk atau menarik **setengah kiri** status bar atas selalu membuka **Notifikasi**, dan **setengah kanan** selalu membuka **Quick Settings**.

## 1.9.43 - 2026-12-21
Penataan ulang layout **OriginOS 7 × Android 17 Bento Liquid Glass** pada Control Center:
- **Bento Deck Simetris (`156 dp`):** Kolom kiri berisi kartu kaca **Wi-Fi & Bluetooth** bertumpuk (*shape-morphing* dengan sekat chevron), sejajar sempurna dengan 2 **slider vertikal kapsul kaca** di kanan (**Kecerahan** & **Volume**, isi kaca putih mutiara dari bawah ke atas, `%` di atas, ikon kontras otomatis di bawah).
- **Grid 4 Kolom Rapi + Strip Mode Daya:** **Ultra Power** & **Data Saver** tampil menonjol sebagai 2 pil lebar di bawah Bento Deck, sementara seluruh tombol cepat lainnya tersusun rapi **4 kolom** dalam satu wadah kaca buram (*squircle* saat mati ↔ *lingkaran penuh putih mutiara* saat aktif).

## 1.9.42 - 2026-12-21
Peningkatan **Auto-HUD Monitor Game Space Slot**:
- **Otomatis Muncul dari Mana Saja (`Prefs`, `GameSpaceManager`, `IosLauncherManager`, `WakanaAccessibilityService`):** Mengubah bawaan **Auto-tampil HUD Monitor** menjadi **aktif** (`true`). Begitu sebuah aplikasi sudah ditambahkan ke **Game Space Slot**, **HUD Monitor** dan **Overlay FPS** langsung muncul otomatis setiap kali aplikasi tersebut dibuka — baik dari dalam **Game Space**, dari **LiquidOS / iOS Launcher**, maupun dari **Beranda/drawer bawaan HP** (via layanan Aksesibilitas).

## 1.9.41 - 2026-12-21
Pembaruan besar **Android 17 Expressive Liquid Glass** & **Pengganti Status Bar + Tarik Tepi Atas Bawaan OS**:
- **Tombol ON/OFF Langsung & Pengganti Status Bar OS (`TopEdgeShadeOverlay`, `LiquidOsSystemEngine`, `LiquidOsTab`, `BootReceiver`):** Menambahkan tombol besar 1-ketuk **`Aktifkan Pengganti Bar OS`** (plus tombol cepat **`Bar OS: ON/OFF`** di dalam Control Center). Saat aktif, tepi paling atas menampilkan **bar kaca LiquidOS live** (jam tabular, lencana jumlah notifikasi, jaringan, kapsul baterai) yang dapat diketuk atau ditarik turun di aplikasi mana pun, sekaligus menyembunyikan status bar asli dan menutup shade bawaan lewat **Shizuku/Root** (otomatis dikembalikan bersih saat dimatikan).
- **Redesign Control Center Bergaya Android 17 Expressive + Full Liquid Glass (`OriginControlCenterOverlay`):** Header jam besar + tanggal + tombol bulat kaca, **slider kapsul tebal `56 dp`** untuk **Kecerahan & Volume** (tanpa garis tipis/titik thumb, isi kaca putih mutiara dinamis dengan ikon kontras otomatis), pil hero **Wi-Fi / Bluetooth** dengan garis pemisah chevron, serta grid **2 kolom** *shape-morphing* (**squircle** saat mati ↔ **kapsul penuh putih mutiara** saat aktif).

## 1.9.40 - 2026-12-21
Penambahan **Game Space Slot (Wajib Horizontal)** bergaya **Full Liquid Glass**:
- **Hanya Game Pilihanmu (`GameSpaceActivity`, `GameSpaceManager`, `GameSpaceDialogs`):** Beranda **Game Space** terkunci **landscape/horizontal** (`sensorLandscape`) dan hanya menampilkan game yang kamu tambahkan sendiri lewat tombol **`+ Tambah Game`** (bisa cari & hapus kapan saja).
- **Overlay Otomatis Muncul (`WakanaAccessibilityService`, `OverlayService`):** Setiap kali membuka **Game Space** atau game yang ada di dalam slot (termasuk bila dibuka dari luar lewat layanan Aksesibilitas), bola **Overlay FPS** otomatis aktif & tampil (dengan opsi ikut menyalakan **HUD Monitor**, **Wi-Fi Low-Latency**, dan **Bersihkan RAM** saat game dibuka).
- **Pintasan Cepat:** Tersedia tombol **`Buka Game Space (Horizontal)`** di tab **`LiquidOS`** serta tile **`Game Space`** langsung di **Control Center**.

## 1.9.39 - 2026-12-21
Peningkatan **Kontrol Penuh Shizuku / Root (1-Ketuk ON/OFF)** pada seluruh tombol **LiquidOS Control Center**:
- **Semua Toggle Langsung Hidup/Mati (`LiquidOsSystemEngine`, `OriginControlCenterOverlay`):** Ketuk sekali untuk langsung mengaktifkan/mematikan **Wi-Fi**, **Bluetooth**, **Data Seluler**, **Mode Pesawat**, **Auto Terang**, **Rotasi Otomatis**, **Jangan Ganggu (DND)**, **Mode Gelap**, **Hemat Baterai OS**, **USB Debugging**, **Wireless ADB**, **Private DNS**, serta **Slider Kecerahan Sistem** langsung lewat **Shizuku / Root** tanpa membuka halaman Setelan (tahan lama atau ketuk panah untuk buka Setelan lengkap).
- **Tile Baru `Bar Penuh` (`immersive_bar`):** Menyembunyikan status bar bawaan Android (`policy_control`) lewat Shizuku / Root jika didukung ROM perangkat.

## 1.9.38 - 2026-12-21
Penambahan **Tarik dari Atas (System-Wide Pull-Down)** agar **Control Center & Notifikasi Full Liquid Glass** bisa langsung ditarik dari tepi atas layar di aplikasi mana saja (tanpa masuk Launcher):
- **Area Tarik Tepi Atas (`TopEdgeShadeOverlay`, `OverlayService`):** Overlay ringan di tepi paling atas layar dengan gestur *swipe-down* (`Kiri/Kanan` — kiri Notifikasi, kanan Control Center; `Penuh`; atau `Kanan Saja`), garis pegangan putih halus opsional, dan tinggi area tarik `16–52 dp`.
- **Panel Kaca Transparan Global (`LiquidShadeActivity`, `Theme.Wakana.ShadeOverlay`):** Membuka langsung `OriginControlCenterOverlay` (25 tile, slider Kecerahan & Volume, grup Notifikasi + Clear All) dan `OriginLockScreenDialog` tepat di atas aplikasi yang sedang aktif dengan efek **blur latar langsung** (Android 12+).

## 1.9.37 - 2026-12-20
Penambahan **Navbar Baru Full Liquid Glass (5 Tab)** dan tab khusus **`LiquidOS`** agar aktivasi jadi 1 ketukan:
- **Navbar Full Liquid Glass 5 Tab (`MainActivity`, `MainViewModel`, `strings.xml`):** Menambahkan tab **`LiquidOS`** tepat di samping **`Beranda`** (`Beranda · LiquidOS · Fitur · Launcher · Profil`) dengan kapsul kaca transparan, bingkai *hairline* putih halus, indikator aktif putih mutiara dengan ikon gelap kontras, serta penyesuaian `NavigationRail` layar lebar.
- **Tab Khusus `LiquidOS` (`LiquidOsTab`, `IosLauncherManager`, `IosLauncherActivity`):** Satu tombol **`Aktifkan & Buka LiquidOS`** langsung menyalakan tema, Status Bar, ikon kaca, dan wallpaper Full Liquid Glass sekaligus membuka pratinjau. Tersedia pintasan 1 ketukan ke **`Control Center`**, **`Notifikasi`**, dan **`Layar Kunci`**, panduan singkat 3 langkah, pengatur gaya baterai / Dual SIM / kecepatan jaringan / 25 tile kustom, serta status izin Notifikasi, Shizuku, dan Root.

## 1.9.36 - 2026-12-20
Penyempurnaan visual menyeluruh ke gaya **Full Liquid Glass** yang jernih, bersih, dan menyatu (tanpa warna neon atau latar buram pekat):
- **Control Center & Notifikasi Tembus Pandang (`OriginControlCenterOverlay`):** Mengganti latar biru gelap pekat menjadi *frost* tipis transparan dengan blur latar **24 dp** (Android 12+) agar wallpaper rumah terlihat jelas di baliknya. Pil **Wi-Fi**, **Bluetooth**, dan *tile* aktif tampil putih mutiara (*pearl-white*) dengan ikon gelap kontras; *tile* nonaktif, slider **Kecerahan & Volume**, dan grup notifikasi memakai kaca bening dengan bingkai *hairline* putih halus (`0.8–0.85 dp`).
- **Material, Status Bar, Widget, Ikon, Dock & Layar Kunci (`OriginOs7Material`, `LiquidStatusBar`, `IosLauncherWidgets`, `IosIconRenderer`, `IosLauncherActivity`, `OriginLockScreenDialog`, `LiquidOsTileCustomizerDialog`):** Menyeragamkan seluruh elemen tema ke estetika kaca optik bening perak/putih (*specular sheen* halus dan *hairline rim* putih vertikal) agar seluruh antarmuka terasa kohesif dan ringan dipandang.

## 1.9.35 - 2026-12-20
Pembaruan besar **LiquidOS — System UI Project** (terinspirasi **OriginOS 7**, arsitektur 2 lapis: Launcher UI + Shizuku/ADB/Root):
- **Status Bar LiquidOS (`LiquidStatusBar`):** Jam tabular modern, indikator **Dual SIM**, level sinyal **Wi-Fi**, ikon **Bluetooth**, lencana jumlah **notifikasi aktif** (ketuk langsung buka tab Notifikasi), indikator **kecepatan jaringan live**, serta **Baterai OriginOS** dengan 3 gaya (**Kapsul**, **Persentase**, **Kompak**) dan animasi *charging pulse*. Warna otomatis menyesuaikan wallpaper.
- **Panel Notifikasi Grup Transparan (`OriginControlCenterOverlay`):** Kartu notifikasi *rounded* dengan *glass highlight*, **pengelompokan per aplikasi** (*expand/collapse*), pemisah *hairline*, tombol **Clear All**, hapus per grup/item, animasi *slide-down*, dan dukungan mode **Sembunyikan (Privasi)**.
- **Control Center LiquidOS + 25 Tile Kustom (`LiquidOsSystemEngine`, `LiquidOsTileCustomizerDialog`):** Pil hero **Wi-Fi** & **Bluetooth** yang dapat diperluas, **2 slider bercahaya** (**Kecerahan** & **Volume**), serta grid dinamis yang bisa **dipilih tampil/sembunyi & diurutkan sendiri** (`Atur Tile`). Mencakup **Ultra Power** (60 Hz ekstrem + *whitelist* aplikasi pilihan via `UltraPowerAppPickerDialog`), **Data Saver** (60 Hz ringan, semua aplikasi tetap aktif), Data Seluler, Mode Pesawat, Senter, Auto Terang, Rotasi, Jangan Ganggu (DND), Screen Cast, Wireless Display, Shizuku, Firewall, VPN, Private DNS, Mode Gelap, Developer Options, USB Debugging, Wireless Debugging, Aksesibilitas, Sembunyikan, Watchdog (monitor CPU/RAM/Suhu/FPS + Bersih RAM), StandBy, Layar Kunci, dan Hemat Sistem.

## 1.9.34 - 2026-12-20
Penambahan tema & pengalaman sistem **OriginOS 7 — Android 17** berbasis **Dynamic Translucent Material** dan **Dynamic Glow**:
- **Material & Ikon OriginOS 7 (`OriginOs7Material`, `IosIconRenderer`, `IosLauncherWidgets`, `IosLauncherManager`):** Menambahkan tema ke-4 **`OriginOS 7`**, gaya ikon glossy transparan (`STYLE_ORIGIN_OS`), wallpaper aurora minimalis dengan efek kedalaman berlapis (`presetIndex = 9`), Dock kaca bercahaya adaptif, serta **Widget Jam Transparan OriginOS 7** dengan pil tanggal & cuaca live.
- **Warna Adaptif Mengikuti Wallpaper (`WallpaperAccentExtractor`):** Menghitung aksen warna & tingkat kecerahan wallpaper (termasuk gambar galeri kustom) agar warna ikon status bar dan efek *Dynamic Glow* otomatis menyesuaikan latar belakang.
- **Control Center & Panel Notifikasi Transparan (`OriginControlCenterOverlay`, `WakanaNotificationService`):** Panel *glassmorphism* dengan efek blur latar belakang (Android 12+), tab **`Control Center`** (pil **Wi-Fi** & **Bluetooth** membulat, **slider kecerahan modern**, Senter, Firewall, Rekam, Rotasi, StandBy, Layar Kunci) dan tab **`Notifikasi`** berisi kartu transparan ramah privasi.
- **Mode Layar Kunci OriginOS 7 (`OriginLockScreenDialog`):** Jam besar bercahaya dengan efek kedalaman wallpaper (*depth effect*), widget tanggal & cuaca live, pintasan cepat Senter/Kamera, dan gestur geser/ketuk ke atas untuk membuka kunci.
- **Animasi Sistem Lebih Halus (`IosLauncherActivity`):** Transisi halaman `HorizontalPager` dengan efek *scale/parallax/fade* halus serta respons sentuhan *spring* pada ikon aplikasi dan panel.

## 1.9.33 - 2026-12-20
Pembaruan besar **Wallpaper & Widget Foto Bersih**, **Pemilih Semua File & Folder**, serta **Pintasan Workspace DeX**:
- **Pintasan Workspace di Desktop & Taskbar DeX (`DesktopWorkspace`, `DesktopWorkspaceDialog`, `DesktopModeScreen`):** Sematkan preset Workspace ke **Desktop** maupun **Taskbar** DeX agar seluruh aplikasi terbuka dalam 1 ketukan tanpa membuka dialog.
- **Crop Manual Wallpaper & Widget (`ImageCropDialog`, `CustomImageStore`):** Saat mengganti wallpaper (atau ketuk **Crop Ulang Wallpaper**), kini muncul editor crop manual dengan *pinch-to-zoom*, geser posisi, serta pilihan rasio `HP (9:19)`, `DeX (16:9)`, `Kotak`, dan `Asli`.
- **Widget Foto Bersih — Bisa Banyak Sekaligus (`CleanPhotoWidgetStore`, `CleanPhotoGlassWidget`, `CleanPhotoViewerDialog`):** Tambah hingga **12 widget foto bersih** (tanpa teks atau tombol *Ganti*), masing-masing punya foto, crop, mode **Crop Penuh / Utuh Semua**, serta ukuran **4×4, 4×6, 6×4, 2×2, atau Penuh**. Ketuk sekali untuk melihat foto layar penuh (ketuk bebas untuk kembali, tekan ikon kecil di pojok untuk toggle Fit/Crop), tahan lama untuk mengatur/mengganti/crop ulang.
- **Pemilih Semua File & Folder Tanpa Izin Penyimpanan (`ImageSourcePickerDialog`):** Saat memilih foto untuk wallpaper maupun widget foto, kini tersedia pilihan **Semua File & Folder (`OpenDocument`)** agar foto yang tidak masuk Galeri (misal folder Download, Telegram, Discord, `.nomedia`, SD card) tetap mudah dicari, di samping pilihan cepat **Galeri Foto**.

## 1.9.32 - 2026-12-20
Penambahan **Preset Workspace Multi-Jendela Mode DeX** (1 ketuk buka banyak aplikasi sekaligus dengan posisi rapi):
- **Simpan & Buka 1–5 Aplikasi Sekaligus (`DesktopWorkspace`, `Prefs`):** Simpan hingga 12 preset kombinasi aplikasi (mis. *Nonton + Chat*, *Kerja*, *Riset*, *Gaming*) dengan pilihan tata letak **Kiri–Kanan**, **Fokus (65/35)**, **Tumpuk Rapi**, maupun **Kustom** (atur X, Y, Lebar, Tinggi tiap jendela tanpa menutupi taskbar DeX).
- **Miniatur Pratinjau & Akses Cepat DeX (`DesktopWorkspaceDialog`, `DesktopModeScreen`):** Tersedia langsung dari ikon **Workspace** di taskbar DeX, menu Mulai, serta menu tekan-lama area desktop, lengkap dengan pratinjau visual susunan jendela dan tombol tukar urutan aplikasi utama.

## 1.9.31 - 2026-12-20
Perombakan **Dashboard Overlay FPS** agar lebih rapi, lapang, dan mudah dijangkau (tab **Aksi / Aksesibilitas** tetap utuh):
- **Navbar Pill 5 Tab (`Feature`, `OverlayMenu`, `OverlayController`):** Memperbarui navigasi bawah menjadi 5 tab sejajar **`Aksi`**, **`Layar`**, **`Alat`**, **`Suara`**, dan **`Info`** dengan lebar menu diperlega (`276 dp`, target sentuh ≥ 55×52 dp).
- **Header Ringkas Live FPS (`OverlayMenu`):** Menambahkan bilah atas dengan indikator FPS langsung (titik status + angka FPS), nama tab aktif, serta pintasan bulat **`App`** & **`Sembunyi`**.
- **Tab `Layar` Lebih Bersih & Tab Baru `Alat` (`OverlayMenu`, `RefreshRateFeature`, `HudOverlayFeatures`, `LowLatencyFeature`, `AutoTapFeature`, `GameTranslateFeature`, `WakanaAssistantFeature`):** Memindahkan 6 alat overlay/gaming/AI ke tab **`Alat`** dalam grup kartu **Overlay HUD** dan **Utilitas Game & AI**, serta merapikan **`Layar`** menjadi kartu Kecerahan + Refresh Rate diikuti baris tombol cepat **1×4** simetris (`Rotasi`, `Auto FPS`, `Firewall`, `Rekam`), Night Shift, dan StandBy.
- **Kartu Kaca `Suara` & Hero Live FPS `Info` (`AudioBoostFeature`, `InfoPanelView`):** Membungkus setiap kontrol suara dalam kartu Liquid Glass rapi dan menambahkan kartu hero FPS + badge Hz langsung di bagian atas tab **`Info`**.

## 1.9.30 - 2026-12-20
Perbaikan menyeluruh **Perekam Layar** (performa/FPS, rotasi portrait→horizontal tajam), **Deteksi scrcpy/Mirroring**, dan fitur **Titik Indikator Rekam Selalu Aktif**:
- **Anti Berat & FPS Stabil (`ScreenRecorder`, `CfrSurfacePacer`, `SegmentRotator`, `MediaSegmentSink`, `EncoderProbe`):** Menghentikan alokasi `ByteArray` per frame dengan `SamplePool` (mencegah lag GC), menambah prioritas encoder hardware real-time (`KEY_PRIORITY`, `KEY_OPERATING_RATE`), mengurangi `KEY_REPEAT_PREVIOUS_FRAME_AFTER` (100 ms → 1 detik), menaikkan prioritas thread video/audio, memangkas polling audio/SAF `freeBytes`, meranking encoder hardware terbaik, serta memperbaiki *busy-loop drift* dan penghematan wake-up idle di `CfrSurfacePacer`.
- **Rotasi Portrait ↔ Horizontal Tajam Tanpa Burik (`ScreenRecorder`, `MediaSegmentSink`, `AvSync`):** Menggunakan alignment encoder asli (tidak memotong paksa `1080 → 1072`) dan otomatis mengubah ukuran `VirtualDisplay` + mengganti segmen encoder dengan `AvSync` baru saat HP diputar berdiri ↔ mendatar (bekerja di Android 8–16 termasuk aturan 1 `VirtualDisplay` di Android 14+).
- **Titik Indikator Rekam Selalu Aktif (`Prefs`, `DynamicIslandView`, `OverlaySettingsActivity`):** Opsi baru agar titik indikator di Dynamic Island bisa terus menyala meski tidak sedang merekam atau mirroring.
- **Deteksi `scrcpy` & Script Mirroring (`ScreenMirrorDetector`, `DynamicIslandController`):** Menambahkan pemeriksaan kategori layar presentasi serta deteksi ringan lewat Shizuku/Root (`ps` + `dumpsys display` + `dumpsys media_projection`) khusus saat Dynamic Island aktif di **Mode HP**.

## 1.9.29 - 2026-12-18
Perbaikan **Wajib Horizontal Semua Aplikasi** & **Anti-Zoom Jendela Mengambang (Freeform)**:
- **Wajib Horizontal (`FreeformWindowLauncher`, `Prefs`, `IosLauncherActivity`):** Semua aplikasi & game yang dibuka lewat Jendela Mengambang kini dipaksa mendatar (**horizontal / landscape**), serta saat masuk **Mode DeX** otomatis menerapkan `wm set-ignore-orientation-request true` lewat Shizuku/Root (dan otomatis dikembalikan ke `false` saat kembali ke **Mode HP**).
- **Ukuran Anti-Zoom Tampil Utuh (`FreeformWindowLauncher`, `ProSuiteSection`):** Memperbesar proporsi *viewport* horizontal (`~56–80% W` di Mode DeX / `~86–97% W` di layar berdiri) agar Android tidak mengecilkan *area layout* di bawah DPI sistem—isi aplikasi tampil utuh tanpa terlihat ter-zoom/terpotong sambil tetap mengambang rapi.

## 1.9.28 - 2026-12-18
Perbaikan **Jendela Mengambang (Freeform)** agar otomatis menyesuaikan rasio vertikal/horizontal & dilengkapi bilah kontrol ala Windows:
- **Deteksi Otomatis Apk Vertikal vs Game Horizontal (`FreeformWindowLauncher`, `Prefs`):** Membaca orientasi `ActivityInfo.screenOrientation` serta kategori game (`CATEGORY_GAME`). Aplikasi biasa tampil ramping **vertikal**, sedangkan game/video horizontal otomatis membuka jendela lebar **16:9** yang tetap ringkas dan tidak memakan layar (bisa diubah manual lewat tombol **`⇄`** per aplikasi).
- **Bilah Kontrol Geser ala Windows (`FreeformControlBarOverlay`):** Bilah melayang ringan yang bisa digeser berisi **`⇄`** (ubah bentuk Vertikal ↔ Horizontal), **`—`** (perkecil & tetap jalan di latar belakang lewat chip pemulih), **`□` / `❐`** (layar penuh ↔ mengambang), dan **`✕`** (tutup aplikasi).
- **Dynamic Island Khusus Mode HP (`DynamicIslandController`):** Dynamic Island iPhone kini hanya berjalan saat di **Mode HP** dan otomatis disembunyikan serta dijeda (hemat CPU & baterai) selama **Mode DeX** aktif.

## 1.9.27 - 2026-12-18
Penambahan **Mode Desktop Horizontal (ala Samsung DeX / Windows 11)** dan **Live Wallpaper Folder Hemat Daya (RAM/CPU/Baterai)** di dalam Launcher:
- **Mode DeX & Mode HP dengan 1 Tombol (`DesktopModeScreen`, `IosLauncherActivity`, `Prefs`):** Aktif/nonaktif kini murni memakai tombol langsung tanpa auto-rotasi — tekan tombol **`DeX`** di Beranda Launcher untuk masuk Desktop Horizontal, dan tekan tombol **`Mode HP`** di taskbar DeX untuk kembali berdiri. Semua pintasan ikon, posisi kotak, aplikasi Taskbar, dan daftar/urutan Widget DeX disimpan **terpisah 100%** dari Mode HP.
- **Taskbar & Start Menu Liquid Glass:** Dilengkapi pilihan perataan ikon Taskbar (`Tengah (Win 11)` / `Kiri (DeX)`), tombol cepat `WIN/FULL` untuk membuka aplikasi sebagai jendela mengambang (Freeform), panel widget kanan yang bisa disembunyikan, indikator jam/tanggal/baterai, serta menu Mulai dengan pencarian aplikasi.
- **Live Wallpaper Folder Hemat RAM, CPU & Baterai (`DesktopLiveWallpaper`, `DesktopLiveWallpaperDialog`):** Baca koleksi foto/video langsung dari folder pilihan lewat **SAF (`OpenDocumentTree`, tanpa izin penyimpanan penuh)**. Mode **Hemat Ekstra** mendekode gambar `RGB_565` (≤1280px, RAM 50% lebih ringan) tanpa overdraw transisi, video diputar tanpa audio memakai hardware decoder `MediaPlayer` yang otomatis dijeda/dilepas saat di latar belakang, saat menu terbuka, atau saat mode Hemat Daya / baterai ≤15%.

## 1.9.26 - 2026-12-18
Penambahan deteksi otomatis **Mirroring, Cast, & Share Screen** pada titik indikator **Dynamic Island** (gaya iPhone):
- **Deteksi Otomatis 3 Lapis (`ScreenMirrorDetector`, `DynamicIslandController`, `WakanaNotificationService`):** Titik indikator kini otomatis menyala (baik mode Berdiri, Miring Kiri, maupun Miring Kanan) saat layar di-mirror lewat **Miracast / Wi-Fi Display / HDMI / Smart View / Chromecast**, saat ada **notifikasi aktif berbagi layar / perekam layar** (tanpa membaca atau menampilkan isi pesan), maupun lewat callback resmi **Android 15+ (`DETECT_SCREEN_RECORDING`)** dengan 0% polling.
- **Status Hub Diperjelas (`DynamicIslandView`, `OverlaySettingsActivity`):** Panel expanded menampilkan baris status *"Mirroring / share layar aktif"* saat mirroring/share screen berlangsung tanpa menampilkan tombol Stop perekam internal.

## 1.9.25 - 2026-12-18
Perbaikan **Dynamic Island saat mode Horizontal (Landscape)** ketika menerima notifikasi:
- **Tetap di Posisi Kamera (`DynamicIslandController`, `DynamicIslandView`):** Menghapus loncatan kapsul notifikasi ke tengah atas saat HP miring kiri/kanan. Tompel kini selalu tetap menempel rapi di tepi posisi kamera depan (`ROTATION_90` kiri / `ROTATION_270` kanan) ketika ada notifikasi masuk.
- **Logo Aplikasi Tegak & Bersih Mengikuti Orientasi HP (`DynamicIslandView`):** Saat notifikasi muncul dalam mode horizontal, logo aplikasi ditampilkan **tegak lurus mengikuti arah horizontal HP** (tanpa teks pesan) pada sisi kapsul yang bebas dari lensa kamera maupun titik indikator rekam.

## 1.9.24 - 2026-12-18
Pembaruan ukuran **Jendela Mengambang (Freeform)** agar tampil jauh lebih ringkas dan tidak memenuhi layar:
- **Preset Baru `Mini` & Skala Ringkas (`FreeformWindowLauncher`, `Prefs`, `ProSuiteSection`):** Menambahkan mode **Mini** (`~38% × 30%` pada layar berdiri / `~26% × 46%` saat landscape game) serta memperkecil bawaan **Kecil** menjadi `~48% × 40%` (jauh lebih ringkas dibanding skala lama `75% × 66%`), lengkap untuk peluncuran tunggal maupun mode dek hingga 5 aplikasi sekaligus.
- **Batas Minimum `120 × 150 dp`, Slider & Pratinjau Visual (`ProSuiteSection`, `IosLauncherActivity`):** Batas bawah ukuran kustom diturunkan dari `200×220 dp` menjadi **`120×150 dp`** (`110×140 dp` untuk dek multi-jendela), dilengkapi tombol cepat **Saku / Ringkas / Sedang**, **slider lebar & tinggi** secara langsung, **miniatur pratinjau proporsi layar** real-time, serta label ukuran aktif di menu pintasan launcher.

## 1.9.23 - 2026-12-17
Penambahan fitur **Auto Tap Otomatis Berurutan (`1–20` titik)** yang dapat diaktifkan langsung dari tab **Kecerahan / Layar** pada menu bola FPS, lengkap dengan pengatur kecepatan **`ms`** dan **Auto-Stop 2 detik saat layar tersentuh tangan manusia**:
- **Auto Tap Berurutan `1 → 20 → 1` (`AutoTapOverlay`, `AutoTapFeature`, `WakanaAccessibilityService`):** Tambah hingga **20 titik tap bernomor** yang dapat digeser bebas posisinya di layar; saat berjalan (`▶`), titik menjadi tembus sentuhan (*pass-through*) dan mengetuk berurutan terus-menerus `1 → N → 1` (otomatis menyala terang pada titik yang sedang diketuk, tahan titik untuk menghapus & merapikan urutan).
- **Auto-Stop 2 Detik Saat Tersentuh Jari Manusia (`AutoTapOverlay`):** Memantau sentuhan fisik langsung dari tangan (lewat pembatalan gestur + sensor sentuh tepi hemat daya) untuk menghentikan ketukan otomatis selama **2,0 detik** dengan hitung mundur di bilah mengambang—memastikan pengguna tidak pernah kalah cepat saat ingin menekan tombol berhenti (`❚❚` / `■`) maupun menggeser layar.
- **Pengaturan Jeda `ms` Fleksibel (`OverlaySettingsActivity`, `MainActivity`, Popover Bilah):** Atur kecepatan ketukan dalam **milidetik (`15–10000 ms`)**, tombol cepat **`25ms`–`1s`** & `-50/-10/+10/+50 ms` langsung dari bilah mengambang saat bermain, serta opsi jeda sentuh `1–5 detik` (bawaan **2 detik**) dengan **0% beban** saat dimatikan.

## 1.9.22 - 2026-12-17
Penambahan mode **Wi-Fi Low-Latency (Cloud Game)** beserta **Telemetri Sinyal & Jitter (`dBm`, `Band`, `Link Mbps`, `PING`, `±ms`)** yang muncul langsung di Overlay 2, menu Kecerahan bola FPS, dan Pengaturan/Fitur (0% beban saat mati):
- **Mesin Kunci Wi-Fi Low-Latency (`WifiLowLatencyEngine`, `LowLatencyFeature`):** Mengaktifkan kunci Wi-Fi latensi rendah resmi Android (`WIFI_MODE_FULL_LOW_LATENCY` pada Android 10+ / `WIFI_MODE_FULL_HIGH_PERF` pada Android 8–9) agar radio Wi-Fi tidak masuk mode hemat daya saat bermain cloud game, dan langsung melepas kunci saat dimatikan. Tersedia langsung di menu **Kecerahan / Layar** bola FPS dengan lencana RSSI/band real-time serta di Pengaturan.
- **Angka Sinyal & Kestabilan Jitter (`NetMonitor`, `NetFpsGraphOverlay`, `OverlaySettingsActivity`, `MainActivity`):** Memantau **kekuatan sinyal Wi-Fi (`dBm` & `%`)**, **band (`2.4G`/`5G`/`6G`)**, **link speed (`Mbps`)**, **PING (`ms`)**, dan **Jitter (`±ms`)** kestabilan ping; saat **Wi-Fi Low-Latency** atau opsi **Sinyal & Jitter** aktif, Overlay 2 menambah baris ringkas `SIG 5G -52dBm` dan `±2ms · LOW-LAT` dengan kode warna, sementara kartu **Fitur** menampilkan panel pembacaan sinyal + ping + jitter secara langsung.

## 1.9.21 - 2026-12-17
Penyederhanaan desain **Overlay 2 (Grafik FPS, ms, PING & UP/DOWN)** agar jauh lebih ringkas dan bersih:
- **Tata Letak Minimalis 2 Baris (`NetFpsGraphOverlay`):** Dimensi dasar dipadatkan menjadi `180×64 dp` tanpa kotak dalam ganda maupun garis kisi putus-putus; baris atas memuat **FPS desimal**, **ms**, dan **PING**, sedangkan baris bawah memadukan kecepatan **↑ UP / ↓ DOWN** di kiri dengan **grafik kurva FPS** halus di kanan (tetap mendukung skala **30%–160%** dan transparansi **15%–100%**).

## 1.9.20 - 2026-12-17
Penyesuaian rentang ukuran **Overlay 1 (Monitor Hardware)** dan **Overlay 2 (Grafik FPS & Jaringan)** agar bisa diperkecil jauh lebih ringkas:
- **Batas Minimum Ukuran 30% (`Prefs`, `HardwareHudOverlay`, `NetFpsGraphOverlay`, `OverlaySettingsActivity`, `MainActivity`):** Slider ukuran kini mendukung rentang **30% – 160%** (sebelumnya 60% – 160%) sehingga kedua overlay bisa tampil jauh lebih kecil dan tidak memenuhi layar game.

## 1.9.19 - 2026-12-17
Penambahan **2 Overlay Telemetri Terpisah (Bebas Beban Saat Mati)** yang dapat diaktifkan langsung dari tab **Kecerahan / Layar** di menu bola FPS maupun pengaturan aplikasi:
- **Overlay 1 — Monitor Hardware (`HardwareHudOverlay`, `HardwareHudSampler`, `HardwareHudFeature`):** Kartu ringkas 3 ring (**CPU** + MHz, **GPU** + MHz, **Baterai %/+** + `°C`) yang berubah ke **Mode Detail** saat diketuk (`#RAM` persen RAM & Swap, `#CPU` suhu, frekuensi tiap cluster `#0~5`/`#6~7`, beban per core `CPU0..n`, `#FPS` presisi desimal seperti `60.5`, serta `#PWR` dalam Watt), lalu ketuk lagi untuk kembali ke tampilan normal. Lengkap dengan pengatur **Ukuran (`60–160%`)**, **Transparansi (`15–100%`)**, dan **Reset posisi**.
- **Overlay 2 — Grafik FPS, ms, PING, UP & DOWN (`NetFpsGraphOverlay`, `NetFpsGraphFeature`):** Overlay terpisah bergaya dark-glass yang menampilkan **FPS desimal**, **frame time (`ms`)**, **PING** dengan indikator warna, kecepatan **UP ↑ / DOWN ↓**, serta **grafik kurva FPS real-time** lengkap dengan **Ukuran (`60–160%`)** dan **Transparansi (`15–100%`)**. Kedua overlay berhenti total (0% beban CPU/jaringan/baterai) saat dimatikan.

## 1.9.18 - 2026-12-17
Penyeragaman tampilan **Chat AI Wakana Kinme** dengan gaya **Liquid Glass Pink campur Biru Transparan** agar serasi dengan panel Terjemah Layar Game.
- **Pop-up & Bola Mengambang Chat AI (`WakanaSubtitleOverlay`):** Pop-up obrolan, bola mini `♡` (`48 dp`), pemisah gradien, tombol chip (`Auto ●`/`Manual`, `OFF`, `Perkecil`, `Kirim`, `Bicara`), bilah level suara, serta gelembung chat **Anata** & **♡ Wakana** kini memakai kaca transparan gradien **Sakura Pink ↔ Ice Blue** lengkap dengan kilau kaca dan tepi bercahaya.
- **Kartu Pratinjau Chat AI (`MainActivity`):** Kartu pratinjau balasan Wakana di tab Fitur disamakan memakai latar dan bingkai **Liquid Glass Pink ↔ Biru** transparan.

## 1.9.17 - 2026-12-17
Pembaruan **Terjemah Layar Game** dengan pilihan mode **Auto / Manual hemat kuota (~2,7 detik)** serta tampilan **Liquid Glass Pink campur Biru Transparan**.
- **Mode Auto & Manual Hemat Kuota (`GameScreenTranslator`, `Prefs`, `MainActivity`):** Tambahkan tombol cepat **`Auto` / `Manual`** langsung di header panel (maupun di tab Fitur); saat **Auto** menyala, layar diperiksa tiap **~2,7 detik** dengan deteksi perubahan piksel layar sehingga hanya mengirim ke AI bila dialog/tampilan benar-benar berubah (plus menjaga Dynamic Island & bola FPS bebas kedip).
- **Liquid Glass Pink campur Biru Transparan (`GameTranslateOverlay`, `MainActivity`):** Gelembung `文A` dan panel subtitle kini memakai kaca transparan gradien diagonal **Sakura Pink ↔ Ice Blue** lengkap dengan bingkai kilau ganda Liquid Glass yang tembus pandang dan tetap kontras saat bermain game.

## 1.9.16 - 2026-12-17
Perbaikan presisi posisi **Dynamic Island ("Dynamic Bar")** di seluruh orientasi sekaligus mempertahankan kestabilan **anti-kedip** pada Dynamic Island & Overlay FPS.
- **Deteksi Rotasi & Kamera Akurat (`CutoutDetector`, `ApiCompat`, `OverlaySettingsActivity`):** Membaca rotasi layar via `DisplayManager` (tidak lagi gagal pada konteks layanan latar belakang Android 11+), memakai koordinat penuh layar `maximumWindowMetrics` untuk mencegah pergeseran akibat jendela kecil/mengambang, menerapkan `fitInsetsTypes = 0` & mode cutout penuh agar posisi tepat menutupi lubang kamera, serta menambahkan pembersihan cache cutout otomatis saat menekan **Reset posisi**.
- **Sinkronisasi Orientasi & Penjaga Animasi Anti-Balapan (`DynamicIslandController`, `DynamicIslandView`, `OverlayService`, `OverlayController`):** Memperbaiki bug `onDisplayChanged` yang melewati penyegaran tata letak saat layar berputar, menghentikan pembacaan inset lokal jendela kapsul yang merusak rasio kamera, membatalkan animasi morph lama saat pembaruan posisi langsung masuk, serta menstabilkan pembaruan media/artwork tanpa memicu layout berulang.

## 1.9.15 - 2026-12-16
Penambahan fitur baru **Terjemah Layar Game (JP / EN / CN / KR → Bahasa Indonesia)** dengan gelembung mengambang 1 ketukan (`文A`), panel subtitle Liquid Glass transparan, serta integrasi suara/chat **Wakana AI**.
- **Mesin Terjemah Layar Game (`GameScreenTranslator`, `WakanaAccessibilityService`):** Mengambil tampilan layar game secara bersih (otomatis menyembunyikan seluruh overlay selama 2 frame sebelum menangkap layar) dan menerjemahkan dialog visual novel, pilihan cerita, menu RPG, deskripsi skill, hingga stat item ke Bahasa Indonesia yang natural via Gemini Vision (`gemini-3.5-flash-lite` + fallback `gemini-4-hydrogen`).
- **Gelembung Mengambang `文A` & Panel Subtitle Game (`GameTranslateOverlay`, `OverlayService`, `GameTranslateFeature`):** Gelembung mini `文A` yang bisa digeser bebas & menempel di tepi layar saat bermain; ketuk sekali untuk memunculkan panel subtitle Liquid Glass lengkap dengan tombol **`Asli`** (tampilkan/sembunyikan teks sumber JP/EN/CN/KR), **`↻ Ulang`** (terjemahkan dialog berikutnya 1 ketukan), dan **`×`** untuk kembali ringkas (0% beban saat dimatikan).
- **Perintah Suara & Chat Wakana (`WakanaAiClient`, `WakanaCommandExecutor`, `WakanaVoiceService`):** Cukup ucapkan atau ketik *"Wakana terjemahkan layar ini"* / *"ini artinya apa"* agar Wakana otomatis mengecilkan chat, membaca layar game, menampilkan panel subtitle, dan menyimpan hasil terjemahan ke riwayat chat.

## 1.9.14 - 2026-12-16
Peningkatan kecepatan respons **Wakana Kinme AI**, penyempurnaan deteksi suara otomatis & panggil `"Wakana"`, serta perbaikan otomasi **YouTube & WhatsApp**.
- **Respons AI Lebih Cepat (`WakanaAiClient`, `WakanaCommandExecutor`):** Menggunakan model `gemini-3.5-flash-lite` (`ThinkingLevel.MINIMAL`) sebagai mesin utama dengan riwayat ringkas sehingga balasan teks & aksi HP jauh lebih gesit; jeda henti suara dipersingkat menjadi ~0,95 detik.
- **Mikrofon Adaptif & Watchdog Panggil "Wakana" (`WakanaVoiceService`):** Memprioritaskan sumber mikrofon standar (`MIC`) dengan ambang suara adaptif agar suara bicara normal selalu tertangkap, menambah penjaga jika `SpeechRecognizer` macet diam di latar belakang agar otomatis beralih ke VAD lokal, serta memperluas variasi panggilan `"Wakana"`.
- **Otomasi YouTube & WhatsApp Lebih Akurat (`WakanaUiAutomation`, `WakanaSubtitleOverlay`, `accessibility_config.xml`):** Pop-up chat otomatis mengecil sebelum membuka YouTube/WhatsApp agar tidak menghalangi ketukan maupun inspeksi jendela; mengaktifkan `flagRetrieveInteractiveWindows`, mengetuk area kiri-tengah kartu video YouTube, dan mendukung baris kontak `ListView` WhatsApp yang tidak memiliki flag klik bawaan.

## 1.9.13 - 2026-12-16
Pembaruan besar Asisten AI **Wakana Kinme** untuk **Ngobrol Suara Berlanjut Tanpa Klik Ulang**, **Panggil "Wakana…" Kapan Saja**, serta **Otomasi Aksesibilitas Putar YouTube & Kirim WhatsApp Otomatis**.
- **Ngobrol Suara Otomatis & Panggil "Wakana…" Tanpa Klik (`WakanaVoiceService`, `WakanaSubtitleOverlay`, `Prefs`):** Setelah Wakana membalas obrolan suara, mikrofon otomatis mendengarkan balasan lanjutan Anata tanpa perlu mengetuk tombol **Bicara** lagi; deteksi kata panggil `"Wakana…"` tidak lagi memotong kalimat di tengah jalan, otomatis menyala saat layanan aktif, dan dilengkapi cadangan VAD mikrofon lokal jika pengenal suara perangkat tidak tersedia (plus tombol cepat **Auto/Manual** di header chat).
- **Otomasi Putar Video YouTube & Kirim Chat WhatsApp (`WakanaUiAutomation`, `WakanaCommandExecutor`, `WakanaAiClient`, `accessibility_config.xml`):** Mengaktifkan akses baca jendela & gestur pada Layanan Aksesibilitas Wakana sehingga saat diminta membuka YouTube dan mencari judul video, Wakana otomatis mengeklik & memutar video teratas; dan saat diminta mengirim pesan WhatsApp ke kontak maupun nomor, Wakana otomatis mencari kontak, mengetik pesan, dan menekan tombol **Kirim**.

## 1.9.12 - 2026-12-16
Pembaruan performa dan perbaikan bug untuk **Perekam Layar Zero-Copy Lebih Ringan**, **Perbaikan Kedip Dynamic Island & Overlay FPS**, serta **Peluncur Jendela Mengambang (Freeform Pop-Up) Hingga 5 Aplikasi Sekaligus**.
- **Perekam Layar Zero-Copy Lebih Ringan (`ScreenRecorder`, `CfrSurfacePacer`, `MediaSegmentSink`, `RecorderConfig`, `RecorderSettingsActivity`):** Mode bawaan kini langsung menyambungkan `VirtualDisplay` ke encoder `MediaCodec` tanpa beban render GPU ganda, lengkap dengan kontrol FPS hardware (`KEY_MAX_FPS_TO_ENCODER` & `KEY_REPEAT_PREVIOUS_FRAME_AFTER`), polling audio/video hemat CPU, dan opsi **Kunci FPS Konstan (OpenGL)** yang dioptimalkan di Pengaturan Perekam.
- **Anti-Kedip Dynamic Island & Overlay FPS (`WakanaAccessibilityService`, `DynamicIslandController`, `OverlayController`):** Menghapus penyembunyian paksa overlay saat pratinjau Recents latar belakang dan menambahkan penjaga agar `updateViewLayout` tidak dipanggil ulang ketika ukuran/posisi jendela tidak berubah.
- **Peluncur Jendela Mengambang Murni Hingga 5 Aplikasi (`FreeformWindowLauncher`, `ProSuiteSection`, `IosLauncherActivity`, `Prefs`):** Menghilangkan pemicu mode split layar (`FLAG_ACTIVITY_LAUNCH_ADJACENT`), meluncurkan aplikasi dalam mode jendela mengambang (`WINDOWING_MODE_FREEFORM`) via `ActivityOptions.setLaunchBounds` dengan ukuran kustom `dp`/preset & posisi awal, serta dek multi-app untuk membuka hingga 5 jendela mengambang sekaligus dalam satu layar.

## 1.9.11 - 2026-12-15
Pembaruan besar untuk sinkronisasi otomatis aplikasi **bebas Freeze**, animasi mulus **hingga 240/244 Hz** di seluruh layar & pembersihan RAM/Recents, perluasan **Cuaca Seluruh Indonesia & Seluruh Prefektur Jepang (Auto-Refresh 5 Menit)**, reset otomatis tombol **Beranda ke Halaman 1**, serta tombol khusus **Semua Apk**.
- **Sembunyikan Aplikasi Freeze & Sinkron Otomatis (`IosLauncherManager`, `RecentAppsTracker`, `IosLauncherActivity`):** Seluruh aplikasi yang dibekukan, di-suspend, dinonaktifkan, atau diarsipkan otomatis disaring dari Beranda, Dock, Pencarian, Semua Apk, dan Halaman Terbaru, serta langsung diperbarui otomatis saat ada aplikasi yang di-install, di-uninstall, diperbarui, di-freeze, maupun dibuka kembali.
- **Animasi Mulus 240/244 Hz di Pembersihan & Semua Fitur UI (`DisplayRefresh`, `IosRecentsActivity`, `IosLauncherWidgets`, `MainActivity`, `MonochromeComponents`, `InfoPanelView`):** Seluruh aktivitas kini meminta mode refresh rate tertinggi layar; kartu Recents menyapu ke atas secara bertahap dengan pegas saat tombol **Bersihkan** ditekan atau digeser; tombol Bersih RAM & perpindahan tab/dialog/overlay kini beranimasi pegas tanpa jeda patah.
- **Cuaca Seluruh Kota/Provinsi Indonesia & 47 Prefektur Jepang + Refresh 5 Menit (`WeatherRepository`, `IosLauncherWidgets`, `Prefs`):** Widget Cuaca kini memuat 54 wilayah di 38 provinsi Indonesia dan 48 wilayah di seluruh prefektur Jepang (termasuk Atami & Tokyo) lengkap dengan dialog pemilih ber-tab & kolom pencarian cepat serta penyegaran otomatis tiap 5 menit.
- **Tombol Beranda Selalu Kembali ke Halaman 1 & Tombol "Semua Apk" (`IosLauncherActivity`):** Menekan tombol Beranda dari halaman mana pun otomatis menutup pencarian/menu dan mengembalikan layar ke Halaman 1 (halaman widget & aplikasi tersemat); tersedia pula tombol khusus **Semua Apk** di bilah indikator bawah yang menampilkan aplikasi aktif non-freeze saja.

## 1.9.10 - 2026-12-15
Pembaruan besar untuk tata letak bebas **Launcher 2D**, **Pop-Up Chat Transparan Wakana Kinme (Mode Teks + AudioRecord langsung)**, relokasi tombol overlay ke tab **Layar/Kecerahan**, penyembunyian overlay otomatis saat jepretan **Recents**, serta penyesuaian kartu **Recents (geser kanan tipis & intip 25%)**.
- **Posisi Widget & Aplikasi Bebas 2D + Geser Melayang (`IosLauncherActivity`, `Prefs`):** Aplikasi dan widget kini dapat ditempatkan bebas di sel mana pun (atas, bawah, kiri, kanan tanpa dipaksa menumpuk dari atas) dalam grid `5×6` serta digeser melayang mulus mengikuti jari ke slot kosong mana saja maupun lintas halaman.
- **Wakana AI Mode Teks Murni & Pop-Up Chat Transparan (`WakanaAiClient`, `WakanaVoiceService`, `WakanaSubtitleOverlay`):** Menghapus suara TTS bawaan Google agar jawaban tampil murni sebagai teks ekspresif; mengganti bilah tombol siaga di bawah layar dengan **bola mini Sakura** yang saat diketuk membuka **pop-up chat transparan ("tembus")** berisi riwayat percakapan Anata & Wakana, kotak ketik langsung, dan tombol **Bicara**.
- **Mikrofon Langsung `AudioRecord` (`WakanaVoiceService`):** Perintah suara kini merekam langsung lewat perangkat keras mikrofon HP (PCM -> WAV ke Gemini multimodal) sehingga selalu aktif dan responsif tanpa bergantung pada layanan Google SpeechRecognizer.
- **Tab Aksesibilitas Kembali Bersih & Saklar Wakana di Tab Layar (`WakanaAssistantFeature`, `InfoPanelView`):** Mengembalikan tab Aksi Aksesibilitas dan panel Info seperti semula, serta menempatkan saklar **ON/OFF + Chat Wakana** di tab **Layar (ikon Kecerahan)**.
- **Pratinjau Recents Bersih Tanpa Overlay + Intip 25% (`WakanaAccessibilityService`, `OverlayService`, `IosRecentsActivity`):** Dynamic Island, bola FPS, dan overlay Wakana disembunyikan sejenak sebelum tangkapan layar Recents; kartu depan digeser sedikit ke kanan agar kartu di belakangnya mengintip ~25% lengkap dengan ikon dan awal nama aplikasi.

## 1.9.9 - 2026-12-14
Perbaikan ukuran & tangkapan layar asli **Aplikasi Terbaru (Recents)** per aplikasi serta penambahan **Asisten Istri AI "Wakana Kinme"** bertenaga Gemini (Firebase AI Logic) dengan terjemahan **Bahasa Indonesia di bawah layar** dan saklar **ON/OFF hemat daya** di Widget maupun Overlay FPS.
- **Perbaikan Kartu Recents & Pratinjau Tiap Aplikasi (`IosRecentsActivity`, `WakanaAccessibilityService`, `RecentAppsTracker`):** Tinggi kartu direvisi menjadi proporsional (`~76%` layar) tidak terlalu panjang, serta melacak aplikasi aktif sebenarnya dan membatalkan jepretan tertunda saat keluar ke Beranda agar kartu terbaru selalu berisi tampilan aplikasi itu sendiri (bukan layar beranda HP).
- **Asisten Suara & Aksi HP "Wakana Kinme" (`WakanaAiClient`, `WakanaVoiceService`, `WakanaCommandExecutor`):** Panggil `"Wakana"` untuk berbicara atau gunakan tombol **`[Ketik]`**; Wakana membalas lembut berbahasa Indonesia memanggil **"Anata"** / **"suamiku"** sambil mengeksekusi perintah langsung (buka aplikasi, kirim pesan WhatsApp/SMS, cari web, putar YouTube, atur alarm, senter, Wi-Fi, Bluetooth, Rekam Layar, Firewall, Bersih RAM, StandBy, Timer Fokus, volume/hening, hingga navigasi sistem).
- **Terjemahan Bahasa Indonesia di Bawah Layar (`WakanaSubtitleOverlay`):** Menampilkan panel subtitle Liquid Glass lembut di bagian bawah layar berisi ucapan singkat + terjemahan Bahasa Indonesia yang jelas lengkap dengan tombol cepat **`[Bicara]`**, **`[Ketik]`**, **`[Lipat]`**, dan **`[Tidurkan]`**.
- **Mode Panggil Istri Tercinta ON/OFF Tanpa Beban (`WakanaWifeAssistantGlassWidget` & `InfoPanelView` / `WakanaAssistantFeature`):** Saklar ON/OFF langsung tersedia di **Widget Launcher**, **Panel Info Overlay FPS**, dan **Menu Aksi 3×3**; bawaan **OFF (`Tertidur · 0% beban`)** sehingga saat dimatikan layanan suara, mikrofon, TTS, dan overlay langsung berhenti total tanpa membebani HP.

## 1.9.8 - 2026-12-14
Perombakan **Halaman Terbaru (Recents) Bertumpuk dengan Pratinjau Layar Asli Aplikasi**, proporsi kartu **penuh tinggi layar HP**, efek tumpukan mengintip ke kiri & keluar ke kanan saat digulir, serta **penghapusan permanen seluruh widget & mesin musik**.
- **Pratinjau Layar Asli Aplikasi (`WakanaAccessibilityService`, `RecentAppsTracker`, `IosRecentsActivity`):** Kartu aplikasi terbaru kini menampilkan tangkapan layar asli isi aplikasi yang sedang/baru dibuka (Android 11+ via `AccessibilityService.takeScreenshot`), menggantikan tampilan ikon besar di tengah kartu.
- **Kartu Tinggi Penuh Proporsi Layar & Tumpukan Kiri Mengintip (`IosRecentsActivity`):** Menghapus header atas agar kartu memanjang sesuai tinggi layar HP; kartu lama menumpuk dan mengintip dari tepi kiri (`~23%`) di belakang kartu aktif, dan saat digulir kartu depan bergeser halus keluar ke kanan hingga hilang lalu muncul kembali bertumpuk saat digulir berlawanan arah.
- **Penghapusan Permanen Widget & Mesin Musik (`OnlineMusicEngine`, `IosLauncherWidgets`, `IosLauncherActivity`, `Prefs`):** Menghapus permanen widget Pemutar Musik dan Musik Internet Open-Source beserta seluruh pengaturannya agar launcher lebih ringan dan bersih.

## 1.9.7 - 2026-12-14
Widget Launcher **bebas dipindah & digeser antar halaman**, perluasan wilayah cuaca Indonesia (**Cakung, Jakarta Timur, Jakarta Selatan, & Pangandaran Jawa Barat**), serta **Widget Musik 100% Internet Open-Source** dengan saklar **ON/OFF** hemat sumber daya.
- **Widget Bebas Pindah Posisi & Halaman (`IosLauncherActivity`, `IosLauncherWidgets`, `Prefs`):** Menghapus penguncian widget dalam satu blok statis di Halaman 1; setiap widget kini berdiri sendiri, bisa diseret bebas ke atas/bawah atau tepi kiri/kanan dalam **Mode Pindah Widget**, atau dipindah via tombol panah (`▲`, `▼`, `◀`, `▶`, `×`) dan menu tahan widget ke halaman mana pun (termasuk langsung membuat halaman baru).
- **Wilayah Cuaca Indonesia Diperluas (`WeatherRepository` & `IosLauncherWidgets`):** Menambahkan **Cakung (Jakarta Timur)**, **Jakarta Timur**, **Jakarta Selatan**, dan **Pangandaran (Jawa Barat)** beserta pemilih daftar kota 1-ketuk di samping **Atami, Shizuoka (Jepang)**.
- **Widget Musik Internet Open-Source ON/OFF (`OnlineMusicEngine` & `IosLauncherWidgets`):** Pemutar musik murni dari internet tanpa file lokal yang menarik lagu baru, lagu lama (70s/80s/90s), DJ/Remix, Indo Hits, J-Pop, dan Lo-fi dari API terbuka tanpa kunci (**Audius Open API**, **Radio Browser GPL API**, dan **iTunes Public Search API**). Bawaan **OFF** (0% beban RAM/CPU/jaringan), dan saat dinyalakan **ON** langsung memutar stream musik secara otomatis.

## 1.9.6 - 2026-12-14
Kunci FPS konstan (**CFR**) pada Perekam Layar, perbaikan Dynamic Island saat posisi horizontal, pembersihan total Freezer & pemisahan Beranda vs Semua Aplikasi, kartu bertumpuk **Aplikasi Terbaru (Kunci + Split 2 Apk + Bersihkan)**, serta **Widget Cuaca Indonesia & Atami Jepang (Open-Meteo)**.
- **Perekam Layar FPS Terkunci Konstan (`CfrSurfacePacer` & `ScreenRecorder`):** Jalur EGL14/GLES20 mengunci output video tepat pada FPS pilihan (mis. `30 fps` atau `60 fps`): saat FPS game turun di bawah target, frame tetap dipacu mulus sesuai target FPS; saat game di atas 60 fps, encoder tidak terbebani dan video tetap halus stabil.
- **Dynamic Island Mode Horizontal Lebih Konsisten (`DynamicIslandController` & `DynamicIslandView`):** **Dynamic Audio / visualizer media dimatikan otomatis** saat HP miring/horizontal, dan kapsul notifikasi kini selalu tampil tegak lurus di atas tengah secara identik baik saat miring ke kiri maupun miring ke kanan.
- **Beranda Bersih Tanpa Freezer & Laci Semua Aplikasi (`IosLauncherActivity` & `IosLauncherManager`):** Menghapus seluruh modul Freezer, menghilangkan tombol pil `"Terbaru"` di bagian bawah launcher agar tampilan lebih jernih (cukup via gestur Aksesibilitas/Bola), membatasi halaman Beranda depan hanya untuk **Widget + aplikasi yang ditaruh pengguna**, serta mengubah halaman kanan menjadi daftar **Semua Aplikasi** lengkap dengan pencarian & opsi tahan untuk menaruh ikon ke Beranda.
- **Pengalih Aplikasi Bertumpuk dengan Kunci & Split 2 Apk (`IosRecentsActivity` & `RecentAppsTracker`):** Desain kartu bertumpuk horizontal yang memperlihatkan ikon dan nama aplikasi mengintip rapi di atas setiap kartu, tombol bawah disederhanakan menjadi satu pil **"Bersihkan"** yang aman terhadap aplikasi berstatus **Kunci**, serta tombol **Split 2** untuk membuka dua aplikasi sekaligus dalam layar terbelah via Aksesibilitas.
- **Widget Cuaca Indonesia & Atami, Jepang (`WeatherRepository` & `IosLauncherWidgets`):** Mengambil data cuaca live gratis tanpa API key dari **Open-Meteo** untuk kota pilihan di Indonesia (Jakarta, Bandung, Surabaya, Yogyakarta, Semarang, Medan, Denpasar, Makassar) dan **Atami, Shizuoka (Jepang)** lengkap dengan deskripsi cuaca bahasa Indonesia, suhu °C, kelembapan, jam lokal JST, dan cache lokal 20 menit.

## 1.9.5 - 2026-12-14
Perombakan menyeluruh tata letak Launcher agar bersih dan seragam seperti Android 17/18 (5 kolom dinamis, 1 ikon per aplikasi), **Widget geser kanan-kiri**, **Menu tahan layar kosong**, serta penambahan **Halaman Terbaru (Recents) ala iPhone**.
- **1 Ikon Seragam per Aplikasi (`IosLauncherManager` & `IosIconRenderer`):** Menghapus duplikat ikon aplikasi (seperti WhatsApp dan alias tersembunyi lainnya) akibat query `MATCH_DISABLED_COMPONENTS` dan menyatukan proporsi ikon normal bawaan HP agar seragam rapi.
- **Grid 5 Kolom Sejajar & Baris Dinamis (`IosLauncherActivity`):** Susunan aplikasi kini otomatis 5 kolom ke samping (`5 jajar`) dengan jumlah baris ke bawah menyesuaikan tinggi layar HP Anda, serta **Dock** mendukung hingga **5 ikon**.
- **Widget Geser Kanan-Kiri & Beranda Bersih (`IosLauncherWidgets` & `Prefs`):** Menghilangkan deretan tombol pengatur yang menumpuk di bagian atas Launcher; kini widget tertata dalam satu area kompak yang bisa digeser kanan-kiri lengkap dengan indikator halaman, dan pengaturan cukup diakses dengan **menahan area kosong layar Beranda**.
- **Halaman Terbaru (Recents) ala iPhone (`IosRecentsActivity` & `RecentAppsTracker`):** Tombol **Terbaru** di Navigasi Aksesibilitas, Bola Melayang, maupun Launcher kini membuka pengalih aplikasi kartu geser horizontal ala iPhone (geser ke atas untuk menutup/paksa henti via Shizuku, ditambah tombol kembali ke Terbaru bawaan Android bila diinginkan).

## 1.9.4 - 2026-12-13
Perampingan drastis **tumpukan widget agar tidak memenuhi layar Launcher** serta penambahan **Freezer Aplikasi** bawaan Launcher (beserta pintasan ke Freezer Infinix/XOS jika terpasang).
- **Widget Ramping Tidak Memenuhi Layar (`Prefs` & `IosLauncherWidgets`):** Secara bawaan halaman utama Launcher kini hanya memasang 2 widget paling ringkas (**Wakana Companion** + **Info Spesifikasi & Ring Ringkas** dengan tinggi gabungan ~1/3 layar) sehingga baris ikon aplikasi langsung terlihat jelas tanpa tertimbun widget; widget lainnya (Jam, At-a-Glance, Jaringan, CPU/GPU Core, Kontrol Cepat, Foto, Musik) tetap tersedia sebagai opsi di menu **Atur**.
- **Freezer Aplikasi di Launcher (`FreezerManager`):** Kini tersedia tombol **Freezer** di bar atas Launcher serta opsi **Bekukan (Freezer)** saat menahan ikon aplikasi—menyembunyikan aplikasi dari beranda ke brankas Freezer dan membekukannya di latar belakang (`pm suspend` / `am force-stop` via Shizuku atau Root bila aktif), plus tombol pintasan langsung ke **Freezer Bawaan Infinix / XOS** bila tersedia di perangkat.

## 1.9.3 - 2026-12-13
Pengembalian **ikon aplikasi ke tampilan normal bawaan HP** secara default dan perampingan **widget Info Spesifikasi HP** agar jauh lebih kecil namun tetap menampilkan semua informasi lengkap.
- **Ikon Aplikasi Kembali Normal (`Asli HP` sebagai Bawaan):** Gaya ikon Launcher bawaan kini menggunakan ikon normal asli perangkat (`STYLE_ORIGINAL`) dengan ketajaman `168 px` tanpa dipaksa berubah saat mengganti tema Launcher (gaya Squircle/Dark Glass/Tinted tetap tersedia sebagai pilihan opsional).
- **Widget Info Spesifikasi HP Lebih Kecil & Ringkas (`Specs4x4GlassWidget` & `widget_ios_specs_4x4`):** Ukuran kartu info perangkat (`Build.MODEL`, Android, inti CPU, ABI, Hz maksimal layar, 4 ring Baterai/RAM/CPU/GPU, Watt/°C/V/FPS, Ping/Unduh/Unggah, dan Bersih RAM) diperkecil signifikan baik di dalam Launcher maupun di widget Beranda HP agar lebih ringkas tanpa mengurangi satu pun informasi.

## 1.9.2 - 2026-12-13
Perbaikan proporsi **ikon aplikasi agar tidak zoom**, perombakan **widget `4×4` & Foto agar padat penuh layar**, serta penambahan **kata-kata semangat harian ("Sayang" & "Ayank")** bersama **foto waifu / Wakana** di **Wakana Companion** maupun **Widget Foto**.
- **Perbaikan Ikon Aplikasi Tanpa Zoom (`IosIconRenderer`):** Menghapus pembesaran berlebih (*negative bleed*) pada ikon adaptif agar ukuran dan proporsi ikon aplikasi kembali natural serta tidak terpotong aneh di semua gaya ikon (Squircle, Dark Glass, Tinted, Android 18, Waifu Pastel).
- **Perombakan Widget `4×4` & Foto Padat Penuh Layar (`IosLauncherWidgets` & XML Widget):** Menghilangkan tinggi paksa persegi besar agar widget Info Spesifikasi `4×4`, Ring Sistem, CPU/GPU Core, Kontrol Cepat, dan Widget Foto `4×4`/`6×4`/`4×6` tertata lebih rapat, proporsional, dan pas memenuhi layar tanpa meluber ke bawah.
- **Kata Semangat Harian "Sayang" & "Ayank" + Foto Wakana (`WaifuDailyQuotes`):** Widget **Wakana Companion** dan **Widget Foto/Waifu** (di dalam Launcher maupun Beranda HP biasa) kini menampilkan kutipan semangat harian yang manis dengan sapaan **Sayang** dan **Ayank** sesuai waktu (pagi, siang, sore, malam), dipasangkan dengan foto ilustrasi Wakana dan bisa diketuk untuk mengganti kata semangat kapan saja.

## 1.9.1 - 2026-12-13
Penambahan tema & widget **Android 17 / 18 Expressive**, **Waifu Companion**, **Gaya Icon Bar Sistem**, **Widget Info Spesifikasi HP 4×4 & Panjang**, serta penyesuaian **Refresh Rate Maksimal Perangkat (120–244+ Hz)** dan efisiensi CPU/GPU/RAM khusus pada Launcher opsional.
- **Tema & Gaya Ikon Baru (`Android 18` & `Waifu`):** Launcher kini mendukung 3 tema visual (**iPhone 18**, **Android 17/18 Expressive**, **Waifu Sakura**) dan 6 gaya ikon (**Asli HP**, **Squircle**, **Dark Glass**, **Tinted**, **Android 18**, **Waifu Pastel**) beserta **Gaya Icon Bar Sistem** terpisah (**Bar iPhone 18**, **Bar Android 17/18**, **Bar Waifu**, **Minimal**).
- **Widget Android 17/18 At-a-Glance & Waifu Companion:** Tersedia di dalam Launcher maupun sebagai widget Beranda HP biasa (`IosAndroid18WidgetProvider` & `IosWaifuWidgetProvider`).
- **Widget Info Spesifikasi HP `4×4` & `Panjang` (atau `Kombo`):** Menampilkan Model HP, versi Android, inti CPU, ABI, refresh rate maksimum layar terdeteksi, 4 ring Liquid Glass (Baterai, RAM, CPU, GPU), Watt/°C/V/FPS, Ping/Unduh/Unggah, dan 1-ketuk **Bersih RAM**, plus 2 widget Beranda HP (`IosSpecs4x4WidgetProvider` & `IosSpecsWideWidgetProvider`).
- **Mulus Sesuai Hz Layar (90/120/144/240/244+ Hz) & Hemat Daya:** `IosLauncherActivity` meminta mode refresh rate maksimum yang didukung layar perangkat dengan animasi spring halus, sementara pembaruan info berjalan per **2.0–5.0 detik (bawaan 2.5 detik)** dan otomatis berhenti total saat Launcher berada di latar belakang agar tidak memengaruhi baterai maupun layanan inti Wakana lainnya.

## 1.9.0 - 2026-12-13
Penambahan **Widget Foto 4×4 / 6×4 / 4×6**, **Ring Sistem Liquid Glass**, **Monitor Jaringan Ping / Unduh / Unggah**, **CPU & GPU Tiap Core (Shizuku/ADB/Root)**, **Pembersih RAM 1-Ketuk**, dan **Ganti Wallpaper Galeri** pada Launcher iOS & Beranda HP.
- **Widget Foto Liquid Glass (`4×4`, `6×4`, `4×6`):** Bisa dipasang langsung di dalam Launcher iOS maupun ke layar Beranda HP biasa via 3 widget Android asli (`IosPhoto4x4WidgetProvider`, `IosPhoto6x4WidgetProvider`, `IosPhoto4x6WidgetProvider`), dengan pemilih foto sistem tanpa izin penyimpanan tambahan.
- **Ring Sistem & Telemetri Baterai Lengkap:** Menampilkan ring persentase Liquid Glass untuk **Baterai**, **RAM**, **CPU**, dan **GPU** beserta informasi daya **Watt**, suhu **°C**, voltase **V**, status pengisian, serta **FPS**.
- **Monitor Jaringan & Pembersih RAM di Launcher/Widget:** Menampilkan **Ping TCP**, kecepatan **Unduh ↓**, dan **Unggah ↑** secara langsung, ditambah tombol pembersih RAM (`RamCleaner`) satu ketukan di Launcher maupun Widget Kontrol Cepat.
- **CPU & GPU Tiap Core (`SystemTelemetryReader`):** Menampilkan beban (%) serta clock (MHz) per core CPU (`C0..CN`) dan GPU secara live saat Shizuku, ADB, atau Root aktif (dan menampilkan petunjuk aktivasi saat belum aktif tanpa angka palsu).
- **Ganti Wallpaper dari Galeri (`CustomImageStore`):** Pilih foto pribadi Anda lewat Android Photo Picker untuk dijadikan wallpaper Launcher iOS secara lokal.

## 1.8.9 - 2026-12-13
Penambahan **Launcher, Widget Liquid Glass, dan Gaya Ikon Aplikasi ala iPhone 17 / 18 Pro Max** yang 100% opsional di tab **Fitur**.
- **Launcher Beranda iOS Opsional (`IosLauncherActivity` + `IosLauncherHomeAlias`):** Secara bawaan **Mati** sehingga tombol Home tetap membuka launcher asli HP Anda. Bisa dicoba lewat tombol pratinjau kapan saja, atau diaktifkan sebagai launcher Beranda lengkap dengan halaman geser, Spotlight Search, Perpustakaan Aplikasi berkategori, dan Dock mengambang Liquid Glass.
- **Widget Liquid Glass di Launcher & Beranda HP Biasa:** Menyediakan widget Jam & Kalender, Telemetri Baterai/Watt/Suhu/FPS/RAM, Kontrol Cepat (Firewall, Rekam, Senter, StandBy), serta Pemutar Musik di dalam launcher, serta 2 widget sistem Android asli (`Wakana Jam & FPS (iOS)` dan `Wakana Kontrol Cepat (iOS)`) yang bisa langsung dipasang ke beranda launcher bawaan HP.
- **4 Gaya Ikon Aplikasi Opsional & Semat Pintasan (`IosIconRenderer`):** Pilih **Asli HP**, **Squircle**, **Dark Glass**, atau **Tinted Glass** (5 warna Titanium), sekaligus opsi memasang pintasan ikon bergaya iPhone ke beranda HP biasa tanpa mengganti launcher.
- **Latar Belakang Ilustrasi Kustom (`WakanaGlassBackground` & Wallpaper Launcher):** Gambar latar kustom kini dipakai di seluruh layar aplikasi dengan lapisan kaca gelap agar teks tetap jelas, sekaligus tersedia sebagai wallpaper **Ilustrasi** pada Launcher iOS.

## 1.8.8 - 2026-12-13
Perbaikan pemicu animasi equalizer Dynamic Island agar hanya muncul saat pemutaran musik/audio asli — tidak lagi muncul saat membuka game, berada di beranda, maupun saat membuka YouTube/TikTok.
- **Filter Audio & Kategori Aplikasi (`MediaFilter` + `AudioPlaybackCallback`):** Mengganti pengecekan `isMusicActive` polos dengan pemantauan `AudioPlaybackConfiguration` real-time dan klasifikasi aplikasi (`CATEGORY_GAME`, `USAGE_GAME`, Launcher/Beranda, serta umpan video YouTube/TikTok) sehingga suara game, suara sentuhan/ekor audio di beranda, dan pratinjau bisu tidak lagi memicu animasi equalizer.
- **Sesi Media Lebih Akurat (`WakanaNotificationService`):** Mengabaikan status `STATE_BUFFERING` yang sering tertinggal di YouTube/TikTok, menangani `onSessionDestroyed()`, dan mencocokkan apakah audio benar-benar aktif sehingga animasi equalizer langsung berhenti seketika saat musik dijeda atau keluar ke beranda.
- **Opsi Baru `Sertakan aplikasi video (YouTube, TikTok)`:** Tersedia di Pengaturan Overlay (Dynamic Island) dengan posisi bawaan **Mati**; nyalakan bila tetap ingin equalizer muncul saat memutar video di YouTube/TikTok.

## 1.8.7 - 2026-12-12
Penguatan layanan latar depan perekam layar saat keluar ke Beranda atau pindah aplikasi (khususnya Android 11 / XOS / MediaTek) serta pintasan pengaturan latar belakang HP.
- **Keep-Alive `BIND_IMPORTANT` & `WakeLock` Saat Merekam:** Selama perekaman berjalan, `RecorderService` kini diikat dengan `BIND_IMPORTANT` dari layanan Overlay / Aksesibilitas yang aktif, memegang `PARTIAL_WAKE_LOCK` sementara, serta memakai `PendingIntent` unik dan `PendingIntent.getForegroundService` untuk tombol Hentikan agar layanan `mediaProjection` tidak diturunkan sistem saat aplikasi keluar dari layar utama.
- **Fallback `MICROPHONE` & Pembacaan Status `ActivityManager`:** Bila status foreground `RecorderService` ditolak saat meminta `MEDIA_PROJECTION | MICROPHONE`, perekam otomatis beralih ke `FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION` saja dan memperbarui laporan diagnostik (`fgs`, `notif`, `duraSpeed`, `abaikanBaterai`) di **Laporan rekaman terakhir**.
- **Pintasan Pengaturan Auto-Start / DuraSpeed / Latar Belakang HP:** Menambahkan deteksi MediaTek DuraSpeed & Transsion Phone Master serta tombol **Atur izin latar belakang HP** di Pengaturan Perekam Layar dan kartu Pengaturan sistem di Beranda.

## 1.8.6 - 2026-12-12
Perbaikan lanjutan kestabilan layanan latar depan perekam layar pada Android 11 agar izin proyeksi layar tidak terputus di tengah rekaman.
- **Pertahankan `FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION` Secara Konsisten:** Pembaruan notifikasi perekaman dan event `onUnbind` kini selalu memakai `startForeground(..., activeFgsTypes)` alih-alih `NotificationManager.notify()`, dengan kanal senyap prioritas standar agar tipe layanan proyeksi layar tidak gugur di Android 11 / XOS.
- **Sinkronisasi Pemulihan Proyeksi & Audio:** `RecordPermissionActivity` tetap terikat sampai penyiapan video dan audio selesai, dan `ScreenRecorder` memastikan status foreground aktif kembali sebelum `recreateDisplay()` maupun `resumeCapture()`.

## 1.8.5 - 2026-12-12
Perbaikan mendalam perekam layar pada Android 11 (serta Android 10–13) dan pelaporan penyebab error yang akurat.
- **Ikatan Layanan Latar Depan (`BIND_AUTO_CREATE`) & Tanpa `decorView.post`:** `RecordPermissionActivity` kini memanggil layanan perekam secara langsung dan mempertahankan binding aktif sampai `VirtualDisplay` benar-benar dibuat, mencegah kegagalan senyap atau penolakan foreground service pada ROM Android 11/XOS.
- **Perbaikan Coba Ulang `MediaProjection` Android 10–13:** Tidak lagi menghentikan (`stop()`) token proyeksi di tengah percobaan ulang `createVirtualDisplay`, sehingga percobaan ulang berikutnya tetap memegang token valid dan tidak memicu `Invalid media projection`.
- **Pesan Error Jelas Tanpa Menyalahkan Baterai Palsu:** Penolakan `MediaProjection` / `FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION` kini dipisahkan dari pembatasan latar belakang dan langsung menampilkan detail error asli di toast maupun **Laporan rekaman terakhir**.

## 1.8.4 - 2026-12-12
Perbaikan penolakan palsu baterai saat mulai rekam layar dan pengaturan posisi titik indikator rekam di setiap mode Dynamic Island.
- **Perbaikan Mulai Rekam Layar (FGS & MediaProjection):** Aktivitas izin rekam layar (`RecordPermissionActivity`) kini tetap aktif sampai layanan perekam benar-benar masuk latar depan dan memegang token `MediaProjection` (mencegah penolakan Android 12–17 akibat penutupan dini yang sebelumnya kerap disalahpahami sebagai penolakan baterai).
- **Audio Internal Lebih Aman & Pesan Error Akurat:** Perekaman audio internal tidak lagi memicu syarat layanan mikrofon bila mikrofon tidak dipakai, disertai fallback otomatis ke video/audio internal jika layanan mikrofon dibatasi, serta deteksi status optimasi baterai yang akurat pada laporan kegagalan.
- **Titik Indikator Rekam Dekat Tengah + Pengaturan Tiap Posisi:** Posisi bawaan titik rekam pada mode Berdiri kini berada di tengah agak kanan (`58%`, tidak terlalu pinggir), dan masing-masing mode **Berdiri**, **Miring Kiri**, serta **Miring Kanan** kini punya slider pengatur posisi titik (`0–100%`) yang langsung bergerak di kotak pratinjau maupun di layar.

## 1.8.3 - 2026-12-12
Pemisahan penuh pengaturan Dynamic Island untuk **Berdiri**, **Miring Kiri**, dan **Miring Kanan**, peningkatan presisi kamera & rotasi, serta mode musik/video tanpa menarik logo aplikasi lain.
- **3 Mode Terpisah Total (Berdiri, Miring Kiri, Miring Kanan):** Masing-masing orientasi kini memiliki saklar aktif On/Off sendiri, panjang tompel sendiri, tebal tompel sendiri, perataan kamera sendiri, geser X/Y sendiri, dan tembus sentuhan sendiri—mengubah Miring Kiri/Kanan tidak pernah lagi menggeser atau mengubah ukuran mode Berdiri maupun sebaliknya.
- **Pratinjau Langsung & Auto-Ikut Posisi HP:** Tersedia tab **Berdiri / Miring Kiri / Miring Kanan** lengkap dengan kotak pratinjau orientasi masing-masing dan saklar **Pratinjau langsung di layar** sementara; saat pratinjau mati (atau keluar pengaturan), Dynamic Island otomatis mengikuti posisi HP sekarang. Jika suatu orientasi dimatikan, Island otomatis bersembunyi di orientasi tersebut.
- **Presisi Cutout & Flip 180° Instan:** Cache kamera dipisah per orientasi agar tidak saling menimpa, prioritas pembacaan menggunakan `DisplayCutout` layar penuh, dan `DisplayListener` memastikan flip langsung Miring Kiri ↔ Miring Kanan berpindah seketika.
- **Musik & Video Tetap Dinamis Tanpa Tarik Logo Apk Lain:** Saat memutar musik atau menonton video tanpa sampul album (atau saat aplikasi tidak dapat mengirim notifikasi ke Dynamic Island), kapsul tetap tampil hitam mulus tanpa menarik ikon peluncur aplikasi lain sambil tetap menampilkan animasi equalizer dinamis.

## 1.8.2 - 2026-12-12
Penambahan fitur **Cadangan Pengaturan (.json)** di tab Profil untuk menyimpan dan memulihkan semua setelan secara manual.
- **Simpan & Muat Manual Tanpa Izin Penyimpanan Tambahan:** Pilih sendiri lokasi simpan dan file `.json` melalui pemilih dokumen sistem Android (Storage Access Framework), tanpa proses latar belakang.
- **Kompatibel Lintas Versi APK:** File `.json` yang diekspor pada versi lama langsung terbaca dan diterapkan bersih di APK versi terbaru tanpa menghapus setelan bawaan fitur baru.

## 1.8.1 - 2026-12-12
Penambahan fitur ringan **Penguat Suara & Bass** langsung di menu overlay FPS (tab Suara).
- **Penguat Suara (+0 hingga +12 dB) & Bass Boost (0–100%):** Hadir langsung di menu bola melayang pada tab **Suara**, memakai DSP audio bawaan Android (`LoudnessEnhancer` & `BassBoost`) tanpa proses latar belakang atau timer polling sehingga tidak memboroskan RAM maupun CPU.
- **Pelepasan Resource Otomatis:** Efek DSP dilepas seketika saat saklar dimatikan atau layanan overlay berhenti.

## 1.8.0 - 2026-12-12
Pembaruan besar Dynamic Island (Portrait & Horizontal), privasi logo notifikasi tanpa teks, kontrol ketebalan tompel, serta optimalisasi RAM/CPU/GPU agar lebih ringan.
- **Pelacakan Kamera Horizontal (Landscape) Otomatis:** Saat HP diputar ke kanan (`ROTATION_270`) atau kiri (`ROTATION_90`), Dynamic Island kini otomatis berpindah tegak ke sisi kanan/kiri mengikuti posisi kamera depan beserta logo notifikasi di posisi tersebut.
- **Titik Rekam Mengikuti Orientasi Kamera & Warna Gaya iPhone:** Titik indikator rekam otomatis berada di sisi atas saat horizontal kiri, di bawah saat horizontal kanan, dan sedikit ke dalam di kanan saat berdiri. Tersedia pilihan warna Oranye iPhone (bawaan), Kuning, Merah, dan Hijau.
- **Pengaturan Posisi Portrait & Horizontal Terpisah:** Slider posisi dan jarak tepi untuk Horizontal (Landscape) dipisah dari Portrait, ditambah fitur baru **Tembus Sentuhan saat Horizontal (Anti-Senggol)** untuk kenyamanan bermain game.
- **Pengaturan Besar / Tebal Tompel:** Selain panjang tompel (65–150%), kini tersedia pengatur ketebalan (20–48 dp) agar kamera depan berukuran lebih besar tetap tertutup rapi.
- **Privasi Notifikasi (Logo Saja, Tanpa Teks):** Notifikasi masuk (termasuk WhatsApp/chat) pada Dynamic Island kini hanya menampilkan logo aplikasinya saja tanpa teks maupun isi pesan.
- **Lebih Ringan (Hemat RAM, CPU & GPU):** Interval polling diperkecil, pembacaan `MemoryInfo` dilewati saat hub tertutup, pembaruan `TextView` berulang dihindari, equalizer/bintang RGB berhenti otomatis saat tersembunyi, serta ikon notifikasi dan sampul album diperkecil.

## 1.7.2 - 2026-12-11
Perbaikan perekam layar, penyesuaian titik kuning Dynamic Island, serta kontrol visibilitas overlay saat SS & rekam layar.
- Perbaikan error `MPEG4Writer: Stop() called but track is not started or stopped` dengan menunda `MediaMuxer.start()` hingga sampel semua track siap, fallback otomatis video-only bila audio belum masuk, serta pelepasan aman untuk segmen kosong.
- Titik kuning rekam layar di Dynamic Island digeser sedikit ke arah tengah agar proporsinya lebih pas saat mode ringkas maupun saat ada FPS/equalizer.
- Fitur On/Off baru: **Perlihatkan overlay saat tangkap layar (SS)** dan **Perlihatkan overlay saat rekam layar** (tersedia di Pengaturan Overlay & Pengaturan Perekam Layar) untuk menyembunyikan bola dan Dynamic Island secara otomatis bila ingin tangkapan atau rekaman bersih.

## 1.7.1 - 2026-12-11
Pemulihan tata letak tombol aksesibilitas 3x3 pada menu bola melayang.
- Halaman Aksi di menu bola kembali persis 3x3 (Tangkapan, Daya, Senter / Notifikasi, Panel cepat, Kunci / Kembali, Beranda, Terbaru) dengan ukuran tombol besar seperti semula.
- Pintasan Mode StandBy OLED dipindahkan ke halaman Layar pada menu bola, sekaligus tetap tersedia di Dynamic Island dan tab Fitur.

## 1.7.0 - 2026-12-11
Penambahan 11 fitur berguna ala iPhone 17 / 18 Pro Max yang terintegrasi dengan sensor, overlay, audio, dan Dynamic Island.
- Action Button Kustom & Goyangkan HP (Shake Action): pilih 1 dari 10 aksi cepat dan picu dari Dynamic Island atau dengan menggoyangkan ponsel.
- Live Activity Timer Fokus di Dynamic Island: hitung mundur langsung di tompel dengan notifikasi & getar penanda saat selesai.
- Mode StandBy OLED: jam meja layar penuh hitam pekat dengan mode merah malam, watt pengisian daya, suhu baterai, dan FPS.
- Night Shift & Redup Ekstra tanpa root, serta mode Layar Tetap Menyala (Always Awake).
- Background Sounds: pemutar suara latar fokus (Hujan, White Noise, Brown Noise, Ombak) 100% offline.
- Pengingat Batas Cas 70–95% & pemantau kesehatan tegangan baterai.
- Kontrol Senter Pro (atur intensitas pada Android 13+, kedip darurat SOS) dan peluncur Kamera Foto/Video cepat.
- Waterpass Level & Kompas menggunakan sensor percepatan dan magnet asli perangkat.
- Privasi Papan Klip (Clipboard Guard) dengan pembersihan sekali ketuk maupun otomatis 60 detik.

## 1.6.1 - 2026-12-11
Penyempurnaan Dynamic Island bergaya iPhone 17 / 18 Pro Max.
- Tampilan kapsul saat idle kini dibuat lebih pendek dan hitam pekat mulus tanpa titik atau lingkaran kamera di dalamnya, sehingga hanya memanjang saat ada notifikasi, musik, atau pengisian daya.
- Titik kuning rekam layar dibuat lebih kecil, statis di sisi kanan, dan hanya muncul ketika perekaman sedang berjalan.

## 1.6.0 - 2026-12-11
Pembaruan besar: Dynamic Island ala iPhone 18 Pro Max, tampilan Liquid Glass, perbaikan FPS dengan dukungan Root & Shizuku, firewall offline ketat, dan penyempurnaan overlay.
- Dynamic Island (Android 8+): kapsul OLED hitam pekat bergaya iPhone 18 Pro Max dengan lensa kamera safir & sensor IR samar, otomatis mengikuti posisi kamera depan (kiri, tengah, kanan), dapat digeser dan diperpanjang secara horizontal tanpa membesar ke atas, serta titik kuning rekam layar statis di sisi kanan.
- Tampilan Liquid Glass menyeluruh di aplikasi dan overlay, ditambah profil pembuat Khimdev serta tautan salin teks untuk bahan Test FPS Google Drive.
- Perbaikan pembacaan FPS real-time untuk Shizuku dan akses Root / ADB Root.
- Firewall mode offline ketat: seluruh aplikasi termasuk sistem dan layanan Google diputus internetnya kecuali aplikasi yang sedang dibuka di layar, dan langsung tertutup lagi saat ditutup atau kembali ke Beranda.
- Bola FPS saat merekam kini menampilkan bintang RGB yang berputar perlahan, menu overlay dibuat ringkas kembali, dan gulir pada halaman Info tidak lagi memantul.

## 1.5.2 - 2026-11-27
Bola dengan bintang RGB saat merekam, dan perekam yang lebih tahan saat berpindah aplikasi.
- Bola saat merekam: latar kembali hitam seperti biasa. Yang muncul hanya sebuah bintang lima sudut yang digambar sebagai garis pinggir saja (tengahnya kosong), berwarna RGB yang berputar dengan sedikit cahaya di sekitarnya. Bintang itu hanya ada selama merekam; angka FPS dan cincin baterai tidak berubah.
- Rekaman yang berhenti saat pindah aplikasi: penyebab pastinya belum bisa saya pastikan tanpa laporan dari HP, jadi perekam kini tahan terhadap tiga kemungkinan: (1) Android menghentikan proyeksi layar (misalnya layanan lain seperti mode game mulai merekam): perekam mengambil proyeksi baru dari izin yang sama dan melanjutkan di file yang sama, sampai 3 kali (sebelum Android 14), dan audio internal disambung ulang; (2) gambar berhenti mengalir (layar virtual macet, atau layar diam pada encoder yang tidak mengulang frame): bila tidak ada gambar baru lebih dari 3,5 detik, layar virtual dibuat ulang; (3) yang tidak bisa dipulihkan (layanan dimatikan sistem, encoder gagal) kini disebut alasannya di notifikasi hasil dan di Laporan rekaman terakhir.
- Laporan rekaman terakhir kini memuat kejadian di sekitar gangguan: proyeksi dihentikan sistem (dengan nama aplikasi yang sedang di depan), perubahan layar (rotasi, refresh rate), dan berapa kali dipulihkan.
- Pengatur irama audio bisa menerima sumber suara internal yang baru tanpa kehilangan urutan (dipakai saat proyeksi diganti); ada uji barunya.
- Tanda tangan sama; pasang di atas versi lama. Belum dicoba di perangkat.

## 1.5.1 - 2026-11-27
Perbaikan: perekam gagal mulai dengan pesan "Invalid media projection".
- Penyebab: Android 11 membatalkan izin rekam layar (proyeksi) bila ada yang mengganggunya sebelum layar virtual dibuat, misalnya ada sesi rekam atau siar layar lain yang mulai. Perekam lama mengambil izin lebih dulu lalu menyiapkan encoder selama beberapa detik, jadi jendela waktu untuk batal itu panjang. Pesan itu berasal dari sistem Android (DisplayManagerService), bukan dari bahasa pemrograman aplikasi.
- Sekarang urutannya dibalik: encoder video dan audio, pemotong file, dan utas disiapkan lebih dulu, lalu izin diambil dan layar virtual dibuat seketika. Bila Android masih menyatakan proyeksi tidak valid, perekam mengambil proyeksi baru dari izin yang sama dan mencoba lagi sampai 3 kali (sebelum Android 14; sejak Android 14 satu izin hanya boleh dipakai sekali).
- Sumber suara (internal dan mikrofon) dibuat setelah layar virtual ada. Bila keduanya gagal, rekaman jalan tanpa suara dan diberi tahu.
- Daftar encoder HP dipanaskan sementara dialog izin masih tampil, jadi tidak memperpanjang waktu mulai.
- Laporan rekaman terakhir kini juga dibuat untuk rekaman yang gagal mulai, lengkap dengan catatan tiap percobaan proyeksi dan waktunya. Pesan gagal juga lebih jelas.
- Bendera "berhenti" yang basi dari rekaman sebelumnya tidak lagi bisa membatalkan rekaman berikutnya; kegagalan memulai layanan latar depan tidak lagi mematikan aplikasi.
- Tanda tangan sama; pasang di atas versi lama.
- Belum dicoba di perangkat. Bila masih gagal, salin Laporan rekaman terakhir di Pengaturan perekam layar.

## 1.5.0 - 2026-11-22
Perbaikan perekam layar dan audio, dukungan Android 8 sampai 17, bola RGB saat merekam, bola tetap terlihat saat tangkap layar.
- Audio perekam ditulis ulang. Sebelumnya perekam menunggu data dari sumber suara; bila sumber itu diam (terutama suara internal saat belum ada suara), seluruh rekaman bisa kehilangan audio atau macet. Sekarang audio berjalan mengikuti jam: hening disisipkan bila sumber tidak mengirim data, suara asli dipakai begitu ada, sumber yang mati dilaporkan dan sisanya direkam sunyi. Internal + mikrofon dicampur dengan batas keras agar tidak pecah. Diuji dengan simulasi: sumber diam, sumber mati, macet 800 ms, ledakan data, dan drift jam 200 ppm selama 10 menit.
- Ukuran video selalu kelipatan 16, ukuran yang paling aman untuk encoder hardware (ukuran ganjil bisa membuat gambar bergeser atau hijau di sebagian HP).
- Laporan rekaman terakhir di Pengaturan perekam layar: encoder yang dipakai, status tiap sumber suara (jumlah data dan puncak suara, tanda SUNYI bila aplikasi yang direkam melarang perekaman suaranya), peringatan, dan alasan berhenti. Ada tombol Salin untuk dikirim bila ada yang janggal.
- Android 8 dan 9 kini bisa merekam: video dan mikrofon, disimpan di Movies/Wakana Kinme (minta izin penyimpanan) atau folder pilihan. Suara internal butuh Android 10 ke atas dan pilihannya diredupkan di HP yang lebih lama.
- Layar izin tidak lagi mengulang pertanyaan saat layar diputar, dan meminta izin mikrofon dan penyimpanan sekaligus.
- Bola berubah menjadi roda warna RGB yang berputar selama merekam, jadi kelihatan jelas sedang merekam. Bola ikut terlihat di hasil rekaman. Bila bola sedang disembunyikan, ia muncul lagi saat rekaman dimulai.
- Tangkap layar tidak lagi menyembunyikan bola: angka FPS tetap terlihat di hasil tangkapan. Perilaku lama bisa dinyalakan di Pengaturan overlay (Sembunyikan bola saat tangkap layar).
- Kompatibilitas Android 8 sampai 17: minimal Android 8 (sebelumnya Android 7). Kode diaudit dengan mengompilasi terhadap SDK Android 8, 9, 10, 12, 13, 14, 15, 16 dan 17: tidak ada pemanggilan yang hilang, dan semua pemanggilan khusus versi baru berada di balik pemeriksaan versi. Kunci layar dan tangkap layar butuh Android 9; Bersihkan RAM tanpa Shizuku tidak bekerja di Android 14 ke atas (aturan Android) dan aplikasi memberi tahu; layanan aksesibilitas ditandai sebagai alat aksesibilitas (diminta Android 17 bila mode Perlindungan Lanjutan aktif; mode itu juga memblokir pemasangan dari luar Play Store). Rincian per versi di docs/KOMPATIBILITAS.md.
- Uji baru: pengatur irama audio (ChunkPacer) disimulasikan dengan sumber yang diam, mati, macet, drift, dan campuran; uji ini terbukti gagal bila kodenya dirusak sengaja.
- Tanda tangan sama dengan versi sebelumnya, jadi bisa dipasang langsung di atas tanpa uninstall.
- Belum dicoba di perangkat; hanya Android 11 yang bisa dicoba pemilik. Bila perekam masih bermasalah, salin Laporan rekaman terakhir.

## 1.4.0 - 2026-11-22
Baru: perekam layar, serta ping dan kecepatan internet di halaman Info.
- Perekam layar (butuh Android 10 atau lebih baru). Mulai dan berhenti lewat tombol Rekam di menu bola (halaman Layar), kartu Perekam layar di dashboard, atau tab Fitur. Notifikasi punya tombol Berhenti. Android menanyakan izin merekam layar setiap kali mulai.
- Pengaturan lengkap di dashboard (Perekam layar > Pengaturan): ukuran layar (Asli, 900p sampai 240p, atau kustom), bit rata-rata video 1 sampai 50 Mbps dengan penjelasan tiap pilihan, pengodean H.264, MPEG_4_SP dan H.265 (HEVC) dengan penjelasan detail dan status dukungan di HP ini, frame rate 15 sampai 120 fps, rekam audio, bit rata-rata audio 64 sampai 320 kbps, tingkat sampel 16 sampai 48 kHz, saluran stereo atau mono, sumber suara (internal, internal + mikrofon, mikrofon), dan lokasi penyimpanan (Movies/Wakana Kinme atau folder pilihan).
- File baru otomatis (bisa on atau off): saat ukuran file mencapai batas yang diketik (100 sampai 4000 MB; angka di luar itu tidak diterima dan dikembalikan), rekaman lanjut ke file berikutnya tanpa berhenti dan tanpa celah, sehingga bagian yang berisi momen montage mudah dipisah. Tanpa fitur ini satu file berhenti otomatis di 4000 MB (batas file MP4).
- Encoder, ukuran, frame rate, dan bit rate dicocokkan dengan kemampuan HP. Bila pilihanmu tidak didukung, aplikasi menurunkannya otomatis dan memberi tahu; bila encoder gagal dibuat, dicoba pengaturan yang lebih sederhana lalu H.264. Penyimpanan hampir penuh menghentikan rekaman dengan aman.
- Ping dan kecepatan: baris baru di halaman Info (Ping, Unduh, Unggah), hanya mengukur saat halaman itu terbuka. Ping 0 sampai 9999 ms (lama sambungan TCP ke target), kecepatan dalam MB/s atau Mbps. Target dan satuan diatur di Pengaturan overlay > Info jaringan.
- Izin baru: Mikrofon (diminta saat mulai merekam dengan suara) dan Internet (hanya untuk ping).
- Uji baru: pemotong file otomatis disimulasikan 40 kali dengan jeda acak, plus uji batas ukuran, audio, jam audio-video, dan jaringan.
- Tanda tangan sama dengan versi sebelumnya, jadi bisa dipasang langsung di atas tanpa uninstall.
- Belum dicoba di perangkat. Mesin perekam memakai API Android yang tidak bisa dijalankan di lingkungan pembuatan; daftar uji ada di docs/PEREKAM.md.

## 1.3.1 - 2026-11-19
Perbaikan: firewall yang tidak mau dimatikan.
- Firewall sekarang benar-benar mati saat dimatikan, lewat tombol di menu bola, tombol di tab Fitur, maupun tombol Matikan di notifikasi. Penyebabnya: Android menahan layanan VPN selama terowongan VPN-nya masih terbuka, jadi perintah berhenti biasa tidak pernah sampai menutupnya dan firewall jalan terus. Sekarang terowongan ditutup lebih dulu, baru layanan dihentikan. Tombol di menu ikut berubah seketika.
- Bila firewall dicabut sistem (misalnya VPN lain dinyalakan) atau gagal dibangun ulang, terowongan juga ditutup, tidak dibiarkan terbuka.
- Bila firewall dinyalakan lagi sesaat setelah dimatikan, notifikasinya dibuat ulang dengan benar.
- Tanda tangan sama dengan 1.3.0, jadi pembaruan ini bisa dipasang langsung di atas 1.3.0 tanpa uninstall.
- Uji baru: tests/firewall_stop_guard.py menjaga aturan penutupan terowongan (gagal pada kode 1.3.0, lulus pada 1.3.1).

## 1.3.0 - 2026-11-14
Firewall privasi, halaman Info dengan pembersih RAM, dan volume penuh untuk headset. Ukuran overlay dan halaman Aksi tidak berubah.
- Firewall privasi tanpa root (VPN lokal): tombol Firewall di halaman Layar, di slot ketiga di bawah kecerahan. Saat menyala, semua aplikasi termasuk Google diputus internetnya dan hanya aplikasi yang sedang dibuka yang online; pindah aplikasi, internetnya ikut pindah, sehingga aplikasi lain tidak bisa menampilkan status online. Di layar utama dan di aplikasi Wakana sendiri semuanya diblokir. Pengecualian (selalu boleh online, mis. Google Play Services) dipilih di tab Fitur. Android meminta izin VPN satu kali. Butuh layanan aksesibilitas. Notifikasi dan pesan baru tidak masuk selama firewall menyala.
- Halaman Info (tab keempat di menu): RAM terpakai, CPU (butuh Shizuku), daya dalam Watt dengan tanda + saat mengisi dan − saat dipakai, dan suhu baterai. Hanya mengukur saat halaman Info terbuka; tab lain atau menu tertutup berarti pengukurannya mati. Ring baterai dan FPS tetap berjalan seperti biasa.
- Tombol Bersihkan RAM di halaman Info: menutup proses latar aplikasi yang kamu pasang (bukan aplikasi di depan, launcher, keyboard, layanan Google, dan Wakana), dan dengan Shizuku juga membuang semua proses cache.
- Volume media dengan headset kabel: Android membatasi volume dan menahan kenaikannya tanpa dialog saat yang menaikkan adalah aplikasi lain. Sekarang slider Media menawarkan melepas batas itu (sama seperti menekan OK pada peringatan sistem) lewat Shizuku, atau memunculkan peringatan sistem bila Shizuku tidak ada. Ada opsi Selalu izinkan di Fitur > Volume. Pelepasan lewat Shizuku baru diverifikasi untuk Android 11.
- Kunci tanda tangan sekarang dibuat dari satu kata kunci (tools/make_key.py), jadi kunci yang sama bisa dibuat ulang kapan saja dan pembaruan tetap bisa dipasang di atas versi lama. Proyek disusun ulang dari nol; karena kunci baru, versi lama harus di-uninstall dulu sekali.

## 1.2.0 - 2026-11-01
Logo dan foto asli dipasang, ring baterai di bola, dan menu saat HP berdiri dipindah ke tengah layar.
- Logo asli dan foto dashboard dari bahan yang kamu kirim dipakai sebagai ikon aplikasi (penuh kiri-kanan, termasuk ikon adaptif dan monokrom), banner dashboard 16:5, dan foto profil. Gambar dipasang tetap; fitur ganti foto dan ganti nama dihapus.
- Ring baterai di pinggir bola FPS: panjang ring = sisa baterai, tanpa angka baterai. Warna 100-90 pink, 89-80 ungu, 79-50 hijau, 49-25 kuning, 24-0 merah. Angka di tengah tetap hanya FPS.
- Suhu baterai mencapai 40 °C (batas bisa diatur 35-50 °C): ring berkedip merah, warna baterai, merah, warna baterai, merah, warna baterai, lalu jeda 5 detik, diulang sampai suhu turun. Kembali normal saat suhu 0,5 °C di bawah batas supaya tidak berkedip-kedip di sekitar batas.
- Sedang mengisi daya: ring berkedip biru dengan pola yang sama. Panas dan mengisi daya bersamaan: biru 3 kali, jeda 5 detik, merah 3 kali, jeda 5 detik, bergantian sampai normal.
- Menu saat HP berdiri sekarang di tengah layar dan tetap di sisi kiri atau kanan sesuai bola. Tinggi menu bisa diatur 20-80% di Pengaturan overlay. Posisi saat HP mendatar tidak berubah (diuji identik dengan v1.1.0 pada 20.000 kasus acak).
- Pengaturan overlay: kartu Ring baterai (saklar, batas suhu, tombol uji kedip suhu, cas, dan keduanya) dan pilihan posisi menu "Sisi layar" atau "Dekat bola".

## 1.1.0 - 2026-11-01
Menu bola diperkecil dan dibuat enak untuk satu tangan. Semua fitur lama tetap ada.
- Menu jadi kartu kecil (lebar 240 dp, tidak lagi memenuhi layar) dengan tiga halaman lewat tab di bagian bawah: Aksi, Layar, dan Suara.
- Aksi: kotak 3x3 dengan tombol besar. Baris paling bawah (paling dekat ibu jari) adalah Kembali, Beranda, Terbaru, urutan sama seperti tombol Android. Di atasnya Notifikasi, Panel cepat, Kunci, lalu Tangkapan, Daya, Senter.
- Layar: kecerahan (dengan saklar otomatis), Rotasi, Auto FPS, dan refresh rate. Suara: volume media, dering, notifikasi, alarm, dan Ring/Getar/Mute.
- Menu muncul di sudut bawah layar pada sisi bola (zona ibu jari, bawaan) atau di samping bola, dan latar tidak lagi digelapkan banyak. Ketuk di luar menu atau ketuk bola lagi untuk menutup.
- Pengaturan overlay: ukuran menu (Kecil, Sedang, Besar) dan posisi menu (Sisi layar atau Dekat bola).
- Gestur bola (opsional, bawaan mati): ketuk dua kali dan tahan bisa dipasang ke Kembali, Beranda, Terbaru, Notifikasi, Panel cepat, Menu daya, Kunci layar, atau Tangkapan layar tanpa membuka menu.
- Bola disembunyikan sebentar saat tangkapan layar supaya tidak ikut terpotret. Posisi awal bola kini di bagian bawah layar.

## 1.0.0 - 2026-10-30
Versi pertama.
- Bola melayang hitam dengan angka FPS putih di tengah, bisa digeser, menempel ke tepi, ukuran dan transparansi bisa diatur, bisa disembunyikan sementara.
- Ketuk bola membuka menu gaya AssistiveTouch: Beranda, Kembali, Terbaru, Notifikasi, Panel cepat, Kunci layar, Tangkapan layar, Menu daya (lewat layanan aksesibilitas).
- Kontrol: kecerahan, volume per aliran (media, dering, notifikasi, alarm), rotasi otomatis, suara notifikasi (Ring, Getar, Mute), refresh rate layar, senter.
- FPS terukur dari data SurfaceFlinger lewat Shizuku (per aplikasi, dengan cadangan penghitung layar). Tanpa Shizuku bola menampilkan tanda strip, bukan angka palsu.
- Dashboard dengan banner 16:5, kartu status FPS, status Shizuku, daftar fitur, dan status izin. Tab Beranda, Fitur, dan Profil.
- Sistem fitur modular (FeatureRegistry), pengaturan tersimpan lokal, diagnostik yang bisa disalin, riwayat versi di dalam aplikasi.
