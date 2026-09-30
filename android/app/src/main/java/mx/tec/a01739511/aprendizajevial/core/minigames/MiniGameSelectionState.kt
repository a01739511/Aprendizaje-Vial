package mx.tec.a01739511.aprendizajevial.core.minigames

/** Pure selection contract used by the minigame picker and JVM tests. */
data class MiniGameSelectionState(
    val selectedIds: List<String>,
    val requiredCount: Int
) {
    val canPlay: Boolean
        get() = requiredCount > 0 && selectedIds.size == requiredCount

    fun toggle(gameId: String, availableIds: Set<String>): MiniGameSelectionState {
        if (gameId !in availableIds || requiredCount <= 0) return this

        val nextSelection = when {
            gameId in selectedIds -> selectedIds - gameId
            selectedIds.size < requiredCount -> selectedIds + gameId
            else -> selectedIds.drop(1) + gameId
        }
        return copy(selectedIds = nextSelection)
    }

    companion object {
        fun from(
            selectedIds: List<String>,
            availableIds: Set<String>,
            requiredCount: Int
        ): MiniGameSelectionState {
            val safeRequiredCount = requiredCount.coerceAtLeast(0)
            val normalizedSelection = selectedIds
                .asSequence()
                .filter { it in availableIds }
                .distinct()
                .take(safeRequiredCount)
                .toList()
            return MiniGameSelectionState(
                selectedIds = normalizedSelection,
                requiredCount = safeRequiredCount
            )
        }
    }
}
