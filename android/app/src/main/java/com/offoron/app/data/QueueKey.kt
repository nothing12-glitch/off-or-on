package com.offoron.app.data

/**
 * Queue keys are user-facing outage numbers. Some oblenergo use plain ids
 * ("27"), some fractional sub-queues ("1.2"); additional queues arrive as
 * "uz-1.2"/"cek-1.2" with subqueue "1.2", so subqueue is the canonical key.
 */
object QueueKey {

    private val TOKENS = Regex("\\d+|[^\\d]+")

    fun normalize(raw: String): String? {
        val cleaned = raw.trim().replace(',', '.').trim('.', ' ', '\t').trim()
        // Company prefixes ("uz-1.2", "cek-3") carry no user-facing meaning;
        // the number starting at the first digit is what people recognize.
        val firstDigit = cleaned.indexOfFirst { it.isDigit() }
        return if (firstDigit < 0) null else cleaned.substring(firstDigit)
    }

    val comparator = Comparator<String> { a, b -> compare(a, b) }

    fun compare(a: String, b: String): Int {
        val ta = TOKENS.findAll(a).map { it.value }.toList()
        val tb = TOKENS.findAll(b).map { it.value }.toList()
        for (i in 0 until minOf(ta.size, tb.size)) {
            val x = ta[i]
            val y = tb[i]
            val nx = x.toLongOrNull()
            val ny = y.toLongOrNull()
            val c = if (nx != null && ny != null) nx.compareTo(ny) else x.compareTo(y)
            if (c != 0) return c
        }
        return ta.size.compareTo(tb.size)
    }
}
