# Wakana Kinme Ai Servise

Utilitas sistem Android: bola melayang minimalis bergaya AssistiveTouch, pemantau FPS dengan ring baterai, firewall privasi, dan pusat kontrol fitur yang modular.
Hitam putih, geometris, ringan. Target awal Infinix Note 11 Pro (Android 11), tanpa root.

> **Status v1.5.2:** v1.0.0 dan firewall (menyala) sudah dicoba pemiliknya di perangkat sendiri; mematikan firewall diperbaiki di v1.3.1.
> Perekam layar sekarang bisa mulai dan merekam (v1.5.1), tetapi dilaporkan berhenti saat pindah aplikasi; v1.5.2 membuatnya tahan terhadap
> penghentian proyeksi oleh Android dan layar virtual yang macet, tetapi penyebab pastinya belum dipastikan dan perbaikannya belum dikonfirmasi
> di perangkat. Logika pemotong file, ukuran, audio, dan jaringan lulus uji di komputer; mesin perekam (MediaProjection, encoder, AudioRecord)
> hanya bisa dicoba di HP. Dukungan Android 8 sampai 17 diperiksa lewat kode dan dokumentasi Android (docs/KOMPATIBILITAS.md); hanya Android 11
> yang pernah dicoba langsung.

## 1. Nama dan deskripsi
Nama aplikasi: **Wakana Kinme Ai Servise** (nama pendek: Wakana Kinme). Paket: `com.wakanakinme.aiservise`.
Satu aplikasi, fitur bertambah dari waktu ke waktu, arsitektur tetap rapi.

## 2. Tujuan
- Bola melayang kecil yang bisa digeser dan membuka menu kontrol.
- Pengganti tombol fisik atau layar yang rusak: Beranda, Kembali, Terbaru, Kunci, Tangkapan layar, Menu daya, volume, kecerahan.
- Angka FPS terukur (bukan tebakan) di dalam bola, dengan ring baterai di pinggirnya.
- Privasi: firewall yang hanya membiarkan aplikasi yang sedang dibuka online.
- Fitur baru bisa ditambah lewat satu daftar (`FeatureRegistry`) tanpa merombak aplikasi.

## 3. Fitur yang sudah tersedia (v1.3.0)
- **Bola melayang:** lingkaran hitam, angka FPS putih di tengah, tanpa teks atau ikon lain. Bisa digeser, menempel ke tepi, ukuran 36 sampai 96 dp, transparansi 30 sampai 100 persen, tema Hitam, Putih, atau Perak, bisa disembunyikan sementara (dari menu, dari aplikasi, atau dari notifikasi). Di pinggirnya ada **ring baterai** (panjang = sisa baterai, tanpa angka): 100-90 pink, 89-80 ungu, 79-50 hijau, 49-25 kuning, 24-0 merah. Suhu baterai 40 °C ke atas: ring berkedip merah 3 kali tiap jeda 5 detik sampai turun. Sedang mengisi daya: berkedip biru dengan pola sama. Panas dan mengisi bersamaan: biru 3 kali, jeda 5 detik, merah 3 kali, jeda 5 detik, bergantian.
- **Menu bola (ketuk bola):** kartu kecil bergaya AssistiveTouch dengan empat halaman lewat tab di bawah.
  - **Aksi:** Kembali, Beranda, Terbaru (baris paling bawah, dekat ibu jari), Notifikasi, Panel cepat, Kunci, Tangkapan layar, Menu daya, Senter.
  - **Layar:** kecerahan dan kecerahan otomatis, Rotasi, Auto FPS, **Firewall**, refresh rate (Auto atau pilihan Hz yang didukung layar).
  - **Suara:** volume media, dering, notifikasi, alarm, dan Ring/Getar/Mute.
  - **Info:** RAM, CPU (butuh Shizuku), daya dalam Watt (+ mengisi, − dipakai), suhu baterai, dan tombol **Bersihkan RAM**. Hanya mengukur saat halaman ini terbuka.
  - Dua tombol kecil di tab: buka aplikasi dan sembunyikan bola. Ketuk di luar menu untuk menutup.
