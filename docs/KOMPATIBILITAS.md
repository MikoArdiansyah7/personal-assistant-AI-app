# Kompatibilitas Android 8 sampai 17

**Cara memeriksa.** Hanya Android 11 yang bisa dicoba langsung oleh pemilik. Selebihnya diperiksa dengan tiga cara: (1) seluruh kode dikompilasi terhadap SDK Android 8, 9, 10, 12, 13, 14, 15, 16, dan 17, jadi pemanggilan yang tidak ada di versi tertentu ketahuan satu per satu (semuanya kini berada di balik pemeriksaan versi, sebagian di `core/ApiCompat.java`); (2) kode sumber Android (AOSP) untuk perilaku sistem yang dipakai; (3) dokumentasi perubahan perilaku Android 12 sampai 17 untuk semua aplikasi. Tidak ada pustaka native di aplikasi (jadi aman untuk HP berhalaman 16 KB di Android 15 dan 16).

| Fitur | Android 8-9 | Android 10-11 | Android 12-13 | Android 14-15 | Android 16-17 |
|---|---|---|---|---|---|
| Bola, menu, FPS bola, ring baterai | ya | ya (dicoba di 11) | ya | ya | ya |
| Kembali, Beranda, Terbaru, Notifikasi, Panel cepat, Daya | ya | ya | ya | ya | ya; ditandai alat aksesibilitas |
| Kunci layar, Tangkap layar | tidak (butuh Android 9; ada pesan) | ya | ya | ya | ya |
| Kecerahan, Rotasi, Senter | ya | ya | ya | ya | ya |
| Volume, Ring/Getar/Mute | ya | ya | ya | ya | ya selama layanan bola jalan (aturan audio latar Android 17) |
| Melepas batas volume headset | peringatan sistem | otomatis lewat Shizuku (Android 11) | peringatan sistem | peringatan sistem | peringatan sistem |
| Refresh rate | bila layar punya beberapa mode | ya | ya | ya | ya (hanya permintaan) |
| FPS terukur (Shizuku) | ya | ya (Android 11 dicoba) | belum diverifikasi | belum diverifikasi | belum diverifikasi |
| Firewall (VPN lokal) | ya | ya (dicoba di 11) | ya | ya | ya |
| RAM, CPU (Shizuku), Watt, suhu | ya | ya | ya | ya | ya |
| Bersihkan RAM | ya | ya | ya | hanya dengan Shizuku (aturan Android 14) | hanya dengan Shizuku |
| Ping, unduh, unggah | ya | ya | ya | ya | ya |
| Perekam layar: video | ya | ya | ya | ya; Android bisa menawarkan merekam satu aplikasi saja | sama |
| Perekam layar: mikrofon | ya | ya | ya | ya | ya |
| Perekam layar: suara internal | tidak (butuh Android 10) | ya | ya | ya | ya |
| Perekam layar: simpan | Movies/Wakana Kinme dengan izin penyimpanan, atau folder pilihan | MediaStore tanpa izin, atau folder pilihan | sama | sama | sama |

**Aturan Android yang berpengaruh (semua aplikasi, apa pun target-nya)**
- Android 13 ke atas: aplikasi yang dipasang dari file memerlukan "Izinkan setelan terbatas" sebelum layanan aksesibilitas bisa dinyalakan. Notifikasi perlu diizinkan agar notifikasi layanan terlihat (layanan tetap jalan bila ditolak).
- Android 14 ke atas: `killBackgroundProcesses` hanya menutup proses aplikasi sendiri, jadi Bersihkan RAM butuh Shizuku. Persetujuan merekam layar punya pilihan Seluruh layar atau Satu aplikasi.
- Android 17: aksi suara dari latar belakang (mengubah volume, ringer) hanya berhasil bila aplikasi punya layanan latar depan atau layar yang terlihat; bola yang menyala sudah memenuhi itu.
- Android 17 dan mode Perlindungan Lanjutan (opsional, mati secara bawaan): bila aktif, hanya aplikasi yang menandai layanannya `isAccessibilityTool="true"` yang boleh memakai API aksesibilitas, dan aplikasi lain dicabut izinnya. Aplikasi ini menandainya karena fungsi utama layanannya adalah tombol navigasi pengganti (seperti AssistiveTouch). Perlu diketahui: Google menyebut contoh alat aksesibilitas seperti pembaca layar, input saklar, input suara, dan braille, jadi penilaiannya ada di tangan Google; selain itu mode yang sama juga memblokir pemasangan aplikasi dari luar Play Store, sehingga bagi pemasangan lewat file mode itu praktis harus dimatikan.

**Yang belum bisa dipastikan.** Perintah pengukur FPS lewat SurfaceFlinger bisa berbeda di Android 12 ke atas; bila tidak ada data, bola menampilkan strip, bukan angka palsu. Shizuku harus mendukung versi Android HP-nya. Perilaku XOS dan merek lain.

## Rincian

