package com.fitbud.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.util.Base64
import com.fitbud.app.BuildConfig
import com.fitbud.core.domain.audio.AudioCoachVoicePersona
import com.fitbud.core.domain.audio.AudioCueCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest

/**
 * Plays studio-quality bundled neural coach voice clips (`assets/audio_coach/`) via [MediaPlayer]
 * and optionally synthesizes dynamic phrases with Gemini TTS (`gemini-2.5-flash-preview-tts`)
 * when `BuildConfig.GEMINI_API_KEY` is configured (`CHG-0039`).
 */
class ExternalNeuralTtsClient(
    private val context: Context,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private var activePlayer: MediaPlayer? = null

    fun playBundledClip(
        spokenText: String,
        persona: AudioCoachVoicePersona,
    ): Boolean {
        val clipKey = AudioCueCatalog.resolveClipKey(spokenText) ?: return false
        val folder = AudioCueCatalog.assetFolderFor(persona)
        val candidates = listOf("audio_coach/$folder/$clipKey.wav", "audio_coach/$folder/$clipKey.mp3")
        return candidates.any(::playAssetPath)
    }

    suspend fun fetchAndPlayGeminiClip(
        spokenText: String,
        persona: AudioCoachVoicePersona,
    ): Boolean {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isBlank()) return false
        val cachedFile = resolveCacheFile(spokenText, persona)
        val ready =
            if (cachedFile.exists() && cachedFile.length() > 0L) {
                true
            } else {
                val pcm = synthesizeGeminiPcm(apiKey, spokenText, persona)
                if (pcm != null) {
                    writeWavFile(cachedFile, pcm, GEMINI_SAMPLE_RATE_HZ)
                    true
                } else {
                    false
                }
            }
        return if (ready) withContext(Dispatchers.Main) { playLocalFile(cachedFile) } else false
    }

    fun release() {
        runCatching {
            activePlayer?.stop()
            activePlayer?.release()
        }
        activePlayer = null
    }

    private fun playAssetPath(assetPath: String): Boolean =
        runCatching {
            context.assets.openFd(assetPath).use { afd ->
                release()
                val player =
                    MediaPlayer().apply {
                        setAudioAttributes(buildSpeechAttributes())
                        setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                        setOnCompletionListener { mp ->
                            runCatching { mp.release() }
                            if (activePlayer === mp) activePlayer = null
                        }
                        prepare()
                        start()
                    }
                activePlayer = player
            }
            true
        }.getOrDefault(false)

    private fun playLocalFile(file: File): Boolean =
        runCatching {
            release()
            val player =
                MediaPlayer().apply {
                    setAudioAttributes(buildSpeechAttributes())
                    setDataSource(file.absolutePath)
                    setOnCompletionListener { mp ->
                        runCatching { mp.release() }
                        if (activePlayer === mp) activePlayer = null
                    }
                    prepare()
                    start()
                }
            activePlayer = player
            true
        }.getOrDefault(false)

    private suspend fun synthesizeGeminiPcm(
        apiKey: String,
        text: String,
        persona: AudioCoachVoicePersona,
    ): ByteArray? =
        withContext(Dispatchers.IO) {
            runCatching {
                val voiceName =
                    when (persona) {
                        AudioCoachVoicePersona.FEMALE -> "Aoede"
                        AudioCoachVoicePersona.MALE -> "Charon"
                        AudioCoachVoicePersona.GENDER_NEUTRAL -> "Puck"
                        AudioCoachVoicePersona.HUMANOID_ROBOT -> "Fenrir"
                    }
                val endpoint =
                    "https://generativelanguage.googleapis.com/v1beta/models/" +
                        "gemini-2.5-flash-preview-tts:generateContent?key=$apiKey"
                val escapedText = text.replace("\\", "\\\\").replace("\"", "\\\"")
                val body =
                    """
                    {"contents":[{"parts":[{"text":"$escapedText"}]}],
                     "generationConfig":{"responseModalities":["AUDIO"],
                     "speechConfig":{"voiceConfig":{"prebuiltVoiceConfig":{"voiceName":"$voiceName"}}}}}
                    """.trimIndent()
                val conn =
                    (URL(endpoint).openConnection() as HttpURLConnection).apply {
                        requestMethod = "POST"
                        connectTimeout = HTTP_TIMEOUT_MS
                        readTimeout = HTTP_TIMEOUT_MS
                        doOutput = true
                        setRequestProperty("Content-Type", "application/json")
                    }
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                if (conn.responseCode !in HTTP_OK_RANGE) return@runCatching null
                val raw = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val root = json.parseToJsonElement(raw).jsonObject
                val b64 =
                    root["candidates"]
                        ?.jsonArray
                        ?.firstOrNull()
                        ?.jsonObject
                        ?.get("content")
                        ?.jsonObject
                        ?.get("parts")
                        ?.jsonArray
                        ?.firstOrNull()
                        ?.jsonObject
                        ?.get("inlineData")
                        ?.jsonObject
                        ?.get("data")
                        ?.jsonPrimitive
                        ?.content ?: return@runCatching null
                Base64.decode(b64, Base64.DEFAULT)
            }.getOrNull()
        }

    private fun resolveCacheFile(
        text: String,
        persona: AudioCoachVoicePersona,
    ): File {
        val dir = File(context.cacheDir, "coach_tts").apply { mkdirs() }
        val key = "${persona.name}:$text"
        val digest = MessageDigest.getInstance("SHA-256").digest(key.toByteArray(Charsets.UTF_8))
        val hex = digest.take(HASH_PREFIX_BYTES).joinToString("") { "%02x".format(it) }
        return File(dir, "$hex.wav")
    }

    private fun writeWavFile(
        target: File,
        pcm: ByteArray,
        sampleRate: Int,
    ) {
        val byteRate = sampleRate * CHANNELS * (BITS_PER_SAMPLE / BITS_PER_BYTE)
        val header =
            ByteBuffer
                .allocate(WAV_HEADER_BYTES)
                .order(ByteOrder.LITTLE_ENDIAN)
                .apply {
                    put("RIFF".toByteArray(Charsets.US_ASCII))
                    putInt(WAV_RIFF_FIXED_BYTES + pcm.size)
                    put("WAVEfmt ".toByteArray(Charsets.US_ASCII))
                    putInt(WAV_FMT_CHUNK_SIZE)
                    putShort(WAV_PCM_FORMAT)
                    putShort(CHANNELS.toShort())
                    putInt(sampleRate)
                    putInt(byteRate)
                    putShort((CHANNELS * (BITS_PER_SAMPLE / BITS_PER_BYTE)).toShort())
                    putShort(BITS_PER_SAMPLE.toShort())
                    put("data".toByteArray(Charsets.US_ASCII))
                    putInt(pcm.size)
                }.array()
        FileOutputStream(target).use { out ->
            out.write(header)
            out.write(pcm)
        }
    }

    private fun buildSpeechAttributes(): AudioAttributes =
        AudioAttributes
            .Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()

    companion object {
        private const val GEMINI_SAMPLE_RATE_HZ = 24_000
        private const val HTTP_TIMEOUT_MS = 6_000
        private const val HASH_PREFIX_BYTES = 8
        private const val CHANNELS = 1
        private const val BITS_PER_SAMPLE = 16
        private const val BITS_PER_BYTE = 8
        private const val WAV_HEADER_BYTES = 44
        private const val WAV_RIFF_FIXED_BYTES = 36
        private const val WAV_FMT_CHUNK_SIZE = 16
        private const val WAV_PCM_FORMAT: Short = 1
        private val HTTP_OK_RANGE = 200..299
    }
}
