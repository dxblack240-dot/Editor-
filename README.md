# Editor

Aplikasi editor video untuk Android. Semua pengolahan berjalan di HP kamu; tidak ada akun, tidak ada server, dan tidak ada watermark.

## Yang kamu butuhkan

- Android 10 (API 29) atau lebih baru.
- Ruang kosong minimal 100 MB untuk mengekspor.
- Caption otomatis hanya jalan di HP 64-bit (arm64-v8a) dan butuh unduhan model sekali, sekitar 148 MB.

## Pasang aplikasi

1. Buka halaman **Releases** repositori ini dan unduh file `.apk` terbaru.
2. Buka file itu di HP. Kalau Android menolak, izinkan pemasangan dari sumber ini di pengaturan, lalu ulangi.

APK release memakai kunci debug kalau pemilik repositori belum mengisi kunci rilis. APK seperti itu bisa dipasang, tapi jangan diunggah ke Play Store.

## Buat video pertama

1. Di layar awal, ketuk **Mulai proyek** dan pilih video atau foto (sampai 20 sekaligus).
2. Geser garis waktu untuk memilih posisi, lalu ketuk klip untuk memotong, membelah, atau mengatur kecepatan.
3. Ketuk **Ekspor**, pilih **Resolusi**, lalu ketuk **Ekspor** lagi. Hasilnya tersimpan di galeri, folder `Movies/Editor`.

## Tugas umum

### Ubah kecepatan klip
Pilih klip, buka **Kecepatan**. Pakai angka tetap, atau tab **Kurva** untuk mengubah kecepatan di sepanjang klip. Durasi klip di garis waktu ikut berubah.

### Gerakkan klip dengan keyframe
Pilih klip, buka **Keyframe**, geser ke waktu yang kamu mau, lalu tambah titik untuk posisi, skala, rotasi, atau opasitas. Di antara dua titik, nilainya berubah mulus.

### Beri animasi masuk, keluar, atau transisi
Pilih klip, buka **Animasi** atau **Transisi**, lalu pilih gaya dan durasi.

### Buat teks dari ucapan
Buka panel caption otomatis, pilih bahasa dan model, tunggu unduhan selesai, lalu ketuk **Buat teks otomatis**. Prosesnya berjalan di HP; suaramu tidak dikirim ke mana pun.

## Batasan

- **Opasitas** tampil sebagai pudar ke hitam, bukan transparan.
- **Transisi** hanya menganimasikan klip yang keluar; dua klip belum bisa saling menimpa.
- **Putar mundur** belum bekerja saat ekspor.
- **Klip di track overlay** belum ikut tergabung saat ekspor.
- **Keyframe** baru bergerak pada klip utama, belum pada teks dan stiker.
- **Stabilisasi** dibatasi klip sampai 30 detik.

## Kalau ada masalah

| Yang terjadi | Penyebab | Yang dilakukan |
|---|---|---|
| "Ruang penyimpanan tidak cukup (minimal 100 MB)" | Ruang kosong kurang | Hapus file lain, lalu ekspor lagi |
| Ekspor berhenti di 4K | Encoder HP atau memori tidak cukup | Pilih 1080p atau turunkan bitrate |
| Caption otomatis menyatakan pustaka native belum ada | HP bukan 64-bit, atau build tanpa pustaka whisper | Pakai HP arm64, atau lihat bagian pengembang |
| Proyek lama tidak bisa memuat media | Izin akses file dari pemilih foto sudah kedaluwarsa | Impor ulang media ke proyek |

## Untuk pengembang

Build lokal: `gradle assembleDebug` (JDK 17). Tes: `gradle testDebugUnitTest`.

CI ada di `.github/workflows/`:

- `build.yml`: unit test dan lint, lalu APK, lalu ringkasan artifact. Pakai composite action `.github/actions/github-actions/android-build`.
- `release.yml`: dijalankan oleh tag `v*`. Mengecek alignment 16 KB dengan `zipalign -c -P 16`, menyimpan `mapping.txt` R8, dan membuat GitHub Release.

Unduh artifact dari run tertentu:

```bash
gh run list --workflow "Build Android" --limit 10
gh run download <run-id> -n editor-android-debug-<identifier> -D ./artifacts
```

Kunci rilis diisi lewat `keystore.properties` (lokal) atau variabel `SIGNING_STORE_FILE`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS`, `SIGNING_KEY_PASSWORD` (CI). Catatan desain dan paritas fitur ada di `replica/`.
