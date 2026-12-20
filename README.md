# Wakana Kinme Ai Servise

Utilitas sistem Android bergaya **Liquid Glass** (OLED gelap) yang ringan dan modular: **Dynamic Island ala iPhone 17 / 18 Pro Max** (Android 8–17, Portrait & Landscape), bola melayang AssistiveTouch dengan pemantau FPS real-time (Shizuku & Root) dan ring baterai, firewall privasi offline ketat, perekam layar multi-segmen, serta 11 fitur produktivitas Pro Max.

> **Versi saat ini:** `1.9.30` (`versionCode 10930`) · Paket: `com.WakanaKinme.Khimdev` (namespace `com.wakanakinme.aiservise`) · Android 8.0 sampai 17 (`minSdk 26`, `targetSdk 36`).

## 1. Fitur Utama (hingga v1.9.30)

### Dynamic Island ("Tompel" Gaya iPhone 17 / 18 Pro Max)
- **Kapsul OLED mulus:** Hitam pekat tanpa titik palsu saat idle; memanjang/melebar mulus dengan animasi spring saat ada notifikasi, musik/video, timer fokus, atau pengisian daya.
- **3 Mode Terpisah Total (Berdiri, Miring Kiri, Miring Kanan):** Setiap orientasi (`Portrait`, `ROTATION_90`, `ROTATION_270`) punya pengaturan sendiri-sendiri — On/Off per mode, panjang (`65–150%`), tebal (`20–48 dp`), perataan kamera, geser X/Y, posisi titik indikator rekam (`0–100%`), serta tembus sentuhan tanpa saling memengaruhi.
- **Pratinjau Langsung & Otomatis Ikuti Posisi HP:** Atur tiap mode secara aman lewat tab khusus & pratinjau langsung sementara; saat pratinjau dimatikan, Island otomatis mengikuti posisi HP sekarang dan bersembunyi di orientasi yang dimatikan.
- **Pelacakan Kamera Presisi & Flip 180° Instan:** Cache `DisplayCutout` terpisah per orientasi dan dipantau dengan `DisplayListener` sehingga pergantian Miring Kiri ↔ Miring Kanan langsung akurat.
- **Musik & Video Dinamis Tanpa Tarik Logo Apk Lain:** Saat memutar musik atau menonton video (termasuk tanpa izin notifikasi), kapsul tetap beranimasi dinamis dengan equalizer bersih tanpa menarik ikon peluncur aplikasi lain.
- **Titik indikator rekam gaya iPhone:** Pilihan warna **Oranye iPhone (bawaan)**, Kuning, Merah, atau Hijau. Posisi bawaan berada dekat tengah agak kanan (`58%` di mode berdiri, dekat tengah di mode miring) dan kini bisa digeser bebas per orientasi (`0–100%`).
- **Privasi notifikasi (Logo saja, tanpa teks):** Notifikasi masuk (termasuk WhatsApp/chat) tidak pernah menampilkan isi pesan; jika ikon tidak tersedia, kapsul tetap hitam kosong.
- **Expanded Liquid Glass Hub:** Ketuk tompel untuk membuka panel cepat (FPS, RAM, baterai/suhu/Watt, kontrol musik, status firewall, Rekam, Senter, Action Button, StandBy, Timer Fokus, Night Shift).

