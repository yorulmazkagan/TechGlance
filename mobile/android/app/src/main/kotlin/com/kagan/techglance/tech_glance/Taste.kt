package com.kagan.techglance.tech_glance

import kotlin.math.tanh

/**
 * 👍/👎 oylarından öğrenen küçük sıralama modeli. Tamamen telefonda çalışır.
 * Her etiket, kategori ve kaynak için -1..+1 arası bir ağırlık çıkar; az oyda etki küçük kalır.
 */
object Taste {
    const val MAX_BONUS = 30.0
    const val DISLIKED = -100.0

    class Vote(val value: Int, val features: List<String>)

    fun features(tags: List<String>, category: String, source: String): List<String> =
        tags.map { "t:" + it.trim().lowercase() } + "c:$category" + "s:$source"

    fun weights(votes: Collection<Vote>): Map<String, Double> {
        val sum = HashMap<String, Int>()
        val count = HashMap<String, Int>()
        for (vote in votes) for (f in vote.features.distinct()) {
            sum[f] = (sum[f] ?: 0) + vote.value
            count[f] = (count[f] ?: 0) + 1
        }
        return sum.mapValues { (f, s) -> s.toDouble() / (count.getValue(f) + 2) }
    }

    fun bonus(features: List<String>, weights: Map<String, Double>): Double {
        val total = features.distinct().sumOf { f ->
            val importance = if (f.startsWith("t:")) 1.0 else if (f.startsWith("c:")) 0.5 else 0.4
            importance * (weights[f] ?: 0.0)
        }
        return MAX_BONUS * tanh(total)
    }
}
