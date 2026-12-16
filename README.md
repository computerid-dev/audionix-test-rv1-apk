# Audionix Android v1.5.13

App native Android (Java + XML, tanpa WebView). Data lagu diambil dari backend web Audionix
(`/api/music/*`), pemutaran lewat ExoPlayer (Media3) di foreground service.

## Cara pakai (GitHub Actions)

1. Buat repo baru, upload isi folder ini (termasuk `.github/workflows/android.yml`).
2. Repo > Settings > Secrets and variables > Actions > tab **Variables** > New repository variable:
   - Name: `AUDIONIX_API_URL`
   - Value: alamat Vercel web Audionix, contoh `https://nama-project.vercel.app` (tanpa garis miring di akhir)
3. Tab **Actions** > Build Audionix APK > Run workflow (atau push ke `main`).
4. Selesai: unduh artifact `Audionix-v1.5.4` berisi APK, lalu pasang di HP.

Kalau `AUDIONIX_API_URL` kosong, app terpasang tapi Beranda menampilkan pesan gagal memuat.

## Agar musik tetap jalan di latar belakang

- App memakai foreground service dengan notifikasi media (Media3 MediaSessionService) + wake lock jaringan.
- Saat pertama dibuka, app meminta izin notifikasi dan izin "tanpa batasan baterai".
  Bisa diatur lagi di Pengaturan > Pemutar.
- Beberapa merek (Xiaomi, Oppo, Vivo, Samsung) punya pengelola baterai tambahan.
  Aktifkan juga "Mulai otomatis" / "Tanpa batasan" untuk Audionix di pengaturan HP.

## Struktur singkat

- `PlaybackService` : ExoPlayer + MediaSession (foreground service)
- `StreamResolver`  : videoId -> alamat stream audio (semua logika sumber audio ada di sini)
- `PlayerHub`       : jembatan UI ke service, antrean, radio otomatis
- `Design`          : 4 desain (Neo Brutalism, Crystal, GlassMorphism, NeuMorphism) + dark/pure black
- `Api`             : klien endpoint web (home, search, detail, up-next, lyrics)

## Tanda tangan APK (keystore)

Tambahkan di Settings > Secrets and variables > Actions > tab **Secrets**:

| Nama | Isi |
| --- | --- |
| `KEYSTORE_BASE64` | isi file `audionix-keystore-base64.txt` (satu baris penuh) |
| `KEYSTORE_PASSWORD` | password keystore |
| `KEY_ALIAS` | `audionix` |
| `KEY_PASSWORD` | password key (sama dengan password keystore) |

Kalau secret diisi, workflow membuat APK rilis bertanda tangan. Kalau kosong, otomatis APK debug.
Jangan upload file `.jks` ke repo, simpan di tempat aman. Kalau hilang, update app tidak bisa menimpa versi lama.

## Catatan v1.5.4 sampai v1.5.8 (Now Playing)

- Layar Now Playing mengikuti web: tab Playing / Lirik / Antrean, tombol video mengambang (Picture-in-Picture),
  layar ambient (ikon bulan), volume, radio, sleep timer, kecepatan putar, geser antrean.
- Kalau muncul "Gagal memutar: ...", pesan setelah titik dua adalah penyebab aslinya.
- Pustaka pengambil stream: NewPipeExtractor v0.26.5. YouTube sering berubah; kalau lagu mendadak gagal semua,
  naikkan versinya di `app/build.gradle` ke tag terbaru.

## Playlist, tag, dan offline

- Koleksi > **Playlist**: buat (`+ Playlist`), ubah nama/tag (tahan lama), hapus. Filter lewat chip tag (contoh `#armada`).
- Isi playlist: tahan ikon garis lalu seret untuk mengurutkan, geser kiri untuk hapus.
- Tambah lagu: tombol **Playlist** di layar pemutar, atau tahan lama pada lagu mana pun.
- **Download bawaan**: tombol Unduh di layar pemutar, ikon unduh di baris playlist, atau menu tahan lama.
  Memakai pengambil stream yang sama dengan pemutaran, disimpan di penyimpanan internal app.
- **Putar offline**: dari playlist (Putar offline) atau Koleksi > Unduhan. Mode ini tanpa lirik,
  tanpa radio otomatis, dan video mengambang hanya menampilkan sampul dan judul.

## Fitur v1.5.5

- **Liquid glass (desain Crystal)**: dock bawah dan tombol pemutar memburamkan isi layar di belakangnya
  secara nyata (backdrop blur), lengkap dengan kilau dan tepi terang. Bisa dimatikan di Pengaturan > FITUR > Blur kaca.
