package com.campusgoods.app.nlp

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Unified NLP service.
 * - Immediate: Jieba tokenizer (always available)
 * - Background: TFLite model (loads async, used when ready)
 */
class NlpService(context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val tokenizer: JiebaTokenizer
    private val model = TagExtractorModel(context)

    init {
        tokenizer = JiebaTokenizer(loadDictionary(context))
        scope.launch { model.load() }
    }

    /** Fast tokenization using Jieba — always returns immediately */
    fun tokenizeFast(text: String): List<String> = tokenizer.extractKeywords(text)

    /**
     * Full tag extraction pipeline:
     * 1. Returns Jieba results immediately via [onFastResult]
     * 2. If model is ready, returns refined tags via [onModelResult]
     */
    fun extractTagsProgressive(
        text: String,
        onFastResult: (List<String>) -> Unit,
        onModelResult: (List<String>) -> Unit
    ) {
        val fastTags = tokenizer.extractKeywords(text)
        onFastResult(fastTags)

        scope.launch {
            if (model.isAvailable()) {
                val modelTags = model.extractTags(text)
                val merged = (modelTags + fastTags).distinct().take(10)
                withContext(Dispatchers.Main) { onModelResult(merged) }
            }
        }
    }

    /** Suspend version for use in coroutines (e.g., item upload) */
    suspend fun extractTags(text: String): List<String> {
        return if (model.isAvailable()) {
            val modelTags = model.extractTags(text)
            val fastTags = tokenizer.extractKeywords(text)
            (modelTags + fastTags).distinct().take(10)
        } else {
            tokenizer.extractKeywords(text)
        }
    }

    private fun loadDictionary(context: Context): Set<String> {
        return try {
            context.assets.open("dict.txt").bufferedReader()
                .readLines().map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        } catch (e: Exception) {
            emptySet()
        }
    }
}
