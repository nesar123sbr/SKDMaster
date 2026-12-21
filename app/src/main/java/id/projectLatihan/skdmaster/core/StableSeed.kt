package id.projectLatihan.skdmaster.core

import kotlin.random.Random

object StableSeed {
    private const val FNV_OFFSET_BASIS: Long = -3750763034362895579L // 0xcbf29ce484222325UL
    private const val FNV_PRIME: Long = 1099511628211L // 0x100000001b3UL

    fun fnv1a64(input: String): Long {
        var hash = FNV_OFFSET_BASIS
        val bytes = input.encodeToByteArray()
        for (byte in bytes) {
            hash = hash xor (byte.toLong() and 0xffL)
            hash *= FNV_PRIME
        }
        return hash
    }

    fun questionSeed(questionId: String, attemptId: String, position: Int): Long {
        return fnv1a64("$questionId|$attemptId|$position")
    }
}

interface RandomProvider {
    fun create(seed: Long): Random
    fun nextSessionSeed(nowEpochMs: Long, salt: String = ""): Long
}

class SeededRandomProvider : RandomProvider {
    private var counter: Long = 0L

    override fun create(seed: Long): Random = Random(seed)

    @Synchronized
    override fun nextSessionSeed(nowEpochMs: Long, salt: String): Long {
        counter += 1L
        return StableSeed.fnv1a64("session|$nowEpochMs|$counter|$salt")
    }
}
