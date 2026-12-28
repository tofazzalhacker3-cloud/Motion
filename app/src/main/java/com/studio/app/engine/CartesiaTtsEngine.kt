package com.studio.app.engine

import com.studio.app.data.MotionXCatalog
import com.studio.app.data.local.CartesiaDefaults
import com.studio.app.data.local.StudioSettings
import com.studio.app.model.CartesiaVoiceCategory
import com.studio.app.model.CharacterEmotion
import com.studio.app.model.CharacterRig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class CartesiaRemoteVoice(
    val id: String,
    val name: String,
    val description: String,
    val language: String,
    val gender: String
)

data class CartesiaSynthResult(
    val wavBytes: ByteArray?,
    val category: CartesiaVoiceCategory,
    val error: String? = null
)

/**
 * Pure Kotlin Cartesia AI TTS client (`https://api.cartesia.ai/tts/bytes`).
 * - Requires user-supplied API key in StudioSettings (no default key hardcoded).
 * - Automatically classifies each dialogue line into Boy, Girl, Young, Old, or Ghost.
 * - Supports fetching voices from the user's account and auto-assigning all 5 categories.
 * - Applies eerie pitch-drop + slapback reverb DSP on Ghost lines.
 */
object CartesiaTtsEngine {

    private const val CONNECT_TIMEOUT_MS = 12_000
    private const val READ_TIMEOUT_MS = 28_000

    private val GHOST_KEYWORDS = listOf(
        "ghost", "spirit", "demon", "witch", "monster", "horror", "bhoot", "bhut", "jinn", "jin",
        "pret", "shakchunni", "petni", "zombie", "vampire", "shadow", "haunt", "devil",
        "ভূত", "ভুত", "জ্বিন", "জিন", "প্রেত", "পেত্নী", "শাকচুন্নি", "রাক্ষস", "ডাইনি", "অশরীরী", "আত্মা", "দানব", "কবর"
    )

    private val OLD_KEYWORDS = listOf(
        "grandpa", "grandfather", "grandma", "grandmother", "elder", "old ", "oldman", "oldwoman",
        "dada", "dadu", "nana", "nanu", "dadi", "nani", "baba", "father", "papa", "uncle", "chacha",
        "mama", "kaka", "imam", "hujur", "maulana", "sheikh", "teacher", "sir", "doctor", "prof",
        "বৃদ্ধ", "দাদা", "দাদু", "দাদি", "নানা", "নানি", "বাবা", "আব্বা", "চাচা", "মামা", "কাকা", "হুজুর", "ইমাম", "শিক্ষক", "মুরুব্বি", "বুড়ো", "বুড়ি", "বুড়ি"
    )

    private val GIRL_KEYWORDS = listOf(
        "girl", "woman", "female", "mother", "mom", "ma", "sister", "wife", "aunt", "daughter",
        "mina", "tina", "rimi", "riya", "sara", "sadia", "nusrat", "ayesha", "aisha", "fatima",
        "farhana", "tania", "priya", "puja", "anika", "sumi", "laila", "she", "her", "mrs", "miss",
        "মেয়ে", "মেয়ে", "নারী", "মা", "আম্মা", "বোন", "আপু", "স্ত্রী", "বউ", "খালা", "ফুপু", "কন্যা", "ভালোবাসার", "মিনা", "রিমি", "রিয়া", "সাদিয়া"
    )

    private val BOY_KEYWORDS = listOf(
        "boy", "child", "kid", "son", "baby", "junior", "little", "student", "chotu", "khoka",
        "munna", "raju", "babu", "tinku", "pappu", "baccha", "bachcha", "teen",
        "ছেলে", "খোকা", "বাচ্চা", "শিশু", "ছোট", "পুত্র", "বাবু", "রাজু", "খোকন", "ছাত্র"
    )

    private val YOUNG_KEYWORDS = listOf(
        "young", "man", "narrator", "host", "brother", "friend", "hero", "sumon", "rafi", "rahim",
        "karim", "arjun", "tanvir", "rakib", "hasan", "kamal", "salman", "shakib", "mehedi", "fahim",
        "বর্ণনা", "বন্ধু", "ভাই", "যুবক", "মানুষ", "রফি", "সুমন", "রহিম", "করিম", "তানভীর", "রাকিব"
    )

