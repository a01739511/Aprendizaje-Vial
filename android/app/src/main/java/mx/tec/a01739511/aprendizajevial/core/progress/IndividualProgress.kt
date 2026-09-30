package mx.tec.a01739511.aprendizajevial.core.progress

import android.content.Context
import android.content.SharedPreferences
import java.util.Collections

/** Storage boundary for individual progression; the implementation sets its lifetime. */
interface IndividualProgressStore {
    fun readMaxLevels(): Map<String, Int>

    fun writeMaxLevelCompleted(placeId: String, maxLevelCompleted: Int)
}

/** In-memory progress for the current app session. It is discarded with the process. */
class InMemoryIndividualProgressStore : IndividualProgressStore {
    private val lock = Any()
    private val maxLevels = mutableMapOf<String, Int>()

    override fun readMaxLevels(): Map<String, Int> = synchronized(lock) {
        Collections.unmodifiableMap(maxLevels.toMap())
    }

    override fun writeMaxLevelCompleted(placeId: String, maxLevelCompleted: Int) {
        require(placeId.isNotBlank()) { "Place id cannot be blank." }
        require(maxLevelCompleted > 0) { "Completed level must be positive." }
        synchronized(lock) {
            val previous = maxLevels[placeId] ?: 0
            if (maxLevelCompleted > previous) {
                maxLevels[placeId] = maxLevelCompleted
            }
        }
    }
}

/** Optional SharedPreferences adapter retained for a future persistence decision. */
class SharedPreferencesIndividualProgressStore(
    private val preferences: SharedPreferences
) : IndividualProgressStore {
    override fun readMaxLevels(): Map<String, Int> =
        preferences.all
            .asSequence()
            .filter { (key, value) ->
                key.startsWith(KEY_PREFIX) && value is Int && value > 0
            }
            .associate { (key, value) ->
                key.removePrefix(KEY_PREFIX) to (value as Int)
            }

    override fun writeMaxLevelCompleted(placeId: String, maxLevelCompleted: Int) {
        require(placeId.isNotBlank()) { "Place id cannot be blank." }
        require(maxLevelCompleted > 0) { "Completed level must be positive." }
        val previous = readMaxLevels()[placeId] ?: 0
        if (maxLevelCompleted > previous) {
            preferences.edit()
                .putInt(KEY_PREFIX + placeId, maxLevelCompleted)
                .apply()
        }
    }

    companion object {
        private const val PREFERENCES_NAME = "individual_progress"
        private const val KEY_PREFIX = "max_level_completed."

        fun from(context: Context): SharedPreferencesIndividualProgressStore =
            SharedPreferencesIndividualProgressStore(
                context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
            )
    }
}

/** Monotonic public progress model backed only by max level per place. */
class IndividualProgress(
    private val store: IndividualProgressStore
) {
    private val lock = Any()
    private val maxLevels = store.readMaxLevels()
        .filterKeys(String::isNotBlank)
        .filterValues { it > 0 }
        .toMutableMap()

    fun maxLevelCompleted(placeId: String): Int {
        require(placeId.isNotBlank()) { "Place id cannot be blank." }
        return synchronized(lock) { maxLevels[placeId] ?: 0 }
    }

    /** Records completion only when it advances the stored maximum. */
    fun completeLevel(placeId: String, level: Int): Boolean {
        require(placeId.isNotBlank()) { "Place id cannot be blank." }
        require(level > 0) { "Completed level must be positive." }
        synchronized(lock) {
            val previous = maxLevels[placeId] ?: 0
            if (level <= previous) return false

            maxLevels[placeId] = level
            store.writeMaxLevelCompleted(placeId, level)
            return true
        }
    }

    fun snapshot(): Map<String, Int> = synchronized(lock) {
        Collections.unmodifiableMap(maxLevels.toMap())
    }
}