| Area | Catatan |
|---|---|
| Versi Android | minSdk 26 (Android 8), targetSdk 30. Perangkat awal: Infinix Note 11 Pro, Android 11. Perilaku di versi XOS lain belum diverifikasi. targetSdk sengaja 30: aplikasi ini bergantung pada hak yang di Android 12 ke atas dibatasi hanya untuk aplikasi yang menargetkan versi baru (misalnya memulai layanan latar dari latar belakang). Android 14 sampai 17 masih memasang aplikasi dengan target 30 (batas pasang terendah di sana adalah target 24). |
| Overlay | Memakai TYPE_APPLICATION_OVERLAY, tidak fokus, tidak menghentikan game di belakangnya. Butuh izin Tampil di atas aplikasi lain. |
| Latar belakang | Layanan latar depan dengan notifikasi. Penghemat baterai XOS dapat mematikannya; layanan aksesibilitas mencoba menghidupkan lagi. |
| FPS | Dari data SurfaceFlinger. Nama layer dan format output bisa berbeda antar versi Android/XOS. Bila gagal, bola menampilkan strip, bukan angka. Penghitung cadangan (seluruh layar) juga menghitung pembaruan overlay sendiri; nilai 2 ke bawah dilaporkan 0. |
| Refresh rate layar | Hanya permintaan (pengaturan min/peak refresh rate). Sistem atau aplikasi di depan boleh mengabaikan. Dipisahkan dari FPS game. |
| Mute | Butuh akses Jangan Ganggu. Tanpa itu perubahan ditolak dan dijelaskan; Ring dan Getar tetap bisa. |
| Volume | Dering dan notifikasi minimal 1 tanpa akses Jangan Ganggu. |
| Kecerahan, rotasi | Butuh izin Ubah setelan sistem. Slider kecerahan nonaktif saat kecerahan otomatis menyala. |
| Aksesibilitas | Tombol navigasi, Kunci, Tangkapan, dan Daya memakai aksi global sistem (Kunci dan Tangkapan butuh Android 9+). Layanan tidak membaca isi layar; ia hanya menerima kejadian "jendela berubah" untuk tahu aplikasi di depan. |
| Android 13+ | "Setelan terbatas" mungkin perlu diizinkan manual untuk layanan aksesibilitas. |
| Ring baterai | Level, suhu, dan status mengisi daya dibaca dari siaran baterai sistem (suhu baterai, bukan suhu CPU). Siaran hanya datang saat nilainya berubah, jadi ringan di baterai. Suhu dilaporkan per 0,1 °C; kedip suhu berhenti saat 0,5 °C di bawah batas. Status "mengisi" tidak aktif saat baterai penuh. |
| Menu tegak/mendatar | Saat HP berdiri menu di tengah layar (atur 20-80%); saat mendatar menu di sudut bawah pada sisi bola. |
| Firewall (VPN lokal) | Memakai VpnService: semua lalu lintas diarahkan ke antarmuka yang tidak dibaca, aplikasi di depan dikecualikan lewat daftar "aplikasi yang melewati VPN". Hanya satu VPN yang bisa aktif; firewall menggantikan VPN lain dan sebaliknya. Aplikasi yang bergantung pada Google Play Services (login, peta, notifikasi) mungkin butuh pengecualian. Penemuan pasangan Shizuku lewat Wi-Fi sebaiknya dilakukan dengan firewall dimatikan. Panggilan dan SMS operator tidak terpengaruh. |
| Info daya | Arus dan tegangan dari BatteryManager. Ponsel berbeda satuan (mikroampere atau miliampere) dan tanda; aplikasi mempelajarinya saat HP dicabut atau sedang mengisi dan menampilkan + saat mengisi, − saat dipakai. Angkanya perkiraan sistem, bukan alat ukur. |
| Info CPU | Dibaca dari /proc/stat lewat Shizuku (aplikasi biasa tidak boleh membacanya sejak Android 8). Tanpa Shizuku kartu CPU menampilkan strip. |
| Pembersih RAM | Memakai killBackgroundProcesses untuk aplikasi pasangan sendiri dan, dengan Shizuku, am kill-all. Android bisa menghidupkan lagi proses yang dibutuhkan, jadi hasilnya sementara. Proses dengan notifikasi layanan (mis. pemutar musik) tidak ditutup. |
| Volume headset | Android menahan volume media di batas aman saat headset kabel terpasang. Aplikasi lain hanya bisa memicu peringatan sistem; melepasnya langsung butuh izin shell, jadi lewat Shizuku. Nomor metode sistem hanya diverifikasi untuk Android 11 dan dicek dulu sebelum dipakai; di versi lain aplikasi memunculkan peringatan sistem. |
| Perekam layar | Butuh Android 10 ke atas (audio internal dan layanan latar MediaProjection). Android menanyakan izin merekam layar setiap kali mulai; tidak bisa dilewati. Arah video mengikuti arah layar saat mulai; memutar HP di tengah rekaman memberi bidang hitam. Bola melayang ikut terekam. |
| Encoder video | Dipilih dari yang ada di HP (hardware lebih dulu). Ukuran, frame rate, dan bit rate dibatasi kemampuan encoder; bila tidak didukung, diturunkan otomatis dan diberi tahu. MPEG_4_SP biasanya hanya software dan sering tidak ada; HEVC tidak ada di semua HP. |
| Audio internal | Memakai fitur rekam audio sistem Android 10: aplikasi yang melarang perekaman suaranya (sebagian aplikasi streaming dan panggilan) terdengar sunyi, dan suara panggilan telepon tidak terekam. Butuh izin Mikrofon walaupun yang direkam suara internal. |
| File dan penyimpanan | Satu file MP4 maksimal sekitar 4 GB, jadi satu file berhenti di 4000 MB bila File baru otomatis mati. Folder pilihan memakai pemilih folder Android (folder induk seperti Download dan Android/data tidak bisa dipilih). File yang sedang ditulis bisa rusak bila HP mati mendadak atau aplikasi dimatikan paksa; file yang sudah selesai aman. |
| Ping dan kecepatan | Ping adalah lama sambungan TCP ke target (bukan ICMP) dan bisa sedikit berbeda dari ping biasa. Saat firewall menyala aplikasi ini ikut diblokir sehingga ping kosong. Kecepatan adalah total semua aplikasi dari penghitung sistem. |
