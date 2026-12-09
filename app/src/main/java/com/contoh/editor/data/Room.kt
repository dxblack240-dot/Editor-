package com.contoh.editor.data

import android.content.Context
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.contoh.editor.domain.AudioItem
import com.contoh.editor.domain.AudioSource
import com.contoh.editor.domain.BlendMode
import com.contoh.editor.domain.ClipAspectMode
import com.contoh.editor.domain.Clip
import com.contoh.editor.domain.ClipEffect
import com.contoh.editor.domain.EffectKind
import com.contoh.editor.domain.Keyframe
import com.contoh.editor.domain.KeyframeEasing
import com.contoh.editor.domain.KeyframeProperty
import com.contoh.editor.domain.Project
import com.contoh.editor.domain.ProjectSummary
import com.contoh.editor.domain.SpeedPoint
import com.contoh.editor.domain.StickerItem
import com.contoh.editor.domain.TextItem
import com.contoh.editor.domain.TextSource
import com.contoh.editor.domain.TrackKind
import com.contoh.editor.domain.UserFont
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val aspectW: Int,
    val aspectH: Int,
    val updatedAt: Long,
    val watermarkEnabled: Boolean = false,
    val lowQualityPreview: Boolean = false,
)

@Entity(
    tableName = "clips",
    foreignKeys = [ForeignKey(ProjectEntity::class, ["id"], ["projectId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("projectId")],
)
data class ClipEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val position: Int,
    val uri: String,
    val sourceDurationMs: Long,
    val sourceInMs: Long,
    val sourceOutMs: Long,
    val displayName: String?,
    val isImage: Boolean = false,
    val volume: Float = 1.0f,
    val trackKind: String = "main",
    val timelineStartMs: Long? = null,
    val speed: Float = 1.0f,
    val speedCurveJson: String = "[]",
    val isReversed: Boolean = false,
    val posX: Float = 0.5f,
    val posY: Float = 0.5f,
    val scale: Float = 1.0f,
    val rotationDeg: Float = 0f,
    val opacity: Float = 1.0f,
    val noiseReductionEnabled: Boolean = false,
    val noiseThreshold: Float = 0.05f,
    val trackIndex: Int = 0,
    val zOrder: Int = 0,
    val cropLeft: Float = 0f,
    val cropTop: Float = 0f,
    val cropRight: Float = 1f,
    val cropBottom: Float = 1f,
    val blendMode: String = "normal",
    val aspectMode: String = "fit",
)

@Entity(
    tableName = "text_items",
    foreignKeys = [ForeignKey(ProjectEntity::class, ["id"], ["projectId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index(value = ["projectId", "startMs"], name = "idx_text_timeline")],
)
data class TextItemEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val content: String,
    val startMs: Long,
    val durationMs: Long,
    val fontKey: String,
    val sizeSp: Float,
    val colorArgb: Int,
    val posX: Float,
    val posY: Float,
    val source: String = "manual",
    val templateKey: String? = null,
)

@Entity(
    tableName = "audio_items",
    foreignKeys = [ForeignKey(ProjectEntity::class, ["id"], ["projectId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index(value = ["projectId", "startMs"], name = "idx_audio_project")],
)
data class AudioItemEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val uri: String,
    val displayName: String?,
    val source: String,
    val startMs: Long,
    val sourceDurationMs: Long,
    val sourceInMs: Long,
    val sourceOutMs: Long,
    val volume: Float,
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L,
)

@Entity(
    tableName = "clip_effects",
    foreignKeys = [ForeignKey(ClipEntity::class, ["id"], ["clipId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index(value = ["clipId"], name = "idx_effects_clip")],
)
data class ClipEffectEntity(
    @PrimaryKey val id: String,
    val clipId: String,
    val kind: String,
    val presetKey: String,
    val intensity: Float,
    val durationMs: Long?,
    val paramsJson: String,
)

@Entity(
    tableName = "sticker_items",
    foreignKeys = [ForeignKey(ProjectEntity::class, ["id"], ["projectId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index(value = ["projectId", "startMs"], name = "idx_sticker_timeline")],
)
data class StickerItemEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val stickerKey: String,
    val startMs: Long,
    val durationMs: Long,
    val posX: Float,
    val posY: Float,
    val scale: Float,
    val rotationDeg: Float,
)

@Entity(
    tableName = "keyframes",
    foreignKeys = [ForeignKey(ProjectEntity::class, ["id"], ["projectId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index(value = ["projectId", "targetId", "property", "timeMs"], name = "idx_keyframes_target")],
)
data class KeyframeEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val targetId: String,
    val property: String,
    val timeMs: Long,
    val value: Float,
    val easing: String,
)

@Entity(
    tableName = "user_fonts",
    foreignKeys = [ForeignKey(ProjectEntity::class, ["id"], ["projectId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index(value = ["projectId"], name = "idx_fonts_project")],
)
data class UserFontEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val displayName: String,
    val filePath: String,
)

data class ClipWithEffects(
    @Embedded val clip: ClipEntity,
    @Relation(parentColumn = "id", entityColumn = "clipId") val effects: List<ClipEffectEntity>,
)

data class ProjectWithClips(
    @Embedded val project: ProjectEntity,
    @Relation(entity = ClipEntity::class, parentColumn = "id", entityColumn = "projectId") val clips: List<ClipWithEffects>,
    @Relation(parentColumn = "id", entityColumn = "projectId") val textItems: List<TextItemEntity>,
    @Relation(parentColumn = "id", entityColumn = "projectId") val audioItems: List<AudioItemEntity>,
    @Relation(parentColumn = "id", entityColumn = "projectId") val stickers: List<StickerItemEntity>,
    @Relation(parentColumn = "id", entityColumn = "projectId") val keyframes: List<KeyframeEntity>,
    @Relation(parentColumn = "id", entityColumn = "projectId") val userFonts: List<UserFontEntity>,
)

@Dao
abstract class ProjectDao {
    @Transaction
    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    abstract fun observeAll(): Flow<List<ProjectWithClips>>

    @Transaction
    @Query("SELECT * FROM projects WHERE id = :id")
    abstract suspend fun get(id: String): ProjectWithClips?

    @Upsert abstract suspend fun upsertProject(p: ProjectEntity)
    @Query("DELETE FROM clips WHERE projectId = :id") abstract suspend fun deleteClips(id: String)
    @Insert abstract suspend fun insertClips(c: List<ClipEntity>)
    @Insert abstract suspend fun insertEffects(e: List<ClipEffectEntity>)
    @Query("DELETE FROM text_items WHERE projectId = :id") abstract suspend fun deleteTextItems(id: String)
    @Insert abstract suspend fun insertTextItems(t: List<TextItemEntity>)
    @Query("DELETE FROM audio_items WHERE projectId = :id") abstract suspend fun deleteAudioItems(id: String)
    @Insert abstract suspend fun insertAudioItems(a: List<AudioItemEntity>)
    @Query("DELETE FROM sticker_items WHERE projectId = :id") abstract suspend fun deleteStickers(id: String)
    @Insert abstract suspend fun insertStickers(s: List<StickerItemEntity>)
    @Query("DELETE FROM keyframes WHERE projectId = :id") abstract suspend fun deleteKeyframes(id: String)
    @Insert abstract suspend fun insertKeyframes(k: List<KeyframeEntity>)
    @Query("DELETE FROM user_fonts WHERE projectId = :id") abstract suspend fun deleteUserFonts(id: String)
    @Insert abstract suspend fun insertUserFonts(f: List<UserFontEntity>)
    @Query("DELETE FROM projects WHERE id = :id") abstract suspend fun deleteProject(id: String)

    @Transaction
    open suspend fun replace(
        p: ProjectEntity,
        clips: List<ClipEntity>,
        effects: List<ClipEffectEntity>,
        textItems: List<TextItemEntity>,
        audioItems: List<AudioItemEntity>,
        stickers: List<StickerItemEntity>,
        keyframes: List<KeyframeEntity>,
        userFonts: List<UserFontEntity>,
    ) {
        upsertProject(p)
        deleteClips(p.id)
        insertClips(clips)
        insertEffects(effects)
        deleteTextItems(p.id)
        insertTextItems(textItems)
        deleteAudioItems(p.id)
        insertAudioItems(audioItems)
        deleteStickers(p.id)
        insertStickers(stickers)
        deleteKeyframes(p.id)
        insertKeyframes(keyframes)
        deleteUserFonts(p.id)
        insertUserFonts(userFonts)
    }
}

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE clips ADD COLUMN isImage INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE clips ADD COLUMN volume REAL NOT NULL DEFAULT 1.0")
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS text_items (
                id TEXT NOT NULL PRIMARY KEY,
                projectId TEXT NOT NULL,
                content TEXT NOT NULL,
                startMs INTEGER NOT NULL,
                durationMs INTEGER NOT NULL,
                fontKey TEXT NOT NULL,
                sizeSp REAL NOT NULL,
                colorArgb INTEGER NOT NULL,
                posX REAL NOT NULL,
                posY REAL NOT NULL,
                FOREIGN KEY(projectId) REFERENCES projects(id) ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_text_timeline ON text_items (projectId, startMs)")
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS audio_items (
                id TEXT NOT NULL PRIMARY KEY,
                projectId TEXT NOT NULL,
                uri TEXT NOT NULL,
                displayName TEXT,
                source TEXT NOT NULL,
                startMs INTEGER NOT NULL,
                sourceDurationMs INTEGER NOT NULL,
                sourceInMs INTEGER NOT NULL,
                sourceOutMs INTEGER NOT NULL,
                volume REAL NOT NULL,
                FOREIGN KEY(projectId) REFERENCES projects(id) ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_audio_project ON audio_items (projectId, startMs)")
    }
}

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE clips ADD COLUMN trackKind TEXT NOT NULL DEFAULT 'main'")
        db.execSQL("ALTER TABLE clips ADD COLUMN timelineStartMs INTEGER")
        db.execSQL("ALTER TABLE clips ADD COLUMN speed REAL NOT NULL DEFAULT 1.0")
        db.execSQL("ALTER TABLE clips ADD COLUMN speedCurveJson TEXT NOT NULL DEFAULT '[]'")
        db.execSQL("ALTER TABLE clips ADD COLUMN isReversed INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE clips ADD COLUMN posX REAL NOT NULL DEFAULT 0.5")
        db.execSQL("ALTER TABLE clips ADD COLUMN posY REAL NOT NULL DEFAULT 0.5")
        db.execSQL("ALTER TABLE clips ADD COLUMN scale REAL NOT NULL DEFAULT 1.0")
        db.execSQL("ALTER TABLE clips ADD COLUMN rotationDeg REAL NOT NULL DEFAULT 0.0")
        db.execSQL("ALTER TABLE clips ADD COLUMN opacity REAL NOT NULL DEFAULT 1.0")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS clip_effects (
                id TEXT NOT NULL PRIMARY KEY,
                clipId TEXT NOT NULL,
                kind TEXT NOT NULL,
                presetKey TEXT NOT NULL,
                intensity REAL NOT NULL,
                durationMs INTEGER,
                paramsJson TEXT NOT NULL,
                FOREIGN KEY(clipId) REFERENCES clips(id) ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_effects_clip ON clip_effects (clipId)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS sticker_items (
                id TEXT NOT NULL PRIMARY KEY,
                projectId TEXT NOT NULL,
                stickerKey TEXT NOT NULL,
                startMs INTEGER NOT NULL,
                durationMs INTEGER NOT NULL,
                posX REAL NOT NULL,
                posY REAL NOT NULL,
                scale REAL NOT NULL,
                rotationDeg REAL NOT NULL,
                FOREIGN KEY(projectId) REFERENCES projects(id) ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_sticker_timeline ON sticker_items (projectId, startMs)")
    }
}

val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE projects ADD COLUMN watermarkEnabled INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE text_items ADD COLUMN source TEXT NOT NULL DEFAULT 'manual'")
        db.execSQL("ALTER TABLE text_items ADD COLUMN templateKey TEXT")
        db.execSQL("ALTER TABLE audio_items ADD COLUMN fadeInMs INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE audio_items ADD COLUMN fadeOutMs INTEGER NOT NULL DEFAULT 0")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS keyframes (
                id TEXT NOT NULL PRIMARY KEY,
                projectId TEXT NOT NULL,
                targetId TEXT NOT NULL,
                property TEXT NOT NULL,
                timeMs INTEGER NOT NULL,
                value REAL NOT NULL,
                easing TEXT NOT NULL,
                FOREIGN KEY(projectId) REFERENCES projects(id) ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_keyframes_target ON keyframes (projectId, targetId, property, timeMs)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS user_fonts (
                id TEXT NOT NULL PRIMARY KEY,
                projectId TEXT NOT NULL,
                displayName TEXT NOT NULL,
                filePath TEXT NOT NULL,
                FOREIGN KEY(projectId) REFERENCES projects(id) ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_fonts_project ON user_fonts (projectId)")
    }
}


val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE projects ADD COLUMN lowQualityPreview INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE clips ADD COLUMN noiseReductionEnabled INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE clips ADD COLUMN noiseThreshold REAL NOT NULL DEFAULT 0.05")
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS video_templates (
                id TEXT NOT NULL PRIMARY KEY,
                name TEXT NOT NULL,
                description TEXT NOT NULL,
                aspectW INTEGER NOT NULL,
                aspectH INTEGER NOT NULL,
                slotsJson TEXT NOT NULL
            )
            """.trimIndent(),
        )
    }
}

@Database(
    entities = [
        ProjectEntity::class,
        ClipEntity::class,
        TextItemEntity::class,
        AudioItemEntity::class,
        ClipEffectEntity::class,
        StickerItemEntity::class,
        KeyframeEntity::class,
        UserFontEntity::class,
    ],
    version = 6,
    exportSchema = false,
)
val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE clips ADD COLUMN trackIndex INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE clips ADD COLUMN zOrder INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE clips ADD COLUMN cropLeft REAL NOT NULL DEFAULT 0.0")
        db.execSQL("ALTER TABLE clips ADD COLUMN cropTop REAL NOT NULL DEFAULT 0.0")
        db.execSQL("ALTER TABLE clips ADD COLUMN cropRight REAL NOT NULL DEFAULT 1.0")
        db.execSQL("ALTER TABLE clips ADD COLUMN cropBottom REAL NOT NULL DEFAULT 1.0")
        db.execSQL("ALTER TABLE clips ADD COLUMN blendMode TEXT NOT NULL DEFAULT 'normal'")
        db.execSQL("ALTER TABLE clips ADD COLUMN aspectMode TEXT NOT NULL DEFAULT 'fit'")
    }
}

abstract class AppDb : RoomDatabase() {
    abstract fun dao(): ProjectDao
}

private fun decodeSpeedCurve(json: String): List<SpeedPoint> = runCatching {
    val arr = JSONArray(json)
    List(arr.length()) { idx ->
        val obj = arr.getJSONObject(idx)
        SpeedPoint(obj.getDouble("f").toFloat(), obj.getDouble("s").toFloat())
    }
}.getOrDefault(emptyList())

private fun encodeSpeedCurve(points: List<SpeedPoint>): String {
    val arr = JSONArray()
    points.forEach { pt ->
        arr.put(JSONObject().put("f", pt.fraction.toDouble()).put("s", pt.speed.toDouble()))
    }
    return arr.toString()
}

private fun decodeParams(json: String): Map<String, Float> = runCatching {
    val obj = JSONObject(json)
    buildMap { obj.keys().forEach { k -> put(k, obj.getDouble(k).toFloat()) } }
}.getOrDefault(emptyMap())

private fun encodeParams(params: Map<String, Float>): String {
    val obj = JSONObject()
    params.forEach { (k, v) -> obj.put(k, v.toDouble()) }
    return obj.toString()
}

private fun ProjectWithClips.toDomain(): Project {
    val sortedClips = clips.sortedBy { it.clip.position }
    return Project(
        id = project.id,
        name = project.name,
        aspectW = project.aspectW,
        aspectH = project.aspectH,
        watermarkEnabled = false,
        lowQualityPreview = project.lowQualityPreview,
        clips = sortedClips.map { cw ->
            val c = cw.clip
            Clip(
                id = c.id, uri = c.uri, sourceDurationMs = c.sourceDurationMs, sourceInMs = c.sourceInMs,
                sourceOutMs = c.sourceOutMs, displayName = c.displayName, isImage = c.isImage, volume = c.volume,
                trackKind = TrackKind.fromKey(c.trackKind), timelineStartMs = c.timelineStartMs, speed = c.speed,
                speedCurve = decodeSpeedCurve(c.speedCurveJson), isReversed = c.isReversed,
                posX = c.posX, posY = c.posY, scale = c.scale, rotationDeg = c.rotationDeg, opacity = c.opacity,
                noiseReductionEnabled = c.noiseReductionEnabled, noiseThreshold = c.noiseThreshold,
                trackIndex = if (c.trackKind == "overlay" && c.trackIndex == 0) 1 else c.trackIndex,
                zOrder = if (c.trackKind == "overlay" && c.zOrder == 0) 1 else c.zOrder,
                cropLeft = c.cropLeft, cropTop = c.cropTop, cropRight = c.cropRight, cropBottom = c.cropBottom,
                blendMode = BlendMode.fromKey(c.blendMode),
                aspectMode = ClipAspectMode.fromKey(c.aspectMode),
            )
        },
        textItems = textItems.sortedBy { it.startMs }.map {
            TextItem(
                it.id, it.content, it.startMs, it.durationMs, it.fontKey, it.sizeSp, it.colorArgb,
                it.posX, it.posY, TextSource.fromKey(it.source), it.templateKey,
            )
        },
        audioItems = audioItems.sortedBy { it.startMs }.map {
            AudioItem(
                it.id, it.uri, it.displayName, AudioSource.fromKey(it.source), it.startMs,
                it.sourceDurationMs, it.sourceInMs, it.sourceOutMs, it.volume, it.fadeInMs, it.fadeOutMs,
            )
        },
        effects = sortedClips.flatMap { cw ->
            cw.effects.map { e ->
                ClipEffect(e.id, e.clipId, EffectKind.fromKey(e.kind), e.presetKey, e.intensity, e.durationMs, decodeParams(e.paramsJson))
            }
        },
        stickers = stickers.sortedBy { it.startMs }.map {
            StickerItem(it.id, it.stickerKey, it.startMs, it.durationMs, it.posX, it.posY, it.scale, it.rotationDeg)
        },
        keyframes = keyframes.sortedBy { it.timeMs }.map {
            Keyframe(it.id, it.targetId, KeyframeProperty.fromKey(it.property), it.timeMs, it.value, KeyframeEasing.fromKey(it.easing))
        },
        userFonts = userFonts.map { UserFont(it.id, it.displayName, it.filePath) },
    )
}

class RoomProjectRepository(private val dao: ProjectDao) : ProjectRepository {
    override fun observeAll(): Flow<List<ProjectSummary>> =
        dao.observeAll().map { l -> l.map { ProjectSummary(it.project.id, it.project.name, it.toDomain().totalDurationMs) } }

    override suspend fun load(id: String) = dao.get(id)?.toDomain()

    override suspend fun save(project: Project) {
        val pe = ProjectEntity(project.id, project.name, project.aspectW, project.aspectH, System.currentTimeMillis(), false, project.lowQualityPreview)
        val ces = project.clips.mapIndexed { i, c ->
            ClipEntity(
                c.id, project.id, i, c.uri, c.sourceDurationMs, c.sourceInMs, c.sourceOutMs, c.displayName,
                c.isImage, c.volume, c.trackKind.key, c.timelineStartMs, c.speed, encodeSpeedCurve(c.speedCurve),
                c.isReversed, c.posX, c.posY, c.scale, c.rotationDeg, c.opacity,
                c.noiseReductionEnabled, c.noiseThreshold,
                c.trackIndex, c.zOrder, c.cropLeft, c.cropTop, c.cropRight, c.cropBottom,
                c.blendMode.key, c.aspectMode.key,
            )
        }
        val ees = project.effects.map { e ->
            ClipEffectEntity(e.id, e.clipId, e.kind.key, e.presetKey, e.intensity, e.durationMs, encodeParams(e.params))
        }
        val tes = project.textItems.map { t ->
            TextItemEntity(t.id, project.id, t.content, t.startMs, t.durationMs, t.fontKey, t.sizeSp, t.colorArgb, t.posX, t.posY, t.source.key, t.templateKey)
        }
        val aes = project.audioItems.map { a ->
            AudioItemEntity(a.id, project.id, a.uri, a.displayName, a.source.key, a.startMs, a.sourceDurationMs, a.sourceInMs, a.sourceOutMs, a.volume, a.fadeInMs, a.fadeOutMs)
        }
        val ses = project.stickers.map { s ->
            StickerItemEntity(s.id, project.id, s.stickerKey, s.startMs, s.durationMs, s.posX, s.posY, s.scale, s.rotationDeg)
        }
        val kes = project.keyframes.map { k ->
            KeyframeEntity(k.id, project.id, k.targetId, k.property.key, k.timeMs, k.value, k.easing.key)
        }
        val fes = project.userFonts.map { f ->
            UserFontEntity(f.id, project.id, f.displayName, f.filePath)
        }
        dao.replace(pe, ces, ees, tes, aes, ses, kes, fes)
    }

    override suspend fun delete(id: String) = dao.deleteProject(id)
}

object AppGraph {
    lateinit var repo: ProjectRepository
        private set

    fun init(context: Context) {
        if (!::repo.isInitialized) {
            val db = Room.databaseBuilder(context, AppDb::class.java, "editor.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                .build()
            repo = RoomProjectRepository(db.dao())
        }
    }
}
