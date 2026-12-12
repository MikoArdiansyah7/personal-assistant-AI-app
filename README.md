# Wakana Kinme Ai Servise

Utilitas sistem Android bergaya **Liquid Glass** (OLED gelap) yang ringan dan modular: **Dynamic Island ala iPhone 17 / 18 Pro Max** (Android 8–17, Portrait & Landscape), bola melayang AssistiveTouch dengan pemantau FPS real-time (Shizuku & Root) dan ring baterai, firewall privasi offline ketat, perekam layar multi-segmen, serta 11 fitur produktivitas Pro Max.

> **Versi saat ini:** `1.8.2` (`versionCode 10802`) · Paket: `com.WakanaKinme.Khimdev` (namespace `com.wakanakinme.aiservise`) · Android 8.0 sampai 17 (`minSdk 26`, `targetSdk 36`).

## 1. Fitur Utama (hingga v1.8.2)

### Dynamic Island ("Tompel" Gaya iPhone 17 / 18 Pro Max)
- **Kapsul OLED mulus:** Hitam pekat tanpa titik palsu saat idle; memanjang/melebar mulus dengan animasi spring saat ada notifikasi, musik, timer fokus, atau pengisian daya.
- **Otomatis mengikuti kamera Portrait & Horizontal:** Mendeteksi lubang kamera depan (`DisplayCutout` & rotasi layar) saat berdiri maupun saat miring ke **kiri (`ROTATION_90`)** dan **kanan (`ROTATION_270`)**, membentuk kapsul vertikal tepat di sisi kamera.
- **Posisi Portrait & Horizontal terpisah:** Pengaturan perataan (`Auto`, `Kiri`, `Tengah`, `Kanan` di Portrait; `Auto`, `Kiri`, `Kanan` di Horizontal) dan offset X/Y terpisah, plus bisa digeser langsung dengan jari.
- **Ukuran Panjang & Tebal terpisah:** Atur panjang tompel (`65–150%`) sekaligus besar/tebal (`20–48 dp`) agar kamera depan yang lebih besar tertutup sempurna.
- **Titik indikator rekam gaya iPhone:** Pilihan warna **Oranye iPhone (bawaan)**, Kuning, Merah, atau Hijau. Otomatis berada di kanan saat berdiri, **di atas** saat horizontal kiri, dan **di bawah** saat horizontal kanan.
- **Privasi notifikasi (Logo saja, tanpa teks):** Notifikasi masuk (termasuk WhatsApp/chat) hanya menampilkan **logo aplikasi** di dalam tompel tanpa teks maupun isi pesan.
- **Tembus Sentuhan saat Horizontal (Anti-Senggol):** Opsi agar tompel tetap terlihat saat bermain game horizontal namun sentuhan langsung tembus ke layar.
- **Expanded Liquid Glass Hub:** Ketuk tompel untuk membuka panel cepat (FPS, RAM, baterai/suhu/Watt, kontrol musik, status firewall, Rekam, Senter, Action Button, StandBy, Timer Fokus, Night Shift).

### Bola Melayang & Menu AssistiveTouch
- **Bola FPS + Ring Baterai:** Lingkaran Hitam / Putih / Perak (36–96 dp, transparansi 30–100%), ring baterai berkode warna (pink, ungu, hijau, kuning, merah) lengkap dengan kedipan suhu tinggi dan pengisian daya, serta bintang RGB berputar perlahan saat merekam layar.
- **Menu bola 3x3:**
  - **Aksi:** Tangkapan layar, Menu daya, Senter / Notifikasi, Panel cepat, Kunci layar / Kembali, Beranda, Terbaru.
  - **Layar:** Kecerahan (+ otomatis), Rotasi, Auto FPS, **Firewall**, Refresh Rate (Hz), Mode **StandBy OLED**.
  - **Suara:** Volume media (+ lepas batas aman headset), dering, notifikasi, alarm, Ring/Getar/Mute, **Penguat Suara (+0..+12 dB) & Bass Boost** berbasis DSP bawaan Android (0% beban CPU), serta pemutar suara latar fokus.
  - **Info:** RAM, CPU, daya Watt, suhu baterai, **Bersihkan RAM**, serta Ping TCP & kecepatan jaringan real-time.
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
├─ version.properties         VERSION_NAME & VERSION_CODE (1.8.2 / 10802)
├─ app/
│  ├─ build.gradle.kts        konfigurasi Android & Jetpack Compose Material 3
│  └─ src/main/
│     ├─ AndroidManifest.xml
│     ├─ aidl/                AIDL Shizuku (moe/shizuku/server)
│     ├─ assets/              changelog.txt
│     └─ kotlin/com/wakanakinme/aiservise/
│        ├─ app/              MainActivity, MainViewModel, OverlaySettingsActivity, RecorderSettingsActivity
│        ├─ access/           WakanaAccessibilityService
│        ├─ core/             ApiCompat, Changelog, CpuMath, Dbg, Diag, NetMath, Perms, PowerMath
│        ├─ data/             Prefs, PrefsBackup
│        ├─ features/         FeatureRegistry, AudioBoostEngine/Feature & modul kontrol cepat
│        ├─ firewall/         FirewallVpnService, VpnPermissionActivity
│        ├─ fps/              FpsDetector, FrameMonitor, FpsRepository, ForegroundTracker
│        ├─ overlay/          OverlayService, OverlayController, DynamicIslandController, DynamicIslandView, CutoutDetector, WakanaNotificationService, FpsBubbleView, ScreenTintOverlay
│        ├─ pro/              ProFeatures, ProFeaturesEngine, StandByActivity
│        ├─ record/           ScreenRecorder, RecorderService, MediaSegmentSink, SegmentRotator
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
