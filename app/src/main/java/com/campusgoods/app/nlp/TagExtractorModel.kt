package com.campusgoods.app.nlp

import android.content.Context
import android.os.Build
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File

class TagExtractorModel(private val context: Context) {

    private var engine: Engine? = null
    private var isLoaded = false
    private var loadAttempted = false

    companion object {
        private const val MODEL_ASSET = "Qwen3-0.6B.litertlm"
        private const val MAX_TAGS = 8

        private fun isEmulator(): Boolean {
            return Build.FINGERPRINT.startsWith("generic")
                    || Build.FINGERPRINT.startsWith("unknown")
                    || Build.MODEL.contains("google_sdk")
                    || Build.MODEL.contains("Emulator")
                    || Build.MODEL.contains("Android SDK built for x86")
                    || Build.MANUFACTURER.contains("Genymotion")
                    || Build.BRAND.startsWith("generic") && Build.DEVICE.startsWith("generic")
                    || "google_sdk" == Build.PRODUCT
                    || Build.HARDWARE.contains("goldfish")
                    || Build.HARDWARE.contains("ranchu")
        }
    }

    suspend fun load() = withContext(Dispatchers.IO) {
        if (isLoaded || loadAttempted) return@withContext
        loadAttempted = true
        if (isEmulator()) {
            isLoaded = false
            return@withContext
        }
        try {
            val modelFile = copyAssetToCache(MODEL_ASSET)
            val config = EngineConfig(
                modelPath = modelFile.absolutePath,
                backend = Backend.CPU(),
                cacheDir = context.cacheDir.path
            )
            engine = Engine(config).also { it.initialize() }
            isLoaded = true
        } catch (e: Exception) {
            isLoaded = false
        } catch (e: Error) {
            isLoaded = false
        }
    }

    fun isAvailable(): Boolean = isLoaded && engine != null

    suspend fun extractTags(text: String): List<String> = withContext(Dispatchers.Default) {
        val e = engine ?: return@withContext emptyList()
        try {
            val prompt = buildPrompt(text)
            val response = StringBuilder()
            e.createConversation().use { conversation ->
                conversation.sendMessageAsync(prompt)
                    .catch { /* ignore */ }
                    .collect { response.append(it.toString()) }
            }
            parseTagsFromResponse(response.toString())
        } catch (ex: Exception) {
            emptyList()
        }
    }

    private fun buildPrompt(text: String) =
        "/no_think\n你是商品标签提取助手。从以下商品描述提取最多8个关键标签。\n请严格按JSON格式输出：{\"tags\":[\"标签1\",\"标签2\"]}\n不要输出任何解释，只输出JSON。\n商品描述：$text"

    private fun parseTagsFromResponse(response: String): List<String> {
        return try {
            val cleaned = response
                .replace(Regex("<think>[\\s\\S]*?</think>"), "")
                .trim()
            val jsonStr = Regex("\\{[^}]*\"tags\"\\s*:\\s*\\[[^]]*][^}]*}")
                .find(cleaned)?.value ?: return fallbackParse(cleaned)
            val tags = Json.parseToJsonElement(jsonStr)
                .jsonObject["tags"]?.jsonArray
                ?.map { it.jsonPrimitive.content.trim() }
                ?: return fallbackParse(cleaned)
            tags.filter { it.isNotBlank() && it.length in 2..10 }
                .distinct()
                .take(MAX_TAGS)
        } catch (e: Exception) {
            fallbackParse(response)
        }
    }

    private fun fallbackParse(text: String): List<String> {
        return text
            .replace(Regex("<think>[\\s\\S]*?</think>"), "")
            .replace(Regex("[\\[\\]{}\"']"), "")
            .split(Regex("[,，、\\s]+"))
            .map { it.trim() }
            .filter { it.isNotBlank() && it.length in 2..10 }
            .distinct()
            .take(MAX_TAGS)
    }

    private fun copyAssetToCache(assetName: String): File {
        val file = File(context.cacheDir, assetName)
        if (!file.exists()) {
            context.assets.open(assetName).use { input ->
                file.outputStream().use { input.copyTo(it) }
            }
        }
        return file
    }

    fun close() {
        engine?.close()
        engine = null
        isLoaded = false
    }
}
