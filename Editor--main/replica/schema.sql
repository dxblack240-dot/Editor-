-- schema.sql: kontrak database untuk editor video Android (SQLite lewat Room)
--
-- Aturan umum
--   id            TEXT UUID, dibuat di Kotlin (UUID.randomUUID().toString())
--   waktu absolut INTEGER = epoch milidetik UTC (created_at, updated_at, finished_at)
--   durasi/posisi INTEGER = milidetik (ms)
--   boolean       INTEGER 0/1
--   tidak ada user_id: satu perangkat = satu pemilik. Tambahkan user_id HANYA jika kelak ada sinkronisasi cloud.
--   Room tidak punya anotasi untuk CHECK atau partial index (sepengetahuan saya), jadi file ini adalah KONTRAK:
--   tegakkan aturannya di Kotlin (validasi di repository) dan tes unit; jalankan file ini di sqlite3 untuk memeriksa.
--   Aturan on delete: semua anak ikut terhapus bersama project (cascade). File video asli di galeri TIDAK pernah dihapus.

PRAGMA foreign_keys = ON;

-- 1. Proyek ---------------------------------------------------------------
CREATE TABLE projects (
  id          TEXT PRIMARY KEY NOT NULL,
  name        TEXT NOT NULL,
  aspect_w    INTEGER NOT NULL DEFAULT 9  CHECK (aspect_w > 0),
  aspect_h    INTEGER NOT NULL DEFAULT 16 CHECK (aspect_h > 0),
  fps         INTEGER NOT NULL DEFAULT 30 CHECK (fps IN (24, 25, 30, 50, 60)),
  cover_uri   TEXT,
  created_at  INTEGER NOT NULL,
  updated_at  INTEGER NOT NULL
);
CREATE INDEX idx_projects_updated ON projects (updated_at DESC);

-- 2. Media yang diimpor (video, foto, audio) -------------------------------
CREATE TABLE media_assets (
  id            TEXT PRIMARY KEY NOT NULL,
  project_id    TEXT NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
  uri           TEXT NOT NULL,
  kind          TEXT NOT NULL CHECK (kind IN ('video', 'image', 'audio')),
  display_name  TEXT,
  duration_ms   INTEGER CHECK (duration_ms IS NULL OR duration_ms > 0),  -- NULL untuk foto
  width         INTEGER,
  height        INTEGER,
  rotation_deg  INTEGER NOT NULL DEFAULT 0 CHECK (rotation_deg IN (0, 90, 180, 270)),
  has_audio     INTEGER NOT NULL DEFAULT 0 CHECK (has_audio IN (0, 1)),
  is_missing    INTEGER NOT NULL DEFAULT 0 CHECK (is_missing IN (0, 1)),  -- file hilang atau izin akses habis
  created_at    INTEGER NOT NULL
);
CREATE INDEX idx_media_project ON media_assets (project_id);