    /**
     * Classifies a speaker / dialogue line into one of the 5 Cartesia voice categories:
     * Ghost -> Old -> Boy -> Girl -> Young (fallback narrator).
     */
    fun detectVoiceCategory(
        speaker: String,
        rig: CharacterRig? = null,
        emotion: CharacterEmotion = CharacterEmotion.NORMAL,
        text: String = ""
    ): CartesiaVoiceCategory {
        val spk = speaker.trim().lowercase()
        val role = rig?.role?.lowercase().orEmpty()
        val id = rig?.id?.lowercase().orEmpty()
        val combined = "$spk $role $id"
        val txtLow = text.lowercase()

        // 1. Ghost / supernatural has highest priority so horror roles always sound eerie
        if (GHOST_KEYWORDS.any { it in combined } ||
            (spk.contains("voice") && GHOST_KEYWORDS.any { it in txtLow }) ||
            (emotion == CharacterEmotion.FEAR && GHOST_KEYWORDS.any { it in txtLow })
        ) {
            return CartesiaVoiceCategory.GHOST
        }

        // 2. Rig metadata when available
        if (rig != null) {
            when {
                rig.isElder && rig.isFemale -> return CartesiaVoiceCategory.OLD
                rig.isElder -> return CartesiaVoiceCategory.OLD
                rig.isChild && rig.isFemale -> return CartesiaVoiceCategory.GIRL
                rig.isChild -> return CartesiaVoiceCategory.BOY
                rig.isFemale -> return CartesiaVoiceCategory.GIRL
            }
        }

        // 3. Speaker / role keyword classification (Bangla + English)
        if (OLD_KEYWORDS.any { it in combined }) return CartesiaVoiceCategory.OLD
        if (BOY_KEYWORDS.any { it in combined }) return CartesiaVoiceCategory.BOY
        if (GIRL_KEYWORDS.any { it in combined }) return CartesiaVoiceCategory.GIRL
        if (YOUNG_KEYWORDS.any { it in combined }) return CartesiaVoiceCategory.YOUNG

        // 4. Match against catalog character rig if speaker matches a named character
        if (speaker.isNotBlank()) {
            val catalogMatch = MotionXCatalog.characters.firstOrNull {
                it.name.equals(speaker.trim(), ignoreCase = true) ||
                    it.id.equals(speaker.trim(), ignoreCase = true)
            }
            if (catalogMatch != null) {
                return when {
                    catalogMatch.isElder -> CartesiaVoiceCategory.OLD
                    catalogMatch.isChild && catalogMatch.isFemale -> CartesiaVoiceCategory.GIRL
                    catalogMatch.isChild -> CartesiaVoiceCategory.BOY
                    catalogMatch.isFemale -> CartesiaVoiceCategory.GIRL
                    else -> CartesiaVoiceCategory.YOUNG
                }
            }
        }

        // 5. Default narrator / young adult voice
        return CartesiaVoiceCategory.YOUNG
    }