- **Lirik di layar kunci**: Pemutar > Layar kunci (atau Pengaturan > FITUR). Setelah terbuka, tekan tombol power;
  layar kunci menampilkan jam, lirik besar, dan kartu kontrol. Geser ke atas untuk membuka kunci.
- **Gaya ikon app**: Pengaturan > FITUR > Gaya ikon (8 pilihan). File ikon ada di
  `app/src/main/res/mipmap-*/ic_style_<nama>.png` dan pratinjau di `res/drawable-nodpi/preview_style_<nama>.png`.
  Ganti file-file itu (nama sama) untuk memakai ikon sendiri.
- **Pulau musik**: kapsul melayang di atas app lain saat musik main (butuh izin tampil di atas aplikasi lain).
- **Statistik dan streak**: Koleksi > Statistik. Streak harian, tingkat, lagu dan artis teratas, recap tahunan.
- **Poster musik**: Pemutar > Poster. Mode Live (bergerak halus, mengikuti kemiringan HP) atau Biasa (diam).
  Simpan ke Galeri atau bagikan sebagai PNG. Untuk video, rekam layar saat mode Live.
- **Widget musik**: tahan lama di layar utama HP > Widget > Audionix.
- **Impor playlist YouTube**: Koleksi > Playlist > Impor YT (tempel link atau ID playlist).

## Perubahan v1.5.6

- **Lirik layar kunci permanen**: Pengaturan > FITUR > sakelar "Lirik di layar kunci". Saat aktif dan musik main,
  setiap layar mati menampilkan lirik di layar kunci. Buka kunci lewat geser, PIN, sidik jari, atau wajah.
  Butuh izin "Tampil di atas aplikasi lain" (syarat Android agar app boleh memunculkan layar dari latar belakang).
- **Kapsul kaca bisa digeser** (desain Crystal): sentuh dan seret di dock bawah; kapsul membesar seperti tetesan,
  mengikuti jari, lalu menempel ke tab terdekat saat dilepas.
- **Poster Live jadi video MP4 2 detik** (Movies/Audionix, perlu Android 10+); poster Biasa tetap 1 gambar PNG.
- **Widget musik** sekarang menampilkan baris lirik. **Widget Playlist** (widget kedua): daftar Disukai, Unduhan,
  dan semua playlist; ketuk salah satu untuk langsung memutar.

## Perubahan v1.5.7

- **Poster dibuat dari Pengaturan > FITUR > Poster musik.** Kumpulkan lagu ke "list poster" (lewat Cari, Disukai,
  Riwayat, Playlist, atau yang sedang diputar; atau tahan lama pada lagu mana pun > Masukkan ke list poster; atau
  tombol "Ke list poster" di layar pemutar), centang 1 sampai 6 lagu, lalu Buat poster.
- **Foto sendiri otomatis jadi dua lapisan**: foto asli di belakang dan objek tanpa latar di depan (menutupi sebagian kartu
  album). Pemisahan memakai ML Kit Selfie Segmentation (offline, model untuk orang). Kalau hasilnya kurang rapi, pakai
  "Objek PNG" untuk memasang hasil potongan sendiri. Nama "Audionix" ada di tengah, di belakang objek
  (bisa dipindah ke depan lewat chip Nama).
- **Mode Live = video MP4 3 detik** (bisa diulang mulus), **mode Biasa = 1 gambar PNG**.
- **Tampilan lirik layar kunci baru**: sampul dan judul kiri atas, jam bertumpuk dan status di kanan atas, lirik di tengah
  dengan baris aktif membesar, kontrol, progres, dan waktu di bawah. Latar mengikuti warna sampul.
- **Ulangi 4 mode**: Off (ikuti antrean), Ulangi playlist, 1x (ulangi lagu ini sekali lalu lanjut), Hanya lagu ini.
- **Antrean playlist tertutup**: memutar dari playlist, Disukai, Riwayat, Unduhan, halaman album/playlist, atau widget playlist
  hanya berisi lagu di daftar itu (tanpa radio otomatis). Dari Beranda, pencarian, dan Top, radio otomatis tetap jalan.

## Perubahan v1.5.8

- **Lirik layar kunci**: ikon app di kanan atas, jam dan status diturunkan (lebih jauh dari pojok kanan atas layar).
- **Setelah buka kunci (geser, sidik jari, wajah, PIN) tidak balik ke app lagi.** Tampilan lirik berjalan di tugas (task)
  terpisah dan hanya ditutup, jadi yang muncul adalah layar terakhir sebelum HP dimatikan.
