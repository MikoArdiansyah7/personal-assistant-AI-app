# Perekam layar

Perekam layar Wakana Kinme merekam layar ke video MP4. Semua pengaturan ada di dashboard: Beranda > kartu Perekam layar > Pengaturan, atau tab Fitur > Perekam layar > Pengaturan perekam layar. Perubahan tersimpan seketika dan berlaku mulai rekaman berikutnya. Bekerja di Android 8 sampai 17; suara internal butuh Android 10 ke atas (di Android 8 dan 9 yang bisa direkam hanya mikrofon).

## Memulai dan berhenti
- Tombol **Rekam** di menu bola, halaman Layar (putih saat merekam), atau tombol Mulai merekam di dashboard.
- Berhenti dengan tombol yang sama (menu bola atau dashboard) atau tombol **Berhenti** di notifikasi.
- Android menanyakan izin merekam layar setiap kali mulai. Itu aturan sistem.

## Pengaturan
| Pengaturan | Pilihan | Catatan |
|---|---|---|
| Ukuran layar | Asli, 900p, 720p, 540p, 480p, 360p, 240p, Kustom | Rasio layar terjaga. Ukuran mengikuti arah layar saat mulai (tegak atau mendatar). Kustom: lebar × tinggi 160 sampai 4320; sisi panjang dipasang searah sisi panjang layar, rasio berbeda memberi bidang hitam. Disesuaikan dengan batas encoder. |
| Bit rata-rata video | 1, 2, 4, 6, 8, 10, 12, 16, 20, 24, 32, 40, 50 Mbps | Jumlah data video per detik (rata-rata, VBR). Tiap pilihan punya penjelasan dan perkiraan MB per menit di aplikasi. |
| Pengodean video | H.264, MPEG_4_SP, H.265 (HEVC) | H.264: paling kompatibel. HEVC: file 30 sampai 50 persen lebih kecil pada kualitas sama, tidak semua pemutar dan HP mendukung, lebih berat. MPEG_4_SP: tua dan boros, biasanya hanya software. Aplikasi menunjukkan apakah HP ini punya encoder hardware atau software untuk tiap pilihan. |
| Frame rate rata-rata | 15, 24, 30, 45, 60, 90, 120 fps | Batas atas; jumlah sebenarnya mengikuti layar. Bila encoder tidak sanggup, diturunkan otomatis. |
| Rekam audio | on atau off | |
| Sumber suara | Internal, Internal + mikrofon, Mikrofon | Internal memakai fitur rekam audio sistem (aplikasi yang melarangnya terdengar sunyi). Internal + mikrofon: pakai headset agar tidak bergema. |
| Bit rata-rata audio | 64, 96, 128, 160, 192, 256, 320 kbps | AAC-LC. Otomatis dibatasi bila terlalu tinggi untuk tingkat sampel dan saluran yang dipilih. |
| Tingkat sampel audio | 16000, 22050, 32000, 44100, 48000 Hz | 48000 disarankan (sama dengan sistem audio Android). |
| Saluran audio | Stereo, Mono | |
| File baru otomatis | on atau off | Lihat di bawah. |
| Batas ukuran file | diketik, 100 sampai 4000 MB | Kurang dari 100 atau lebih dari 4000 tidak diterima: kolom menampilkan pesan, dan nilai dikembalikan ke angka sah saat kamu meninggalkan kolom. |
| Lokasi penyimpanan | Movies/Wakana Kinme (bawaan) atau folder pilihan | Bawaan tampil di galeri tanpa izin penyimpanan. Folder pilihan memakai pemilih folder Android. Bila folder pilihan hilang, rekaman disimpan di folder bawaan dan kamu diberi tahu. |

Nilai awal: 720p, 8 Mbps, H.264, 30 fps, audio internal 128 kbps 48000 Hz stereo, file baru otomatis tiap 1000 MB, Movies/Wakana Kinme.

## File baru otomatis
Untuk rekaman panjang (misalnya bermain berjam-jam): bila ukuran file mencapai batas, rekaman pindah ke file baru tanpa berhenti dan tanpa celah. Bagian yang berisi momen montage tinggal disimpan, bagian lain dihapus.
- Nama file: `Rekam_<tanggal>_<jam>_01.mp4`, `_02`, dan seterusnya (satu sesi, nomor urut).
- Pemotongan hanya bisa di keyframe, jadi aplikasi meminta keyframe sedikit sebelum batas (sekitar 1,5 detik data). Karena itu file sedikit di bawah batas, bukan melewatinya.
- File berikutnya sudah disiapkan sebelum batas tercapai, dan file lama diselesaikan di latar belakang, jadi perpindahannya tidak menahan rekaman.
- Gambar dan suara dipotong pada waktu yang sama: setiap file mulai di keyframe, suaranya tidak hilang dan tidak ganda.
- Tanpa fitur ini, satu file berhenti otomatis di 4000 MB (satu file MP4 tidak bisa melewati sekitar 4 GB) dan kamu diberi tahu.
- Penyimpanan hampir penuh (sisa kurang dari sekitar 120 MB) menghentikan rekaman dengan aman agar file terakhir tetap utuh.

## Bola saat merekam
Selama merekam, bola tetap hitam seperti biasa dan di belakang angka FPS muncul sebuah bintang lima sudut yang hanya berupa garis pinggir (tengahnya kosong), berwarna RGB yang berputar. Bintang ini hanya ada selama merekam, jadi kelihatan jelas sedang merekam. Bola ikut terlihat di hasil rekaman. Bila bola sedang disembunyikan saat rekaman dimulai, ia muncul lagi. Tangkap layar juga tidak lagi menyembunyikan bola (bisa dikembalikan di Pengaturan overlay).