- **Firewall privasi (VPN lokal, tanpa root):** tombol Firewall di halaman Layar. Menyala: semua aplikasi termasuk Google diputus internetnya, hanya aplikasi yang sedang dibuka (dan pengecualian pilihanmu) yang online. VPN tidak membaca atau meneruskan paket apa pun, jadi hampir tidak memakai baterai. Butuh layanan aksesibilitas; Android meminta izin VPN sekali.
- **Volume penuh dengan headset:** slider Media menawarkan melepas batas aman headset Android (seperti OK pada peringatan sistem), otomatis lewat Shizuku di Android 11 atau lewat peringatan sistem.
- **Satu tangan:** menu muncul di sisi layar yang sama dengan bola (di tengah saat HP berdiri, di bawah saat mendatar) atau di samping bola (pilih di Pengaturan overlay), ukuran menu Kecil/Sedang/Besar, dan gestur bola opsional (ketuk dua kali, tahan) untuk menjalankan Kembali, Beranda, dan lainnya tanpa membuka menu.
- **FPS terukur:** dari data frame SurfaceFlinger lewat Shizuku. Utama: layer aplikasi yang sedang di depan. Cadangan: penghitung page flip seluruh layar. Bila tidak ada data, bola menampilkan strip (atau kosong, sesuai pengaturan). Tidak pernah menampilkan angka palsu.
- **Dashboard:** header dengan logo, banner 16:5 melengkung dengan garis tepi putih tipis dan teks "Wakana Kinme Ai Servise" di kiri bawah (foto tetap dari bahan asli), kartu status FPS dengan grafik, status Shizuku, tombol pengaturan overlay, daftar fitur aktif, status izin. Navigasi Beranda, Fitur, Profil.
- **Profil:** foto profil, info versi, riwayat perubahan, diagnostik yang bisa disalin. Logo, banner, dan foto profil dipasang tetap dari bahan asli (tidak ada fitur ganti foto).
- **Perekam layar** (Android 8 ke atas; suara internal butuh Android 10): video MP4 dengan suara internal dan/atau mikrofon. Selama merekam, bola tetap hitam dan menampilkan bintang berupa garis pinggir saja dengan warna RGB yang berputar. Mulai dari tombol Rekam di menu bola (Layar), dashboard, atau tab Fitur; berhenti dari tombol yang sama atau notifikasi. Semua pengaturan (ukuran layar, bit rata-rata, pengodean H.264 / MPEG_4_SP / H.265, frame rate, audio, sumber suara, file baru otomatis, lokasi simpan) ada di Pengaturan perekam layar di dashboard, lengkap dengan penjelasan. Rinciannya di `docs/PEREKAM.md`.
- **Ping dan kecepatan:** baris Ping / Unduh / Unggah di halaman Info bola, hanya mengukur saat halaman terbuka. Ping 0 sampai 9999 ms, kecepatan MB/s atau Mbps; target ping dan satuan diatur di Pengaturan overlay.
- **Tambahan:** senter, pemulihan bola otomatis oleh layanan aksesibilitas bila sistem mematikannya, mulai ulang otomatis setelah restart atau pembaruan, dialog "Yang baru" setiap versi naik.

## 4. Fitur yang masih dalam pengembangan atau belum ada
- Mengubah FPS game secara otomatis (tidak semua game dan perangkat mengizinkan; akan dinilai terpisah).
- Memaksa orientasi layar (potret/lanskap) lewat jendela overlay.
- Pengatur redup ekstra (overlay gelap) di bawah kecerahan minimum.
- Profil per game (pengaturan perekam berbeda per aplikasi), jeda perekaman, hitung mundur sebelum mulai, memilih bola ikut atau tidak ikut terekam.

## 5. Screenshot
Belum ada. Build ini belum dijalankan di perangkat, jadi tidak ada tangkapan layar asli. Aset merek ada di `resources/branding/`.

