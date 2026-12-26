package com.contoh.editor.media

import android.content.Context
import com.contoh.editor.domain.TextFontKey
import com.contoh.editor.domain.TextItem
import com.contoh.editor.domain.TextSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

enum class AiTone(val key: String, val label: String) {
    VIRAL("viral", "Viral"),
    CINEMATIC("cinematic", "Sinematik"),
    EDUKASI("edukasi", "Edukasi"),
    JUALAN("jualan", "Promosi"),
}

data class AiScriptResult(
    val lines: List<String>,
    val sourceLabel: String,
    val usedGemini: Boolean,
)

/**
 * Penyedia AI untuk naskah video & auto caption.
 * Menggunakan Gemini REST API bila API key diisi oleh pengguna,
 * dan otomatis memakai engine kreatif lokal saat offline / tanpa key.
 */
object GeminiAiService {
    private const val PREFS_NAME = "editor_ai_prefs"
    private const val KEY_API_KEY = "gemini_api_key"
    private const val KEY_MODEL = "gemini_model"
    const val DEFAULT_MODEL = "gemini-2.5-flash"

    fun loadApiKey(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_API_KEY, "")
            .orEmpty()

    fun loadModel(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_MODEL, DEFAULT_MODEL)
            .orEmpty()
            .ifBlank { DEFAULT_MODEL }

    fun saveConfig(context: Context, apiKey: String, model: String = DEFAULT_MODEL) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_API_KEY, apiKey.trim())
            .putString(KEY_MODEL, model.trim().ifBlank { DEFAULT_MODEL })
            .apply()
    }

    suspend fun generateScript(
        topic: String,
        tone: AiTone,
        apiKey: String,
        model: String = DEFAULT_MODEL,
    ): AiScriptResult = withContext(Dispatchers.IO) {
        val cleanTopic = topic.trim().ifEmpty { "Video pendek keren" }
        if (apiKey.isNotBlank()) {
            val remote = runCatching { callGeminiApi(cleanTopic, tone, apiKey.trim(), model) }.getOrNull()
            if (!remote.isNullOrEmpty()) {
                return@withContext AiScriptResult(
                    lines = remote,
                    sourceLabel = "Gemini Live ($model)",
                    usedGemini = true,
                )
            }
        }
        AiScriptResult(
            lines = generateLocalScript(cleanTopic, tone),
            sourceLabel = "AI Lokal (Siap Offline)",
            usedGemini = false,
        )
    }

    fun generateLocalScript(topic: String, tone: AiTone): List<String> {
        val t = topic.trim().ifEmpty { "momen ini" }
        return when (tone) {
            AiTone.VIRAL -> listOf(
                "STOP scroll! Ini dia $t",
                "Rahasia simpel yang jarang orang tahu",
                "Coba cara ini, hasilnya langsung beda",
                "Simpan & bagikan ke temanmu!",
            )
            AiTone.CINEMATIC -> listOf(
                "Sebuah cerita tentang $t",
                "Setiap detik punya momen berharga",
                "Biarkan visual yang berbicara",
                "Mulai karyamu hari ini",
            )
            AiTone.EDUKASI -> listOf(
                "Cara cepat memahami $t",
                "Langkah 1: Siapkan konsep utamanya",
                "Langkah 2: Potong rapi mengikuti beat",
                "Sekarang giliranmu praktik!",
            )
            AiTone.JUALAN -> listOf(
                "Cari $t terbaik?",
                "Kualitas mantap, hasil maksimal",
                "Cocok buat kreator & pemula",
                "Cek sekarang sebelum kehabisan!",
            )
        }
    }

    fun enhanceToViralHook(content: String, index: Int): String {
        val clean = content.trim()
        if (clean.isEmpty()) return clean
        val withHook = if (index == 0 && !clean.startsWith("STOP", ignoreCase = true)) {
            "STOP! $clean"
        } else {
            clean
        }
        return if (!withHook.endsWith("!")) "$withHook!" else withHook
    }

    fun buildTimedCaptions(
        lines: List<String>,
        totalDurationMs: Long,
        accentArgb: Int = 0xFFFACC15.toInt(),
    ): List<TextItem> {
        val cleanLines = lines.map { it.trim() }.filter { it.isNotEmpty() }
        if (cleanLines.isEmpty()) return emptyList()
        val safeTotal = totalDurationMs.coerceAtLeast(cleanLines.size * 1_500L)
        val stepMs = (safeTotal / cleanLines.size).coerceAtLeast(1_200L)
        return cleanLines.mapIndexed { index, line ->
            val start = index * stepMs
            val dur = (stepMs - 120L).coerceAtLeast(900L)
            TextItem(
                content = line,
                startMs = start,
                durationMs = dur,
                fontKey = TextFontKey.SANS.key,
                sizeSp = 26f,
                colorArgb = if (index % 2 == 0) accentArgb else 0xFFFFFFFF.toInt(),
                posX = 0.5f,
                posY = 0.80f,
                source = TextSource.CAPTION,
            )
        }
    }

    private fun callGeminiApi(topic: String, tone: AiTone, apiKey: String, model: String): List<String> {
        val encodedKey = URLEncoder.encode(apiKey, "UTF-8")
        val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$encodedKey"
        val prompt = "Buat naskah video pendek bahasa Indonesia gaya ${tone.label} untuk topik: \"$topic\". " +
            "Balas hanya 4 baris pendek (maksimal 9 kata per baris), tanpa penomoran atau markdown."

        val body = JSONObject().apply {
            put(
                "contents",
                JSONArray().put(
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", prompt)),
                    ),
                ),
            )
        }

        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 10_000
            readTimeout = 15_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        }
        return try {
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(body.toString())
                writer.flush()
            }
            if (conn.responseCode !in 200..299) return emptyList()
            val raw = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
            val json = JSONObject(raw)
            val text = json.optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
                ?.optJSONObject(0)
                ?.optString("text")
                .orEmpty()
            text.lines()
                .map { it.replace(Regex("^[-*•\\d.)\\s]+"), "").trim() }
                .filter { it.isNotEmpty() }
                .take(4)
        } finally {
            conn.disconnect()
        }
    }
}