### Bola Melayang & Menu AssistiveTouch
- **Bola FPS + Ring Baterai:** Lingkaran Hitam / Putih / Perak (36–96 dp, transparansi 30–100%), ring baterai berkode warna (pink, ungu, hijau, kuning, merah) lengkap dengan kedipan suhu tinggi dan pengisian daya, serta bintang RGB berputar perlahan saat merekam layar.
- **Menu bola 3x3:**
  - **Aksi:** Tangkapan layar, Menu daya, Senter / Notifikasi, Panel cepat, Kunci layar / Kembali, Beranda, Terbaru.
  - **Layar:** Kecerahan (+ otomatis), **Overlay 1: Monitor Hardware (CPU/GPU/Baterai + ketuk Detail RAM/Swap, Core, FPS desimal, PWR)**, **Overlay 2: Grafik FPS, ms, PING, UP/DOWN + Sinyal dBm & Jitter ±ms**, **Wi-Fi Low-Latency (Cloud Game)**, **Auto Tap Otomatis (1–20 titik berurutan, pengatur ms, auto-stop 2 detik saat tersentuh tangan)**, **Istri AI Wakana (ON/OFF + Chat)**, **Terjemah Layar Game (JP/EN/CN/KR → ID via gelembung `文A`)**, Rotasi, Auto FPS, **Firewall**, Refresh Rate (Hz), Mode **StandBy OLED**.
  - **Suara:** Volume media (+ lepas batas aman headset), dering, notifikasi, alarm, Ring/Getar/Mute, **Penguat Suara (+0..+12 dB) & Bass Boost** berbasis DSP bawaan Android (0% beban CPU), serta pemutar suara latar fokus.
  - **Info:** RAM, CPU, daya Watt, suhu baterai, **Bersihkan RAM**, Ping TCP & kecepatan jaringan real-time.
- **Kontrol Visibilitas SS & Rekam:** Saklar On/Off terpisah untuk menampilkan atau menyembunyikan otomatis bola & Dynamic Island saat tangkap layar (SS) maupun saat perekaman layar.

### Suite iPhone 17 / 18 Pro Max (11 Fitur Terintegrasi)
1. **Action Button Kustom & Shake Action:** Pilih 1 dari 10 aksi cepat (Senter, Kamera Foto/Video, Rekam Layar, Mode Hening, Kunci Layar, SS, Firewall, StandBy OLED, Timer Fokus) dari hub atau goyangan ponsel.
2. **Live Activity Timer Fokus:** Hitung mundur langsung di Dynamic Island beserta notifikasi & getaran selesai.
3. **Mode StandBy OLED:** Jam meja layar penuh hitam pekat dengan mode merah malam, watt pengisian, suhu baterai, dan FPS.
4. **Night Shift & Redup Ekstra + Always Awake:** Filter layar hangat & peredup tambahan tanpa root, serta pengunci layar tetap menyala.
5. **Background Sounds (Offline):** Pemutar suara fokus (Hujan, White Noise, Brown Noise, Ombak) 100% lokal tanpa internet.
6. **Pengingat Batas Cas (70–95%) & Kesehatan Tegangan:** Peringatan getar + notifikasi saat baterai mencapai target pengisian.
7. **Senter Pro & SOS:** Atur tingkat kecerahan flash (Android 13+) dan kedipan darurat SOS.
8. **Peluncur Kamera Instan:** Akses cepat mode foto maupun video.
9. **Waterpass Level & Kompas:** Pengukur kemiringan dan arah kompas langsung dari sensor asli perangkat.
10. **Clipboard Privacy Guard:** Pembersih papan klip sekali ketuk dan auto-clear 60 detik.
11. **Launcher, Widget & Ikon (iPhone 18 · Android 17/18 · Waifu, 100% Opsional):** Launcher Liquid Glass dengan 3 tema (**iPhone 18**, **Android 17/18 Expressive**, **Waifu Sakura**), **Gaya Icon Bar Sistem** terpisah, Dock mengambang, Spotlight Search, halaman kustom, Perpustakaan Aplikasi berkategori, & **Ganti Wallpaper Galeri**; widget **Info Spesifikasi HP `4×4`, `Panjang`, atau `Kombo`** berlayout padat penuh layar (Model HP, Hz maks layar terdeteksi, 4 ring Baterai/RAM/CPU/GPU, Watt/°C/V/FPS, Ping/Net, & **Bersih RAM**), **Android 17/18 At-a-Glance**, **Waifu Companion & Widget Foto 4×4 / 6×4 / 4×6** lengkap dengan **kata semangat harian ("Sayang" & "Ayank") + foto Wakana**, serta **CPU & GPU Tiap Core** saat Shizuku/ADB/Root aktif (total 9 widget Android asli siap pasang ke beranda HP biasa); 6 gaya ikon (**Asli HP**, **Squircle**, **Dark Glass**, **Tinted**, **Android 18**, **Waifu Pastel**) dengan proporsi natural tanpa zoom; serta penyesuaian refresh rate maksimum layar (120–244+ Hz) dan polling 2.0–5.0 detik yang berhenti otomatis saat di latar belakang.

