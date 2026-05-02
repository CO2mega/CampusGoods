package com.campusgoods.app.nlp

/**
 * Lightweight Chinese tokenizer using maximum forward matching.
 * Falls back to character n-grams for unknown words.
 * Used for immediate search results before TFLite model is ready.
 */
class JiebaTokenizer(private val dictionary: Set<String>) {

    companion object {
        // Common stop words to filter out
        private val STOP_WORDS = setOf(
            "的", "了", "在", "是", "我", "有", "和", "就", "不", "人", "都", "一", "一个",
            "上", "也", "很", "到", "说", "要", "去", "你", "会", "着", "没有", "看", "好",
            "自己", "这", "那", "里", "来", "他", "她", "它", "们", "个", "中", "大", "为",
            "与", "或", "但", "而", "以", "及", "等", "对", "从", "被", "把", "让", "给",
            "二手", "出售", "转让", "闲置", "便宜", "价格", "联系", "购买"
        )
        private const val MAX_WORD_LEN = 8
    }

    fun tokenize(text: String): List<String> {
        val cleaned = text.replace(Regex("[\\s\\u3001\\u3002\\uff01\\uff1f\\uff1b\\uff1a\\u201c\\u201d\\u2018\\u2019\\uff08\\uff09\\u3010\\u3011\\u300a\\u300b]"), " ")
        val tokens = mutableListOf<String>()
        var i = 0
        while (i < cleaned.length) {
            if (cleaned[i] == ' ') { i++; continue }
            var matched = false
            for (len in minOf(MAX_WORD_LEN, cleaned.length - i) downTo 2) {
                val word = cleaned.substring(i, i + len)
                if (word in dictionary) {
                    tokens.add(word)
                    i += len
                    matched = true
                    break
                }
            }
            if (!matched) {
                // Single character fallback
                val ch = cleaned[i].toString()
                if (ch.isNotBlank()) tokens.add(ch)
                i++
            }
        }
        return tokens.filter { it !in STOP_WORDS && it.length > 1 }
    }

    fun extractKeywords(text: String, topN: Int = 8): List<String> {
        val tokens = tokenize(text)
        val freq = tokens.groupingBy { it }.eachCount()
        return freq.entries.sortedByDescending { it.value }.take(topN).map { it.key }
    }
}