-- 3. Klip di timeline (video utama dan overlay) -----------------------------
-- Track 'main'   : urutan berdasarkan position; waktu mulai = jumlah durasi klip sebelumnya; timeline_start_ms NULL
-- Track 'overlay': berdiri di atas video utama; timeline_start_ms wajib terisi
-- Durasi di timeline = (source_out_ms - source_in_ms) / speed. Foto: source_in = 0, source_out = durasi tampil.
CREATE TABLE clips (
  id                 TEXT PRIMARY KEY NOT NULL,
  project_id         TEXT NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
  media_asset_id     TEXT NOT NULL REFERENCES media_assets(id) ON DELETE CASCADE,
  track_kind         TEXT NOT NULL DEFAULT 'main' CHECK (track_kind IN ('main', 'overlay')),
  position           INTEGER NOT NULL CHECK (position >= 0),
  timeline_start_ms  INTEGER CHECK (timeline_start_ms IS NULL OR timeline_start_ms >= 0),
  source_in_ms       INTEGER NOT NULL CHECK (source_in_ms >= 0),
  source_out_ms      INTEGER NOT NULL,
  speed              REAL NOT NULL DEFAULT 1.0 CHECK (speed >= 0.1 AND speed <= 100),
  is_reversed        INTEGER NOT NULL DEFAULT 0 CHECK (is_reversed IN (0, 1)),
  volume             REAL NOT NULL DEFAULT 1.0 CHECK (volume >= 0 AND volume <= 2),
  pos_x              REAL NOT NULL DEFAULT 0,     -- offset dalam fraksi lebar kanvas
  pos_y              REAL NOT NULL DEFAULT 0,
  scale              REAL NOT NULL DEFAULT 1.0 CHECK (scale > 0),
  rotation_deg       REAL NOT NULL DEFAULT 0,
  opacity            REAL NOT NULL DEFAULT 1.0 CHECK (opacity >= 0 AND opacity <= 1),
  created_at         INTEGER NOT NULL,
  updated_at         INTEGER NOT NULL,
  CONSTRAINT trim_valid CHECK (source_out_ms > source_in_ms),
  CONSTRAINT track_start_consistent CHECK (
    (track_kind = 'main'    AND timeline_start_ms IS NULL) OR
    (track_kind = 'overlay' AND timeline_start_ms IS NOT NULL)
  )
);
CREATE INDEX idx_clips_order ON clips (project_id, track_kind, position);
CREATE INDEX idx_clips_media ON clips (media_asset_id);

-- 4. Teks (manual, hasil auto captions, atau penanda TTS) -------------------
CREATE TABLE text_items (
  id            TEXT PRIMARY KEY NOT NULL,
  project_id    TEXT NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
  source        TEXT NOT NULL DEFAULT 'manual' CHECK (source IN ('manual', 'caption', 'tts')),
  content       TEXT NOT NULL,
  start_ms      INTEGER NOT NULL CHECK (start_ms >= 0),
  duration_ms   INTEGER NOT NULL CHECK (duration_ms > 0),
  font_key      TEXT NOT NULL DEFAULT 'builtin:default',   -- 'builtin:<nama>' atau 'user:<uri>'
  size_sp       REAL NOT NULL DEFAULT 24 CHECK (size_sp > 0),
  color_argb    INTEGER NOT NULL DEFAULT -1,               -- -1 = putih opak (0xFFFFFFFF)
  pos_x         REAL NOT NULL DEFAULT 0.5 CHECK (pos_x BETWEEN 0 AND 1),
  pos_y         REAL NOT NULL DEFAULT 0.8 CHECK (pos_y BETWEEN 0 AND 1),
  rotation_deg  REAL NOT NULL DEFAULT 0,
  style_json    TEXT NOT NULL DEFAULT '{}',                -- bold, miring, outline, bayangan, latar
  anim_in       TEXT,
  anim_out      TEXT,
  created_at    INTEGER NOT NULL,
  updated_at    INTEGER NOT NULL
);
CREATE INDEX idx_text_timeline ON text_items (project_id, start_ms);

-- 5. Audio (musik lokal, hasil ekstrak, voiceover, TTS) ----------------------
CREATE TABLE audio_items (
  id              TEXT PRIMARY KEY NOT NULL,
  project_id      TEXT NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
  media_asset_id  TEXT NOT NULL REFERENCES media_assets(id) ON DELETE CASCADE,
  source          TEXT NOT NULL CHECK (source IN ('local', 'extracted', 'voiceover', 'tts')),
  track_index     INTEGER NOT NULL DEFAULT 0 CHECK (track_index >= 0),
  start_ms        INTEGER NOT NULL CHECK (start_ms >= 0),
  source_in_ms    INTEGER NOT NULL DEFAULT 0 CHECK (source_in_ms >= 0),
  source_out_ms   INTEGER NOT NULL,
  volume          REAL NOT NULL DEFAULT 1.0 CHECK (volume >= 0 AND volume <= 2),
  fade_in_ms      INTEGER NOT NULL DEFAULT 0 CHECK (fade_in_ms >= 0),
  fade_out_ms     INTEGER NOT NULL DEFAULT 0 CHECK (fade_out_ms >= 0),
  created_at      INTEGER NOT NULL,
  CONSTRAINT audio_trim_valid CHECK (source_out_ms > source_in_ms)
);
CREATE INDEX idx_audio_project ON audio_items (project_id, track_index, start_ms);
CREATE INDEX idx_audio_media ON audio_items (media_asset_id);