### Perekam Layar, FPS Real-Time & Firewall Privasi
- **Perekam Layar (Android 8+):** Video MP4 (H.264 / H.265 HEVC / MPEG_4_SP), audio internal (Android 10+), mikrofon, atau campuran keduanya dengan pemotong segmen file otomatis (100–4000 MB).
- **FPS Terukur (Shizuku & Root):** Mengambil data frame SurfaceFlinger asli aplikasi aktif (atau page flip layar); menampilkan `–` jika izin belum tersedia (tidak pernah menampilkan angka palsu).
- **Firewall Privasi Offline Ketat (VPN lokal, tanpa root):** Memutus akses internet seluruh aplikasi termasuk sistem/Google kecuali aplikasi yang sedang dibuka di layar (serta daftar pengecualian pengguna).

### Ringan, Hemat Sumber Daya & Cadangan Pengaturan (.json)
- Pengukuran RAM hanya aktif saat panel/hub dibuka; interval pembaruan latar belakang efisien.
- Loop animasi equalizer dan bintang RGB berhenti otomatis ketika overlay disembunyikan.
- Ikon notifikasi dan sampul media diperkecil secara otomatis demi menekan pemakaian RAM dan tekstur GPU.
- **Cadangan Pengaturan (.json):** Simpan dan muat ulang seluruh setelan secara manual lewat pemilih file sistem (di tab **Profil**) tanpa izin penyimpanan tambahan; file cadangan dari versi lama langsung terbaca pada APK versi baru.

## 2. Struktur Project
```text
WakanaKinmeAiServise
├─ gradle/                    libs.versions.toml, Gradle Wrapper
├─ build.gradle.kts           konfigurasi root Gradle
├─ settings.gradle.kts        modul `:app`
├─ version.properties         VERSION_NAME & VERSION_CODE (1.9.9 / 10909)
├─ app/
│  ├─ build.gradle.kts        konfigurasi Android & Jetpack Compose Material 3
│  └─ src/main/
│     ├─ AndroidManifest.xml
│     ├─ aidl/                AIDL Shizuku (moe/shizuku/server)
│     ├─ assets/              changelog.txt
│     └─ kotlin/com/wakanakinme/aiservise/
│        ├─ app/              MainActivity, MainViewModel, OverlaySettingsActivity, RecorderSettingsActivity
│        ├─ access/           WakanaAccessibilityService
│        ├─ ai/               AppCheckInit, WakanaAiClient, WakanaCommandExecutor, WakanaVoiceService, WakanaSubtitleOverlay, WakanaAssistantState
│        ├─ core/             ApiCompat, Changelog, CpuMath, Dbg, Diag, NetMath, Perms, PowerMath
│        ├─ data/             Prefs, PrefsBackup
│        ├─ features/         FeatureRegistry, AudioBoostEngine/Feature & modul kontrol cepat
│        ├─ firewall/         FirewallVpnService, VpnPermissionActivity
│        ├─ fps/              FpsDetector, FrameMonitor, FpsRepository, ForegroundTracker
│        ├─ launcher/         IosLauncherActivity, IosLauncherManager, IosIconRenderer, IosLauncherWidgets, IosHomeWidgets, IosRecentsActivity, WeatherRepository, CustomImageStore, SystemTelemetryReader
│        ├─ overlay/          OverlayService, OverlayController, DynamicIslandController, DynamicIslandView, CutoutDetector, WakanaNotificationService, FpsBubbleView, ScreenTintOverlay
│        ├─ pro/              ProFeatures, ProFeaturesEngine, StandByActivity
│        ├─ record/           ScreenRecorder, CfrSurfacePacer, RecorderService, MediaSegmentSink, SegmentRotator
│        ├─ shizuku/          ShizukuManager, ShellCommandRunner
│        └─ ui/               theme, components, overlay custom views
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
