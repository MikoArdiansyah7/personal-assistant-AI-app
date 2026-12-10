# Instalasi

1. Salin `Wakana Kinme Ai Servise v<versi>.apk` ke HP, buka lewat pengelola file.
2. Bila versi lama (yang ditandatangani kunci berbeda) masih terpasang, **uninstall dulu**. Android menolak menimpa aplikasi yang tanda tangannya berbeda. Pengaturan dan izin versi lama ikut hilang. Setelah ini, pembaruan berikutnya bisa langsung menimpa selama kunci tanda tangan sama.
3. Bila diminta, izinkan "Pasang aplikasi tidak dikenal" untuk pengelola file tersebut. Bila Play Protect memperingatkan, pilih pasang saja (aplikasi ini tidak berasal dari Play Store).
4. Buka aplikasi. Dialog selamat datang menjelaskan urutan awal.
5. Beranda > nyalakan **Bola melayang** > izinkan **Tampil di atas aplikasi lain**. Setelah kembali ke aplikasi, bola menyala sendiri.
6. Beranda > Pengaturan aplikasi dan sistem > **Layanan aksesibilitas** > Aktifkan > pilih Wakana Kinme Ai Servise > nyalakan. Layanan ini hanya menjalankan tombol navigasi dan mencatat aplikasi mana yang di depan (untuk firewall); tidak membaca isi layar.
7. Opsional: **Ubah setelan sistem** (kecerahan, rotasi, refresh rate), **Akses Jangan Ganggu** (Mute), Shizuku (FPS, CPU, volume headset).
8. Agar bola tidak dimatikan sistem: kunci aplikasi di daftar Terbaru, izinkan **Abaikan optimasi baterai**, dan izinkan mulai otomatis di info aplikasi (XOS: Pengaturan > Aplikasi > Wakana Kinme > Baterai/Mulai otomatis).

## Memperbarui
Pasang APK versi baru di atas yang lama. Ini berhasil bila APK baru ditandatangani dengan kunci yang sama (lihat README bagian 12: kunci dibuat dari satu kata kunci, simpan kata kunci itu).

## Firewall
Pertama kali dinyalakan, Android menampilkan "Permintaan sambungan: izinkan VPN". Pilih OK. Setelah itu tombol Firewall di halaman Layar menyalakan dan mematikannya. Notifikasi Wakana Kinme punya tombol Matikan; di tab Fitur juga ada tombol Matikan firewall.

## Bila layar rusak dan bola hilang
Tarik bayangan notifikasi: ada tombol **Tampilkan** dan **Hentikan** pada notifikasi Wakana Kinme. Layanan aksesibilitas juga menghidupkan kembali bola bila sistem mematikannya.

## Android 13 ke atas
Untuk aplikasi yang dipasang dari file, sistem bisa menolak menyalakan layanan aksesibilitas ("Pengaturan dibatasi"). Buka Info aplikasi > titik tiga > **Izinkan setelan terbatas**, lalu coba lagi.

## Bila firewall tidak mau mati
Di versi 1.3.0 ada kekurangan: firewall bisa dinyalakan tetapi tidak bisa dimatikan. Sudah diperbaiki di 1.3.1 (pasang langsung di atas versi lama; memasang pembaruan sendiri sudah memutus VPN lama). Untuk firewall yang terlanjur macet, salah satu cara ini cukup:
1. Pengaturan > Info aplikasi > Wakana Kinme Ai Servise > **Paksa berhenti**. Proses berhenti dan VPN ikut mati.
2. Pengaturan > cari "VPN" > ikon roda gigi di samping **Wakana Firewall** > **Lupakan VPN**. Firewall berhenti, izin VPN diminta lagi saat dinyalakan berikutnya.

## Izin untuk perekam layar dan ping
- **Merekam layar:** Android menampilkan "Mulai merekam atau mentransmisikan dengan Wakana Kinme?" setiap kali perekaman dimulai. Pilih Mulai sekarang.
- **Mikrofon:** diminta sekali saat pertama merekam dengan suara (juga untuk audio internal). Bila ditolak, perekaman jalan tanpa suara.
- **Internet:** otomatis, tanpa dialog. Dipakai hanya untuk ping di halaman Info.
- Agar perekaman tidak dimatikan sistem hemat baterai saat bermain, pakai pengaturan yang sama dengan bola (izinkan abaikan optimasi baterai dan mulai otomatis).
