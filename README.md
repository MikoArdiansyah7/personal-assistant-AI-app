# Wakana Kinme Ai Servise

Utilitas sistem & gaming Android bergaya **Liquid Glass** (OLED gelap) yang ringan dan modular: **Dynamic Island ala iPhone 17 / 18 Pro Max** (Android 8–17, Portrait & Landscape), bola melayang AssistiveTouch dengan pemantau FPS real-time (Shizuku & Root) dan ring baterai, **Game Space**, **Overlay HUD Hardware (dengan Sensor Virtual GPU & Suhu opsional)**, firewall privasi offline ketat, perekam layar multi-segmen, asisten suara AI, serta widget mandiri **Wakana Cuaca**.

> **Versi saat ini:** `1.9.69` (`versionCode 10969`) · Paket: `com.WakanaKinme.Khimdev` (namespace `com.wakanakinme.aiservise`) · Android 8.0 sampai 17 (`minSdk 26`, `targetSdk 36`).

## 1. Fitur Utama (hingga v1.9.69)

### Dynamic Island (Portrait & Landscape)
- **Kapsul OLED mulus:** Hitam pekat saat idle; memanjang/melebar dengan animasi spring saat ada notifikasi, musik/video, atau pengisian daya.
- **3 Mode Terpisah Total (Berdiri, Miring Kiri, Miring Kanan):** Setiap orientasi (`Portrait`, `ROTATION_90`, `ROTATION_270`) punya pengaturan sendiri — On/Off per mode, panjang (`65–150%`), tebal (`20–48 dp`), perataan kamera, geser X/Y, posisi titik indikator rekam (`0–100%`), serta tembus sentuhan.
- **Pratinjau Langsung & Flip 180° Instan:** Cache `DisplayCutout` terpisah per orientasi dengan `DisplayListener` sehingga pergantian Miring Kiri ↔ Miring Kanan tetap presisi.
- **Titik indikator rekam & privasi notifikasi:** Pilihan warna indikator rekam (Oranye, Kuning, Merah, Hijau). Notifikasi masuk hanya menampilkan logo tanpa isi teks demi privasi.
- **Expanded Liquid Glass Hub:** Ketuk kapsul untuk membuka panel ringkas berisi FPS, RAM, baterai/suhu/Watt, kontrol musik, status firewall, dan 3 tombol cepat (**Rekam**, **Firewall**, **Aplikasi**).

### Bola Melayang & Menu AssistiveTouch
- **Bola FPS + Ring Baterai:** Lingkaran Hitam / Putih / Perak (36–96 dp, transparansi 30–100%), ring baterai berkode warna dengan indikator suhu tinggi dan pengisian daya, serta bintang RGB saat merekam layar.
- **Menu bola 5 Tab (`Aksi`, `Layar`, `Alat`, `Suara`, `Info`) + Header FPS Live:**
  - **Aksi:** Tangkapan layar, Menu daya, Senter / Notifikasi, Panel cepat, Kunci layar / Kembali, Beranda, Terbaru.
  - **Layar:** Kecerahan (+ otomatis) & Refresh Rate (Hz), serta ikon cepat (`Rotasi`, `Auto FPS`, `Firewall`, `Rekam`).
  - **Alat:** **Overlay HUD** (**Monitor Hardware**, **Grafik FPS & Net**, **Monitor Proses**) serta **Utilitas Game & AI** (**Wi-Fi Low-Latency**, **Auto Tap 1–20**, **Terjemah Game**, **Istri AI Wakana**).
  - **Suara:** Volume media (+ lepas batas aman headset), dering, notifikasi, alarm, Ring/Getar/Mute, serta **Penguat Suara (+0..+12 dB) & Bass Boost** berbasis DSP bawaan Android.
  - **Info:** Kartu **Live FPS & Hz**, RAM, CPU, daya Watt, suhu baterai, **Bersihkan RAM**, Ping TCP & kecepatan jaringan real-time.
- **Kontrol Visibilitas SS & Rekam:** Saklar On/Off terpisah untuk menampilkan atau menyembunyikan otomatis bola & Dynamic Island saat tangkap layar (SS) maupun perekaman layar.

### Overlay HUD, Sensor Virtual & Game Space
- **Overlay 1 — Monitor Hardware:** Menampilkan CPU, GPU, baterai, suhu, dan Mode Detail (`#RAM` & Swap, `#CPU`, **`#GPU`**, frekuensi cluster, beban per core, `#FPS`, `#PWR`). Ring CPU, GPU, Baterai, bingkai kartu, dan baris `#RAM`/`#CPU`/`#GPU` otomatis berubah oranye/merah saat beban tinggi atau suhu berlebih.
- **Sensor Virtual (Auto-Fallback) pada Overlay 1:** Saklar ON/OFF agar perangkat dengan sensor kernel terbatas (seperti MediaTek Helio atau **Redmi 5 Plus / SD625**) tetap bisa memantau estimasi beban GPU, frekuensi GPU, dan suhu CPU/GPU berbasis suhu baterai:
  - Prioritas selalu **sensor asli HP** saat terbaca; estimasi virtual diberi tanda **`~`** (`~GPU`, `~xxxMHz` / `~x.xGHz`, `~xx.x°C`) dengan chip status **Asli / Virtual (~) / Kosong**.
  - Menyesuaikan otomatis arsitektur **Big.LITTLE** (dominan core besar + rasio clock) dan **Octa-Core simetris** (gabungan core aktif teratas + rata-rata + clock).
  - **Batas Maksimum GPU (MHz / GHz):** otomatis membaca `max_freq` asli kernel, atau bisa dikunci manual lewat preset/input angka (`0` = Auto, `200–5000` MHz / hingga **5 GHz**).