-- 6. Efek pada klip: filter, efek, adjust, animasi, transisi -----------------
-- 'transition_out' = transisi dari klip ini ke klip berikutnya.
-- preset_key menunjuk ke preset BUATAN SENDIRI di dalam kode/aset app (bukan aset CapCut).
CREATE TABLE clip_effects (
  id           TEXT PRIMARY KEY NOT NULL,
  clip_id      TEXT NOT NULL REFERENCES clips(id) ON DELETE CASCADE,
  kind         TEXT NOT NULL CHECK (kind IN ('filter', 'effect', 'adjust', 'animation_in', 'animation_out', 'transition_out')),
  preset_key   TEXT NOT NULL,
  intensity    REAL NOT NULL DEFAULT 1.0 CHECK (intensity >= 0 AND intensity <= 1),
  duration_ms  INTEGER CHECK (duration_ms IS NULL OR duration_ms > 0),
  params_json  TEXT NOT NULL DEFAULT '{}',
  created_at   INTEGER NOT NULL
);
CREATE INDEX idx_effects_clip ON clip_effects (clip_id);
-- Satu filter, satu animasi masuk, satu animasi keluar, satu transisi per klip. 'effect' dan 'adjust' boleh banyak.
CREATE UNIQUE INDEX uq_effects_single_kind ON clip_effects (clip_id, kind)
  WHERE kind IN ('filter', 'animation_in', 'animation_out', 'transition_out');

-- 7. Keyframe (fase lanjutan) ----------------------------------------------
CREATE TABLE keyframes (
  id        TEXT PRIMARY KEY NOT NULL,
  clip_id   TEXT NOT NULL REFERENCES clips(id) ON DELETE CASCADE,
  property  TEXT NOT NULL CHECK (property IN ('pos_x', 'pos_y', 'scale', 'rotation_deg', 'opacity', 'volume')),
  time_ms   INTEGER NOT NULL CHECK (time_ms >= 0),   -- relatif terhadap awal klip
  value     REAL NOT NULL,
  easing    TEXT NOT NULL DEFAULT 'linear' CHECK (easing IN ('linear', 'ease_in', 'ease_out', 'ease_in_out'))
);
CREATE UNIQUE INDEX uq_keyframe_point ON keyframes (clip_id, property, time_ms);

-- 8. Pekerjaan ekspor --------------------------------------------------------
-- project_snapshot_json = salinan proyek saat tombol Export ditekan, supaya mengedit sambil ekspor tidak merusak hasil.
CREATE TABLE export_jobs (
  id                    TEXT PRIMARY KEY NOT NULL,
  project_id            TEXT NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
  project_snapshot_json TEXT NOT NULL,
  resolution_height     INTEGER NOT NULL CHECK (resolution_height IN (480, 720, 1080, 1440, 2160)),
  fps                   INTEGER NOT NULL CHECK (fps IN (24, 25, 30, 50, 60)),
  bitrate_kbps          INTEGER CHECK (bitrate_kbps IS NULL OR bitrate_kbps > 0),
  format                TEXT NOT NULL DEFAULT 'mp4' CHECK (format IN ('mp4')),
  hdr                   INTEGER NOT NULL DEFAULT 0 CHECK (hdr IN (0, 1)),
  watermark             INTEGER NOT NULL DEFAULT 0 CHECK (watermark IN (0, 1)),
  status                TEXT NOT NULL DEFAULT 'queued'
                          CHECK (status IN ('queued', 'running', 'succeeded', 'failed', 'cancelled')),
  progress_percent      INTEGER NOT NULL DEFAULT 0 CHECK (progress_percent BETWEEN 0 AND 100),
  output_uri            TEXT,
  error_code            TEXT,
  created_at            INTEGER NOT NULL,
  finished_at           INTEGER
);
CREATE INDEX idx_export_project ON export_jobs (project_id, created_at DESC);
