# Izin Shizuku

Shizuku dipakai untuk: membaca FPS, membaca CPU, dan melepas batas volume headset tanpa dialog sistem. Aplikasi tidak meminta root, tidak menjalankan perintah dari input pengguna, dan semua skrip adalah teks tetap di dalam kode (`ShellCommandRunner`); nilai dinamis hanya dilewatkan sebagai argumen posisi.

## Langkah
1. Pasang aplikasi Shizuku.
2. Aktifkan Opsi pengembang dan Debugging nirkabel (Wi-Fi harus tersambung).
3. Di Shizuku pilih mulai lewat Debugging nirkabel, ikuti pairing.
4. Di Wakana Kinme > Beranda > kartu Shizuku > **Minta izin** > Izinkan.
5. Status berubah menjadi "Terhubung". Angka FPS muncul di bola.

## Setelah restart
Shizuku berhenti saat HP restart. Jalankan lagi (langkah 3). Kartu Shizuku menampilkan status terkini; bola menampilkan strip selama belum terhubung.

## Perintah yang dijalankan
- `dumpsys activity activities` (disaring `grep`) untuk mengetahui aplikasi di depan.
- `dumpsys SurfaceFlinger --list` dan `dumpsys SurfaceFlinger --latency "<layer>"` untuk FPS per aplikasi.
- `service call SurfaceFlinger 1013` (penghitung page flip layar) sebagai cadangan FPS.
- `head -n 1 /proc/stat` untuk CPU (hanya saat halaman Info terbuka).
- `am kill-all` untuk Bersihkan RAM (hanya saat tombol ditekan).
- Volume headset (hanya setelah kamu setuju, Android 11): `service call audio 70/71 i32 3` sebagai pemeriksaan penomoran metode, `dumpsys audio` untuk membaca status volume aman, lalu `service call audio 72 s16 com.android.shell` (disableSafeMediaVolume, sama dengan menekan OK pada peringatan sistem).

## Bila izin ditolak permanen
Buka Shizuku > Aplikasi yang diizinkan > Wakana Kinme Ai Servise > Izinkan.