- **Overlay 2 — Grafik FPS & Jaringan:** FPS desimal, frame time (ms), PING, kecepatan UP/DOWN, dan grafik FPS real-time.
- **Overlay 3 — Monitor Proses:** Pemakaian RAM (MB) & CPU (%) per aplikasi dengan filter Semua / Sistem / Pengguna.
- **Game Space & Rincian RAM Lengkap:** Peluncur khusus game dengan pintasan cepat overlay/performa dan kartu rincian RAM fisik, terpakai, tersedia, zRAM, dan Swap.

### Perekam Layar, FPS Real-Time, Firewall, AI & Widget Cuaca
- **Perekam Layar (Android 8+):** Video MP4 (H.264 / H.265 HEVC / MPEG_4_SP), audio internal (Android 10+), mikrofon, atau campuran keduanya dengan pemotong segmen otomatis (100–4000 MB).
- **FPS Terukur (Shizuku & Root):** Mengambil data frame SurfaceFlinger asli aplikasi aktif; menampilkan `–` jika izin belum tersedia.
- **Firewall Privasi Offline Ketat (VPN lokal, tanpa root):** Memutus akses internet seluruh aplikasi kecuali aplikasi yang sedang dibuka dan daftar pengecualian pengguna.
- **Wakana AI & Terjemah Game:** Asisten suara opsional dengan perintah perangkat cepat serta terjemahan layar game sesuai permintaan.
- **Widget Cuaca Mandiri (`Wakana Cuaca`):** Widget Android asli yang bisa dipasang di launcher mana pun (kota Indonesia & Jepang dengan pencarian dan pembaruan otomatis).

### Ringan & Cadangan Pengaturan (.json)
- Pengukuran RAM hanya aktif saat panel/kartu dibuka; seluruh loop overlay berhenti otomatis saat fitur dimatikan atau di latar belakang.
- **Cadangan Pengaturan (`.json`):** Ekspor & impor otomatis mencakup seluruh preferensi aktif termasuk setelan **Sensor Virtual** & **batas maksimum GPU MHz** lewat pemilih file sistem (di tab **Profil**), tanpa izin penyimpanan tambahan. File cadangan dari versi lama tetap bisa dibaca dengan aman.

## 2. Struktur Project
```text
WakanaKinmeAiServise
├─ gradle/                    libs.versions.toml, Gradle Wrapper
├─ build.gradle.kts           konfigurasi root Gradle
├─ settings.gradle.kts        modul `:app`
├─ version.properties         VERSION_NAME & VERSION_CODE (1.9.69 / 10969)
├─ metadata.json              metadata aplikasi platform
├─ app/
│  ├─ build.gradle.kts        konfigurasi Android & Jetpack Compose Material 3
│  └─ src/main/
│     ├─ AndroidManifest.xml
│     ├─ aidl/                AIDL Shizuku (moe/shizuku/server)
│     ├─ assets/              changelog.txt
│     └─ kotlin/com/wakanakinme/aiservise/
│        ├─ app/              MainActivity, MainViewModel, GameSpaceTab, OverlaySettingsActivity, RecorderSettingsActivity, ProSuiteSection, RamDetailsCard
│        ├─ access/           WakanaAccessibilityService
│        ├─ ai/               AppCheckInit, GameScreenTranslator, WakanaAiClient, WakanaCommandExecutor, WakanaVoiceService, WakanaSubtitleOverlay, WakanaAssistantState
│        ├─ core/             ApiCompat, Changelog, CpuMath, Dbg, Diag, DisplayRefresh, MasterPowerController, NetMath, Perms, PowerMath
│        ├─ data/             Prefs, PrefsBackup
│        ├─ features/         FeatureRegistry, AudioBoostEngine/Feature, HudOverlayFeatures, RamDetailsReader & modul kontrol cepat
│        ├─ firewall/         FirewallVpnService, VpnPermissionActivity
│        ├─ fps/              FpsDetector, FrameMonitor, FpsRepository, ForegroundTracker & detektor SurfaceFlinger
│        ├─ launcher/         GameSpaceActivity, GameSpaceDialogs, GameSpaceManager, IosIconRenderer, IosLauncherManager, OriginOs7Material, WeatherRepository
│        ├─ overlay/          OverlayService, OverlayController, DynamicIslandController, DynamicIslandView, CutoutDetector, WakanaNotificationService, FpsBubbleView, HardwareHudOverlay, HardwareHudSampler, NetFpsGraphOverlay, ProcessHudOverlay, ProcessHudSampler, AutoTapOverlay, GameTranslateOverlay
│        ├─ pro/              WifiLowLatencyEngine
│        ├─ record/           ScreenRecorder, CfrSurfacePacer, RecorderService, MediaSegmentSink, SegmentRotator
│        ├─ shizuku/          ShizukuManager, ShellCommandRunner
│        ├─ ui/               theme, components (MonochromeComponents, HardwareVirtualSensorControls), overlay custom views
│        └─ weather/          WeatherWidgetProvider, WeatherWidgetConfigActivity
├─ docs/                      INSTALASI.md, SHIZUKU.md, KOMPATIBILITAS.md, PEREKAM.md
└─ CHANGELOG.md
```

## 3. Membangun APK
```bash
./gradlew :app:assembleDebug       # hasil APK di app/build/outputs/apk/debug/
```

## 4. Riwayat Perubahan & Pihak Ketiga
- Riwayat lengkap tersedia di `CHANGELOG.md` dan menu **Profil > Riwayat perubahan** di dalam aplikasi.
- **Shizuku-API** oleh RikkaW (lisensi MIT), diadaptasi ke Kotlin dan Gradle.
