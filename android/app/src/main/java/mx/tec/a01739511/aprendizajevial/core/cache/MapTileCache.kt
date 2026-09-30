package mx.tec.a01739511.aprendizajevial.core.cache

import java.util.LinkedHashMap

/** A cache contract that bounds map resources by their measured byte cost. */
interface MapTileCache<V : Any> : ResourceCache<V> {
    val maxBytes: Long
    val currentBytes: Long

    /** Evicts complete least-recently-used entries until the target is met. */
    fun trimToBytes(targetBytes: Long)
}

/** LRU resource cache compatible with existing map repository cache seams. */
class LruMapTileCache<V : Any>(
    override val maxBytes: Long,
    private val byteCost: (V) -> Long
) : MapTileCache<V> {
    init {
        require(maxBytes > 0) { "The map tile byte budget must be greater than zero." }
    }

    /** Count remains unbounded; [maxBytes] is the authoritative capacity. */
    override val capacity: Int = Int.MAX_VALUE

    private data class Entry<V : Any>(
        val value: V,
        val bytes: Long
    )

    private val lock = Any()
    private val entries = LinkedHashMap<CacheKey, Entry<V>>(0, LOAD_FACTOR, true)
    private var bytes = 0L

    override val size: Int
        get() = synchronized(lock) { entries.size }

    override val currentBytes: Long
        get() = synchronized(lock) { bytes }

    override fun get(key: CacheKey): V? = synchronized(lock) {
        entries[key]?.value
    }

    override fun put(key: CacheKey, value: V): CacheWrite<V> = synchronized(lock) {
        val cost = checkedByteCost(value)
        val existing = entries[key]
        if (cost > maxBytes) {
            return@synchronized CacheWrite(
                previousValue = existing?.value,
                evictedEntry = null
            )
        }

        val previous = entries.remove(key)
        if (previous != null) bytes -= previous.bytes

        val firstEvicted = evictUntilWithin(maxBytes - cost)

        entries[key] = Entry(value = value, bytes = cost)
        bytes += cost
        CacheWrite(
            previousValue = previous?.value,
            evictedEntry = firstEvicted
        )
    }

    override fun remove(key: CacheKey): V? = synchronized(lock) {
        entries.remove(key)?.also { bytes -= it.bytes }?.value
    }

    override fun clear() = synchronized(lock) {
        entries.clear()
        bytes = 0L
    }

    override fun trimToBytes(targetBytes: Long) = synchronized(lock) {
        require(targetBytes >= 0) { "The target byte budget cannot be negative." }
        val boundedTarget = minOf(targetBytes, maxBytes)
        evictUntilWithin(boundedTarget)
        Unit
    }

    private fun evictUntilWithin(targetBytes: Long): CacheEntry<V>? {
        var firstEvicted: CacheEntry<V>? = null
        while (bytes > targetBytes) {
            val iterator = entries.entries.iterator()
            val eldest = iterator.next()
            iterator.remove()
            bytes -= eldest.value.bytes
            if (firstEvicted == null) {
                firstEvicted = CacheEntry(eldest.key, eldest.value.value)
            }
        }
        return firstEvicted
    }

    private fun checkedByteCost(value: V): Long = byteCost(value).also { cost ->
        require(cost > 0) { "A map tile byte cost must be greater than zero." }
    }

    private companion object {
        const val LOAD_FACTOR = 0.75f
    }
}
