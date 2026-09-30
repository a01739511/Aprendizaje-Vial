package mx.tec.a01739511.aprendizajevial.core.cache

import java.util.LinkedHashMap

/** Stable identity for a reusable application resource. */
@JvmInline
value class CacheKey private constructor(val value: String) {
    companion object {
        fun of(namespace: String, resourceId: String, variant: String? = null): CacheKey {
            val parts = buildList {
                add(normalizeSegment(namespace, "namespace"))
                add(normalizeSegment(resourceId, "resourceId"))
                variant?.let { add(normalizeSegment(it, "variant")) }
            }
            return CacheKey(parts.joinToString(SEGMENT_SEPARATOR))
        }

        private fun normalizeSegment(value: String, name: String): String {
            val normalized = value.trim()
            require(normalized.isNotEmpty()) { "$name cannot be blank." }
            require(SEGMENT_SEPARATOR !in normalized) {
                "$name cannot contain '$SEGMENT_SEPARATOR'."
            }
            return normalized
        }

        private const val SEGMENT_SEPARATOR = ":"
    }
}

/** The resource displaced when a bounded cache reaches its capacity. */
data class CacheEntry<out V : Any>(
    val key: CacheKey,
    val value: V
)

/** Observable result of writing one resource to a cache. */
data class CacheWrite<out V : Any>(
    val previousValue: V?,
    val evictedEntry: CacheEntry<V>?
)

/** Small, thread-safe cache contract shared by all resource types. */
interface ResourceCache<V : Any> {
    val capacity: Int
    val size: Int

    fun get(key: CacheKey): V?

    fun put(key: CacheKey, value: V): CacheWrite<V>

    fun remove(key: CacheKey): V?

    fun clear()
}

/**
 * Bounded least-recently-used cache.
 *
 * Reading or replacing an entry makes it the most recently used entry. When a
 * new entry exceeds [capacity], the least recently used entry is removed.
 */
class LruResourceCache<V : Any>(
    override val capacity: Int
) : ResourceCache<V> {
    init {
        require(capacity > 0) { "Cache capacity must be greater than zero." }
    }

    private val lock = Any()
    private val entries = LinkedHashMap<CacheKey, V>(capacity, LOAD_FACTOR, true)

    override val size: Int
        get() = synchronized(lock) { entries.size }

    override fun get(key: CacheKey): V? = synchronized(lock) {
        entries[key]
    }

    override fun put(key: CacheKey, value: V): CacheWrite<V> = synchronized(lock) {
        val previousValue = entries.put(key, value)
        val evictedEntry = if (entries.size > capacity) {
            val iterator = entries.entries.iterator()
            val leastRecentlyUsed = iterator.next()
            iterator.remove()
            CacheEntry(leastRecentlyUsed.key, leastRecentlyUsed.value)
        } else {
            null
        }
        CacheWrite(previousValue, evictedEntry)
    }

    override fun remove(key: CacheKey): V? = synchronized(lock) {
        entries.remove(key)
    }

    override fun clear() = synchronized(lock) {
        entries.clear()
    }

    private companion object {
        const val LOAD_FACTOR = 0.75f
    }
}
