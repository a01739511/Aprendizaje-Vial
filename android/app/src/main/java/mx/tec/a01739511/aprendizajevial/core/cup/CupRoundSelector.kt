package mx.tec.a01739511.aprendizajevial.core.cup

import kotlin.random.Random

/** Deterministic selector for the rounds of one local cup. */
object CupRoundSelector {
    fun selectGameIds(
        availableGameIds: List<String>,
        totalRounds: Int,
        seed: Long
    ): List<String> {
        require(totalRounds > 0) {
            "A cup must contain at least one round."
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
