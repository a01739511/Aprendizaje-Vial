package mx.tec.a01739511.aprendizajevial.core.cup

import kotlin.random.Random

/** Deterministic selector for the rounds of one local cup. */
object CupRoundSelector {
    val supportedRoundCounts: Set<Int> = setOf(1, 3, 5)

    fun selectGameIds(
        availableGameIds: List<String>,
        totalRounds: Int,
        seed: Long
    ): List<String> {
        require(totalRounds in supportedRoundCounts) {
            "A cup must contain exactly 1, 3, or 5 rounds."
        }
        require(availableGameIds.isNotEmpty()) {
            "The minigame catalog cannot be empty."
        }
        require(availableGameIds.all { it.isNotBlank() }) {
            "Minigame ids cannot be blank."
        }
        require(availableGameIds.toSet().size == availableGameIds.size) {
            "The minigame catalog cannot contain repeated ids."
        }
        require(availableGameIds.size >= totalRounds) {
            "The minigame catalog must contain at least $totalRounds games."
        }

        return availableGameIds.shuffled(Random(seed)).take(totalRounds)
    }
}
