# Audionix Android v1.5.5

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

## Catatan v1.5.4 sampai v1.5.5 (Now Playing)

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
