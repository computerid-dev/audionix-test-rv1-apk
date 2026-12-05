# Audionix Android v1.5.3

App native Android (Java + XML, tanpa WebView). Data lagu diambil dari backend web Audionix
(`/api/music/*`), pemutaran lewat ExoPlayer (Media3) di foreground service.

## Cara pakai (GitHub Actions)

1. Buat repo baru, upload isi folder ini (termasuk `.github/workflows/android.yml`).
2. Repo > Settings > Secrets and variables > Actions > tab **Variables** > New repository variable:
   - Name: `AUDIONIX_API_URL`
   - Value: alamat Vercel web Audionix, contoh `https://nama-project.vercel.app` (tanpa garis miring di akhir)
3. Tab **Actions** > Build Audionix APK > Run workflow (atau push ke `main`).
4. Selesai: unduh artifact `Audionix-v1.5.3-debug` berisi APK, lalu pasang di HP.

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

## Catatan v1.5.3 (Now Playing)

- Layar Now Playing mengikuti web: tab Playing / Lirik / Antrean, tombol video mengambang (Picture-in-Picture),
  layar ambient (ikon bulan), volume, radio, sleep timer, kecepatan putar, geser antrean.
- Kalau muncul "Gagal memutar: ...", pesan setelah titik dua adalah penyebab aslinya.
- Pustaka pengambil stream: NewPipeExtractor v0.26.5. YouTube sering berubah; kalau lagu mendadak gagal semua,
  naikkan versinya di `app/build.gradle` ke tag terbaru.