## 6. Struktur project
```
WakanaKinmeAiServise
├─ gradle/                    libs.versions.toml, Gradle Wrapper
├─ build.gradle.kts           konfigurasi root Gradle (AGP + Kotlin + Compose + Serialization)
├─ settings.gradle.kts        deklarasi modul `:app`
├─ app/
│  ├─ build.gradle.kts        konfigurasi Android & dependensi Jetpack Compose / Material 3
│  └─ src/main/
│     ├─ AndroidManifest.xml
│     ├─ aidl/                AIDL Shizuku (moe/shizuku/server)
│     ├─ kotlin/
│     │  ├─ moe/shizuku/      Shizuku BinderContainer
│     │  ├─ rikka/            klien Shizuku & Sui dalam Kotlin
│     │  └─ com/wakanakinme/aiservise/
│     │     ├─ app/           MainActivity, MainViewModel, OverlaySettingsActivity, RecorderSettingsActivity (Jetpack Compose)
│     │     ├─ ui/theme/      Theme.kt (Material 3 monokrom gelap)
│     │     ├─ ui/components/ MonochromeComponents.kt (RingGauge, SparklineChart, dialog, komponen M3)
│     │     ├─ ui/overlay/    widget kustom overlay mengambang (Icons, IconView, Kit, MenuKit, MeterView, PillSwitch, Segmented, SliderView)
│     │     ├─ core/          ApiCompat, Changelog, CpuMath, Dbg, Diag, NetMath, Perms, PowerMath
│     │     ├─ overlay/       OverlayService, OverlayController, FpsBubbleView, BatteryRing, MenuPlacement, OverlayMenu, InfoPanelView, MenuHost, Gestures, BootReceiver
│     │     ├─ firewall/      FirewallVpnService, VpnPermissionActivity, FirewallStopReceiver
│     │     ├─ access/        WakanaAccessibilityService
│     │     ├─ fps/           FpsDetector, LatencyDetector, FlipCountDetector, FrameMonitor, FpsRepository, FpsMath, ForegroundTracker, FpsState
│     │     ├─ record/        ScreenRecorder, RecorderService, SegmentRotator, MediaSegmentSink, StorageTarget, EncoderProbe, RecorderMath, AudioClock, AvSync, PcmMixer, RecordPermissionActivity
│     │     ├─ shizuku/       ShizukuManager, ShellCommandRunner
│     │     ├─ features/      Feature, FeatureRegistry, Navigation, Fps, Rotation, Brightness, Volume (+SafeVolume), NotificationSound, RefreshRate, Flashlight, Firewall, Recorder, SystemInfo (+RamCleaner)
│     │     └─ data/          Prefs
│     └─ res/                 ikon adaptif + monokrom, banner, logo, foto profil, string, tema
├─ resources/branding/        logo asli, foto asli (original/), hasil ekspor logo
├─ docs/                      INSTALASI.md, SHIZUKU.md, KOMPATIBILITAS.md, PEREKAM.md
└─ CHANGELOG.md, version.properties
```

## 7. Persyaratan perangkat
Android 8.0 sampai 17 (minSdk 26, targetSdk 36). Fitur yang butuh versi lebih baru diredupkan atau memberi tahu di versi yang lebih lama; ringkasannya di `docs/KOMPATIBILITAS.md`. Tidak perlu root.

## 8. Persyaratan Shizuku
Untuk angka FPS, kartu CPU, dan melepas batas volume headset tanpa dialog sistem. Navigasi, kecerahan, volume, rotasi, suara notifikasi, refresh rate, senter, firewall, dan pembersih RAM dasar berfungsi tanpa Shizuku. Detail di `docs/SHIZUKU.md`.

## 9. Mengaktifkan Wireless debugging
Pengaturan > Tentang ponsel > ketuk Nomor build 7 kali > kembali > Opsi pengembang > Debugging nirkabel > nyalakan (harus tersambung Wi-Fi).