    /**
     * Synthesizes a single line via Cartesia REST API returning raw WAV bytes (`pcm_s16le`, 48kHz).
     */
    suspend fun synthesizeLineWavBytes(
        settings: StudioSettings,
        transcript: String,
        category: CartesiaVoiceCategory,
        speed: Float = 1.0f,
        volume: Float = 1.0f
    ): CartesiaSynthResult = withContext(Dispatchers.IO) {
        val cleanText = StoryAndJsonEngine.cleanSpokenLine(transcript)
        if (cleanText.isBlank()) {
            return@withContext CartesiaSynthResult(null, category, "Empty transcript")
        }
        val apiKey = settings.cartesiaApiKey.trim()
        if (apiKey.isEmpty()) {
            return@withContext CartesiaSynthResult(null, category, "Add your Cartesia API key in Settings")
        }
        val voiceId = settings.voiceIdFor(category)
        if (voiceId.isEmpty()) {
            return@withContext CartesiaSynthResult(null, category, "No Cartesia Voice ID assigned for ${category.label}")
        }

        val endpoint = settings.cartesiaBaseUrl.trim().ifBlank { CartesiaDefaults.ENDPOINT_URL }
        val modelId = settings.cartesiaModelId.trim().ifBlank { CartesiaDefaults.MODEL_ID }
        val apiVersion = settings.cartesiaApiVersion.trim().ifBlank { CartesiaDefaults.API_VERSION }

        val clampedSpeed = speed.coerceIn(0.60f, 1.50f)
        val clampedVol = volume.coerceIn(0.50f, 2.00f)

        val payload = JSONObject().apply {
            put("model_id", modelId)
            put("transcript", cleanText)
            put("voice", voiceId)
            put("output_format", JSONObject().apply {
                put("container", "wav")
                put("encoding", "pcm_s16le")
                put("sample_rate", AudioStudioEngine.SAMPLE_RATE)
            })
            put("generation_config", JSONObject().apply {
                put("speed", clampedSpeed.toDouble())
                put("volume", clampedVol.toDouble())
            })
        }

        var conn: HttpURLConnection? = null
        try {
            coroutineContext.ensureActive()
            conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                doOutput = true
                setRequestProperty("Cartesia-Version", apiVersion)
                setRequestProperty("X-API-Key", apiKey)
                setRequestProperty("Content-Type", "application/json")
            }
            conn.outputStream.use { os ->
                os.write(payload.toString().toByteArray(Charsets.UTF_8))
                os.flush()
            }
            coroutineContext.ensureActive()
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val bodyBytes = stream?.use { it.readBytes() } ?: ByteArray(0)
            if (code !in 200..299) {
                val friendly = when (code) {
                    401, 403 -> "Invalid or unauthorized Cartesia API key"
                    429 -> "Cartesia rate limit reached — wait and retry"
                    else -> bodyBytes.toString(Charsets.UTF_8).take(140).ifBlank { "HTTP $code" }
                }
                return@withContext CartesiaSynthResult(null, category, "Cartesia error ($code): $friendly")
            }
            if (bodyBytes.size <= 44) {
                return@withContext CartesiaSynthResult(null, category, "Empty audio returned by Cartesia")
            }
            CartesiaSynthResult(bodyBytes, category, null)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            CartesiaSynthResult(null, category, e.message ?: "Network error contacting Cartesia")
        } finally {
            conn?.disconnect()
        }
    }

    /**
     * Fetches the user's available voices from `GET <origin>/voices` using their own API key.
     */
    suspend fun fetchVoices(settings: StudioSettings): Result<List<CartesiaRemoteVoice>> =
        withContext(Dispatchers.IO) {
            val apiKey = settings.cartesiaApiKey.trim()
            if (apiKey.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("Enter your Cartesia API key first"))
            }
            val voicesUrl = deriveVoicesUrl(settings.cartesiaBaseUrl)
            val apiVersion = settings.cartesiaApiVersion.trim().ifBlank { CartesiaDefaults.API_VERSION }
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(voicesUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    setRequestProperty("Cartesia-Version", apiVersion)
                    setRequestProperty("X-API-Key", apiKey)
                    setRequestProperty("Accept", "application/json")
                }
                val code = conn.responseCode
                val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
                    ?.use { it.readBytes().toString(Charsets.UTF_8) }
                    .orEmpty()
                if (code !in 200..299) {
                    return@withContext Result.failure(IllegalStateException("Cartesia voices error ($code): ${body.take(140)}"))
                }
                val trimmed = body.trim()
                val arr: JSONArray = when {
                    trimmed.startsWith("[") -> JSONArray(trimmed)
                    trimmed.startsWith("{") -> JSONObject(trimmed).optJSONArray("data") ?: JSONArray()
                    else -> JSONArray()
                }
                val voices = buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val id = obj.optString("id").trim()
                        if (id.isEmpty()) continue
                        add(
                            CartesiaRemoteVoice(
                                id = id,
                                name = obj.optString("name", id.take(8)),
                                description = obj.optString("description", ""),
                                language = obj.optString("language", ""),
                                gender = obj.optString("gender", "")
                            )
                        )
                    }
                }
                Result.success(voices)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Result.failure(e)
            } finally {
                conn?.disconnect()
            }
        }

    /**
     * Picks the best distinct voice IDs from the fetched Cartesia list for all 5 slots:
     * Boy, Girl, Young, Old, and Ghost.
     */
    fun autoAssignVoiceCategories(voices: List<CartesiaRemoteVoice>): Map<CartesiaVoiceCategory, String> {
        if (voices.isEmpty()) return emptyMap()
        val used = mutableSetOf<String>()
        val result = mutableMapOf<CartesiaVoiceCategory, String>()

        fun pick(matchers: (CartesiaRemoteVoice) -> Int): String? {
            val ranked = voices
                .map { v -> v to matchers(v) }
                .sortedWith(compareByDescending<Pair<CartesiaRemoteVoice, Int>> { it.second }
                    .thenBy { if (it.first.id in used) 1 else 0 })
            val best = ranked.firstOrNull { it.first.id !in used && it.second > 0 }
                ?: ranked.firstOrNull { it.first.id !in used }
                ?: ranked.firstOrNull()
            return best?.first?.id?.also { used.add(it) }
        }

        fun score(v: CartesiaRemoteVoice, words: List<String>, preferredGender: String? = null): Int {
            val blob = "${v.name} ${v.description} ${v.gender}".lowercase()
            var s = 0
            words.forEach { if (it in blob) s += 3 }
            if (preferredGender != null && v.gender.equals(preferredGender, ignoreCase = true)) s += 4
            if (v.language.startsWith("bn", ignoreCase = true) || v.language.startsWith("hi", ignoreCase = true)) s += 1
            return s
        }

        pick { score(it, listOf("ghost", "whisper", "eerie", "dark", "scary", "horror", "raspy", "mystery", "deep")) }
            ?.let { result[CartesiaVoiceCategory.GHOST] = it }

        pick { score(it, listOf("old", "elder", "wise", "grandfather", "grandma", "senior", "mature", "deep", "warm"), "masculine") }
            ?.let { result[CartesiaVoiceCategory.OLD] = it }

        pick { score(it, listOf("boy", "child", "kid", "youth", "bright", "playful", "young"), "masculine") }
            ?.let { result[CartesiaVoiceCategory.BOY] = it }

        pick { score(it, listOf("girl", "woman", "female", "lady", "mother", "soft", "sweet", "warm"), "feminine") }
            ?.let { result[CartesiaVoiceCategory.GIRL] = it }

        pick { score(it, listOf("young", "narrator", "story", "friendly", "casual", "modern", "clear"), "masculine") }
            ?.let { result[CartesiaVoiceCategory.YOUNG] = it }

        return result
    }

    /**
     * Converts raw Cartesia WAV bytes into 48kHz mono 16-bit PCM.
     */
    fun decodeWavBytesToMonoPcm(wavBytes: ByteArray): ShortArray {
        if (wavBytes.size < 44) return ShortArray(0)
        val bb = ByteBuffer.wrap(wavBytes).order(ByteOrder.LITTLE_ENDIAN)
        var pos = 12
        var channels = 1
        var sampleRate = AudioStudioEngine.SAMPLE_RATE
        var bitsPerSample = 16
        var dataOffset = -1
        var dataSize = 0
        while (pos + 8 <= wavBytes.size) {
            val chunkId = String(wavBytes, pos, 4, Charsets.US_ASCII)
            val chunkSize = bb.getInt(pos + 4).coerceAtLeast(0)
            if (chunkId == "fmt " && pos + 24 <= wavBytes.size) {
                channels = bb.getShort(pos + 10).toInt().coerceAtLeast(1)
                sampleRate = bb.getInt(pos + 12).coerceAtLeast(8000)
                bitsPerSample = bb.getShort(pos + 22).toInt().coerceAtLeast(8)
            } else if (chunkId == "data") {
                dataOffset = pos + 8
                dataSize = min(chunkSize, wavBytes.size - dataOffset)
                break
            }
            pos += 8 + chunkSize + (chunkSize and 1)
        }
        if (dataOffset < 0 || dataSize <= 0 || bitsPerSample != 16) {
            dataOffset = 44
            dataSize = wavBytes.size - 44
        }
        val totalShorts = dataSize / 2
        val frames = totalShorts / channels
        if (frames <= 0) return ShortArray(0)
        val mono = ShortArray(frames) { i ->
            var sum = 0
            for (c in 0 until channels) {
                val byteIdx = dataOffset + (i * channels + c) * 2
                if (byteIdx + 1 < wavBytes.size) {
                    sum += bb.getShort(byteIdx).toInt()
                }
            }
            (sum / channels).toShort()
        }
        return if (sampleRate == AudioStudioEngine.SAMPLE_RATE) {
            mono
        } else {
            val newLen = ((mono.size.toLong() * AudioStudioEngine.SAMPLE_RATE) / sampleRate).toInt().coerceAtLeast(1)
            ShortArray(newLen) { i ->
                val src = (i.toDouble() * sampleRate) / AudioStudioEngine.SAMPLE_RATE
                val i0 = floor(src).toInt().coerceIn(0, mono.lastIndex)
                val i1 = min(i0 + 1, mono.lastIndex)
                val frac = (src - i0).toFloat()
                (mono[i0] * (1f - frac) + mono[i1] * frac).roundToInt().toShort()
            }
        }
    }

    /**
     * Adds an eerie ghost treatment: subtle pitch drop (~0.86x) + dark slapback echo tail.
     */
    fun applyGhostEffect(pcm: ShortArray, sampleRate: Int = AudioStudioEngine.SAMPLE_RATE): ShortArray {
        if (pcm.isEmpty()) return pcm
        val pitchFactor = 0.86f
        val slowedLen = (pcm.size / pitchFactor).roundToInt().coerceAtLeast(1)
        val echoTail = (sampleRate * 0.42f).roundToInt()
        val out = FloatArray(slowedLen + echoTail)
        for (i in 0 until slowedLen) {
            val src = i * pitchFactor
            val i0 = floor(src).toInt().coerceIn(0, pcm.lastIndex)
            val i1 = min(i0 + 1, pcm.lastIndex)
            val frac = src - i0
            out[i] = (pcm[i0] * (1f - frac) + pcm[i1] * frac) / 32768f
        }
        val d1 = (sampleRate * 0.145f).roundToInt()
        val d2 = (sampleRate * 0.295f).roundToInt()
        for (i in out.indices) {
            if (i >= d1) out[i] += out[i - d1] * 0.34f
            if (i >= d2) out[i] += out[i - d2] * 0.20f
        }
        var peak = 0.01f
        for (v in out) peak = max(peak, abs(v))
        val norm = if (peak > 0.96f) 0.94f / peak else 1f
        return ShortArray(out.size) { i ->
            (out[i] * norm * 32767f).roundToInt().coerceIn(-32767, 32767).toShort()
        }
    }

    fun buildPreviewSampleText(category: CartesiaVoiceCategory): String = when (category) {
        CartesiaVoiceCategory.BOY -> "Hey! Look at that bright village morning, let's run outside!"
        CartesiaVoiceCategory.GIRL -> "Wait for me, I want to hear the whole story too."
        CartesiaVoiceCategory.YOUNG -> "Welcome to Cartoon Studio. Every scene comes alive with your voice."
        CartesiaVoiceCategory.OLD -> "Listen carefully, my child. Kindness is the greatest treasure of all."
        CartesiaVoiceCategory.GHOST -> "Who walks through this silent graveyard after midnight..."
    }

    internal fun deriveVoicesUrl(ttsEndpoint: String): String {
        return runCatching {
            val uri = URI(ttsEndpoint.trim().ifBlank { CartesiaDefaults.ENDPOINT_URL })
            val portPart = if (uri.port > 0) ":${uri.port}" else ""
            "${uri.scheme}://${uri.host}$portPart/voices"
        }.getOrDefault(CartesiaDefaults.VOICES_URL)
    }
}
