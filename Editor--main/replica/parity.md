## Parity: 91.0 / 100

features 91.0  (48 counted, must-haves 19 of 19 done)

## By area, weakest first
- transisi                      50.0  (1 features)
- animasi                       50.0  (1 features)
- keyframe                      50.0  (1 features)
- kecepatan                     72.2  (5 features)
- efek                          81.2  (5 features)
- AI                            83.3  (3 features)
- timeline                      90.9  (4 features)
- teks                          94.7  (8 features)
- proyek                       100.0  (2 features)
- potong                       100.0  (3 features)
- gabung                       100.0  (1 features)
- format                       100.0  (1 features)
- audio                        100.0  (7 features)
- ekspor                       100.0  (5 features)
- template                     100.0  (1 features)

## Missing, in build order
- [should] animasi: Animasi klip (masuk/keluar/kombinasi), partial  (M4: S16 tab Masuk/Keluar/Kombinasi + durasi di clip_effects; animasi per-frame belum dihubungkan ke render)
- [should] efek: Efek visual (video effects) dari pustaka kecil buatan sendiri, partial  (M4: S13 8+ preset orisinal; blur/pixelate/shake masih versi ringan tanpa shader GLSL penuh)
- [should] kecepatan: Kurva kecepatan (speed curve), partial  (M4: S05 editor titik kurva & 5 preset orisinal; preview/ekspor masih memakai kecepatan rata-rata)
- [should] kecepatan: Reverse (putar mundur), partial  (M4: flag isReversed & tombol S05 ada; decode/ekspor mundur nyata butuh pra-render frame)
- [should] keyframe: Keyframe animasi, partial  (M5: tabel Room keyframes, KeyframeEvaluator linear/ease, dan S18 UI selesai; animasi per-frame di preview/ekspor belum dihubungkan)
- [should] teks: Auto captions dari ucapan, partial  (M5: pipeline 30dtk mono 16kHz, unduh model MIT resumable, cek arm64-v8a, dan S08 UI selesai; butuh build JNI CMake whisper.cpp (libwhisper_jni.so))
- [should] timeline: Track overlay (video atau foto di atas video utama), partial  (M4: track overlay + gestur posisi/skala/rotasi/opasitas di preview; komposisi video overlay di ekspor Transformer belum)
- [should] transisi: Transisi antar klip, partial  (M4: S15 8+ preset orisinal + tombol sambung + durasi; render lintas-klip di preview/Transformer belum)
- [could] AI: Cutout / hapus latar orang (AI), partial  (M6: MlKitPersonSegmenter (beta, STREAM_MODE/SINGLE_IMAGE_MODE) + S22 UI; komposisi masker per-frame ke Media3 belum)
- [could] efek: Stabilisasi video, partial  (M6: S23 UI + batas peringatan >30 dtk; estimasi gerak & penghalusan jalur kamera ke render belum)
- [could] kecepatan: Slow motion optical flow, partial  (M6: memakai frame blending ringan untuk HP menengah di S23, bukan optical flow penuh)

## Left out on purpose (not scored)
- Kebijakan watermark ekspor (gratis vs berbayar): keputusan produk: gratis, tanpa server
- Langganan Pro dan paywall (Play Billing): keputusan produk: gratis, tanpa server
- Penyimpanan cloud proyek: keputusan produk: gratis, tanpa server
- Katalog musik dan efek suara berlisensi: Jutaan klip [5]; hak cipta dan kontrak label; tidak bisa ditiru
- Pustaka template tren TikTok (6k+) dan template bisnis: Konten dan jaringan milik CapCut/TikTok [4]
- Pustaka efek/filter/stiker/font bawaan CapCut: Aset milik atau berlisensi ke CapCut; buat set orisinal sendiri
- AI generatif video dan gambar (Seedance; Sora; Seedream dll): Model milik mitra [1]; di luar slice editor
- Avatar AI dan custom voice: Model dan suara berlisensi [1]
- Integrasi akun TikTok; TikTok Ads Manager; Google Photos: Kesepakatan mitra [4][10]
- Teamspace dan kolaborasi tim; brand library: Di luar slice editor; butuh backend kolaborasi [1][4]