## 10. Menjalankan Shizuku
Pasang aplikasi Shizuku, pilih mulai lewat Debugging nirkabel, ikuti pairing. Setelah HP restart, jalankan lagi. Lalu di Wakana Kinme ketuk Minta izin.

## 11. Memberi izin overlay dan lainnya
Perekam layar meminta izin sendiri saat mulai: Android menanyakan izin merekam layar setiap kali, dan izin Mikrofon sekali (bila audio dinyalakan). Izin Internet dipakai hanya untuk ping. Nyalakan Bola melayang di Beranda. Bila diminta, buka Tampil di atas aplikasi lain, pilih Wakana Kinme Ai Servise, izinkan. Untuk tombol navigasi dan firewall aktifkan juga layanan aksesibilitas Wakana Kinme (Pengaturan > Aksesibilitas). Firewall meminta izin VPN Android sekali saat pertama dinyalakan.

## 12. Membangun APK
Menggunakan Gradle Kotlin DSL (`./gradlew`):
```
./gradlew :app:assembleDebug       # hasil APK di app/build/outputs/apk/debug/
```

## 13. Menginstal dan menguji
Lihat `docs/INSTALASI.md`. Daftar uji setelah terpasang:
1. Bola tampil, bisa digeser, menempel ke tepi, tetap ada setelah pindah aplikasi. Ring baterai terlihat di pinggirnya.
2. Ketuk bola: kartu menu kecil terbuka di sisi layar; ketuk tab Aksi/Layar/Suara/Info berpindah halaman; ketuk di luar menu: tertutup. Coba juga ukuran dan posisi menu, serta gestur bola.
3. Beranda, Kembali, Terbaru, Notifikasi, Panel cepat, Kunci, Tangkapan, Daya berfungsi.
4. Kecerahan, volume, rotasi, Ring/Getar/Mute, senter berubah dan statusnya sesuai kenyataan.
5. Dengan Shizuku aktif: buka game, angka FPS muncul dan masuk akal (bandingkan dengan counter lain). Angka 100 ke atas tidak terpotong.
6. Firewall: nyalakan, buka satu aplikasi (online), pindah ke aplikasi lain (yang pertama putus), kembali ke layar utama (semua putus). Matikan lewat tombol atau notifikasi.
7. Info: buka tab Info, RAM/CPU/Watt/suhu bergerak; Watt + saat mengisi dan − saat dipakai; Bersihkan RAM menutup proses latar.
8. Headset kabel: naikkan slider Media sampai penuh, konfirmasi, volume naik.
9. Putar layar dan restart HP: bola kembali sesuai pengaturan.
10. Perekam layar: lihat daftar uji di `docs/PEREKAM.md` (rekam 10 detik dengan pengaturan awal, lalu uji audio internal, mikrofon, HEVC, dan file baru otomatis dengan batas 100 MB).
11. Info: baris Ping / Unduh / Unggah bergerak saat ada lalu lintas; ping memberi tanda strip saat firewall menyala.
12. Menu Profil > Diagnostik > Salin, kirim bila ada yang janggal.

## 14. Batasan kompatibilitas
Lihat `docs/KOMPATIBILITAS.md`. Ringkas: refresh rate hanya permintaan ke sistem; Mute butuh akses Jangan Ganggu; FPS bergantung pada data SurfaceFlinger yang disediakan perangkat; sistem hemat baterai XOS dapat mematikan layanan latar belakang; firewall menghentikan notifikasi selama menyala.

## 15. Riwayat perubahan
`CHANGELOG.md` (juga tersedia di aplikasi: Profil > Riwayat perubahan).

## 16. Rencana berikutnya
Perbaikan dari hasil uji di perangkat, tombol favorit yang bisa diatur sendiri, orientasi paksa, redup ekstra, penilaian Auto FPS yang mengubah FPS game, profil per game.

## Pihak ketiga
Shizuku-API oleh RikkaW, lisensi MIT (`app/src/main/kotlin/rikka/` dan `app/src/main/aidl/moe/shizuku/server/`). Diadaptasi ke Kotlin dan Gradle dengan `newProcess` publik.