## Laporan rekaman terakhir
Setelah tiap rekaman, Pengaturan perekam layar menampilkan laporannya: HP dan versi Android, pengaturan yang dipakai, encoder yang dipilih (hardware atau software), status tiap sumber suara (jumlah data, puncak suara, apakah berhenti di tengah), jumlah potongan audio yang diisi hening, daftar file, peringatan, dan alasan berhenti. Tombol Salin menyalin teksnya. Bila ada masalah, kirim teks ini.

## Cara kerja singkat
MediaProjection menangkap layar ke encoder video (input permukaan). Suara internal ditangkap lewat AudioPlaybackCapture dan mikrofon lewat AudioRecord, dibaca tanpa menunggu (non-blocking) oleh pengatur irama yang menjaga potongan suara tetap berurutan mengikuti jam: sumber yang diam diisi hening, sumber yang cepat atau lambat dikoreksi, lalu digabung dan di-encode AAC. Video dan suara disatukan berurutan waktu oleh pemotong file dan ditulis MediaMuxer ke MP4. Jam audio dan video disamakan; bila encoder memakai jam berbeda, keduanya diselaraskan di frame pertama.

## Batasan
- Arah video mengikuti arah layar saat mulai; memutar HP di tengah rekaman memberi bidang hitam di tepi.
- Bola melayang dan angka FPS-nya ikut terekam.
- Aplikasi yang melarang perekaman suaranya terdengar sunyi pada audio internal; laporan rekaman menandainya dengan kata SUNYI.
- Ukuran video dibulatkan ke kelipatan 16 (maksimal beberapa piksel lebih kecil dari yang dipilih) agar aman di encoder hardware.
- File MP4 baru lengkap setelah rekaman berhenti normal. HP mati mendadak atau aplikasi dimatikan paksa bisa merusak file yang sedang ditulis (file yang sudah selesai aman). Itu salah satu alasan memakai file baru otomatis.
- Merekam game 60 fps dengan bit rate tinggi menambah beban dan panas HP.

## Bila rekaman berhenti saat pindah aplikasi
Android 11 hanya mengizinkan satu sesi proyeksi layar pada satu waktu: bila ada layanan lain yang memulai sesinya (mode game, perekam bawaan), proyeksi kita dihentikan. Sejak v1.5.2 perekam mengambil proyeksi baru dari izin yang sama dan melanjutkan di file yang sama (sampai 3 kali, sebelum Android 14), menyambung ulang audio internal, dan membuat ulang layar virtual bila tidak ada gambar baru lebih dari 3,5 detik. Bila tetap berhenti, Laporan rekaman terakhir menyebut alasannya dan aplikasi yang sedang di depan saat itu; kirim laporannya.

## Bila gagal mulai: "Invalid media projection"
Pesan ini datang dari sistem Android, bukan dari aplikasi: sistem membatalkan izin rekam layar (proyeksi) sebelum aplikasi sempat membuat layar virtual. Menurut dokumentasi Android, itu terjadi bila ada sesi proyeksi lain yang mulai, layar terkunci, atau proses aplikasi mati; di Android 11 juga bila layanan latar depan jenis mediaProjection tidak berjalan. Sejak v1.5.1 aplikasi menyiapkan semuanya dulu, mengambil izin terakhir, membuat layar virtual seketika, dan bila masih ditolak mencoba lagi sampai 3 kali dengan izin yang sama (sebelum Android 14). Bila tetap gagal:
1. Tutup perekam layar lain dan mode game yang bisa merekam atau menyiarkan layar (perekam bawaan HP, siaran layar, aplikasi yang sedang merekam).
2. Izinkan Wakana Kinme berjalan di latar belakang (pengaturan baterai: tanpa pembatasan) dan izinkan mulai otomatis.
3. Buka Pengaturan perekam layar > Laporan rekaman terakhir > Salin laporan. Laporan menyimpan catatan tiap percobaan proyeksi dan waktunya.

## Daftar uji di HP (belum pernah dijalankan di perangkat)
1. Rekam 10 detik dengan pengaturan awal, matikan, buka di galeri: gambar dan suara internal (putar musik atau game) ada dan sinkron.
2. Ganti sumber suara ke Mikrofon, lalu ke Internal + mikrofon dengan headset: suara terekam.
3. Ganti ke H.265: file terbuat dan terputar (bila HP mendukung); pilihan yang tidak didukung tampak redup di daftar.
4. Frame rate 60 dan ukuran Asli: bila terlalu berat, aplikasi memberi tahu bahwa frame rate diturunkan.
5. File baru otomatis: batas 100 MB, bit rate 20 Mbps (file baru tiap ±40 detik), rekam 3 menit: beberapa file `_01`, `_02`, ...; sambungan antar file mulus; tiap file terputar utuh.
6. Folder pilihan: pilih folder, rekam, cek file ada di sana; pilih Kembali ke bawaan.
7. Matikan dari notifikasi dan dari tombol Rekam: file tersimpan dan tampil di galeri.
8. Info: buka tab Info di menu bola; baris Ping, Unduh, Unggah bergerak. Ganti satuan ke Mbps dan target ke Google di Pengaturan overlay.

Bila ada yang janggal, salin Profil > Diagnostik dan kirim bersama keterangan pengaturan yang dipakai.