- **Notifikasi pemutar**: saluran notifikasi sendiri ("Pemutar musik") dengan ikon Audionix, gaya media. Saat lagu berjalan
  notifikasinya tidak bisa dihapus (termasuk "hapus semua"); saat dijeda baru bisa digeser. Pengaturan > PEMUTAR menampilkan
  status izin notifikasi; app juga memberi tahu bila notifikasi Audionix dimatikan di HP.

## Perubahan v1.5.9

- **Notifikasi pemutar tidak bisa dihapus** saat lagu jalan (ongoing, tanpa deleteIntent); menggeser notifikasi tidak lagi menghentikan lagu.
- **Chip status di bilah status** (Android 16 ke atas): judul atau baris lirik aktif. Sakelar dan tombol izin notifikasi
  langsung ada di Pengaturan > EKSTRA. Di HP yang belum mendukung, fitur ini tidak aktif.
- **Widget player 5 ukuran** (1x1, 2x2, 4x1, 4x2 dengan lirik, 2x4) dengan 4 gaya: kaca, gelap, terang, warna sampul.
- **Riwayat pencarian** di layar Cari: ketuk untuk cari lagi, hapus satu, atau hapus semua. Bisa dimatikan di Pengaturan > EKSTRA.
- **Mode Fokus**: Pomodoro (25/5, 50/10, 15/3) dengan musik dari playlist atau yang sedang main. Fase pindah otomatis lewat alarm,
  musik dijeda saat istirahat, menit fokus tercatat di statistik.
- **Mix Mingguan**: playlist otomatis dari 5 lagu teratas 30 hari plus rekomendasinya (maks 40 lagu), tersimpan sebagai
  playlist "Mix Mingguan" bertag #mix dan diganti tiap dibuat ulang. Tombol ada di Statistik dan Pengaturan.
- **Mode Tidur**: layar hitam, jam redup, kecerahan minimum, sleep timer 15/30/45/60 menit dengan fade-out volume 45 detik terakhir.
  Bisa dibuka dari Pengaturan atau dialog Sleep timer di pemutar.

## Perubahan v1.5.10

- **Chip status**: perbaikan pemasangan teks chip (di Android 16 parameternya String, bukan CharSequence, jadi sebelumnya
  teks chip gagal terpasang). Pengaturan > EKSTRA sekarang menampilkan catatan bila izin notifikasi langsung (promoted)
  belum aktif atau notifikasi belum memenuhi syarat.

## Perubahan v1.5.11

- **Unduhan dan pemutaran HTTP 403**: User-Agent sekarang disesuaikan dengan klien YouTube pembuat URL stream (iOS, Android, VR, web),
  bukan satu UA Firefox untuk semua. Stream dari klien iOS/Android diprioritaskan.
- Resolver menyimpan beberapa kandidat stream per lagu; kalau satu ditolak (403/410/404) otomatis pindah ke kandidat berikutnya.
- **Lagu tidak lagi loncat sendiri** saat gagal memutar: dicoba ulang sekali, kalau tetap gagal berhenti di lagu itu dengan pesan galat.

## Perubahan v1.5.12

- **Unduhan lagu hasil impor playlist YouTube**: kalau stream sebuah lagu tidak bisa diambil (video biasa yang dibatasi), aplikasi
  mencari versi audio (YouTube Music) lewat pencarian server dengan durasi yang cocok (selisih maks 20 detik), mengunduhnya,
  dan menyimpannya dengan id lagu aslinya sehingga tanda offline dan pemutaran offline tetap jalan.
- **Catatan galat unduhan** (Pengaturan > EKSTRA > Lihat galat unduhan terakhir): pesan lengkap 20 galat terakhir, bisa disalin.
  Berguna karena toast sering terpotong.

## Perubahan v1.5.13

- **Chip status di One UI**: dibandingkan dengan NYR Musik (yang chip-nya muncul), notifikasi pemutar Audionix tidak punya tujuan ketuk
  (contentIntent). Sekarang sesi media dan notifikasinya membuka app saat diketuk, dan kategori TRANSPORT serta visibilitas PUBLIC
  dipasang eksplisit seperti NYR Musik.
- Notifikasi tambahan "promoted" (API Android 16) sekarang mati secara bawaan; bisa dinyalakan di Pengaturan > EKSTRA.
