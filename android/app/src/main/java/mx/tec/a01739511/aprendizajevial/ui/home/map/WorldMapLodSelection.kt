package mx.tec.a01739511.aprendizajevial.ui.home.map

import kotlin.math.ceil
import kotlin.math.log
import kotlin.math.pow

/** Selects one adjacent LOD at a time and prevents boundary oscillation. */
class StableMapLodSelector(
    val minimumLod: Int,
    val maximumLod: Int,
    private val hysteresis: Double = 0.1
) {
    init {
        require(maximumLod >= minimumLod) {
            "Maximum LOD must be at least minimum LOD."
        }
        require(hysteresis.isFinite() && hysteresis >= 0.0 && hysteresis < 0.5) {
            "LOD hysteresis must be finite and in [0, 0.5)."
        }
    }

    fun select(contentScale: Double, previousLod: Int? = null): Int {
        require(contentScale.isFinite() && contentScale > 0.0) {
            "Content scale must be finite and positive."
        }
        val idealLod = ceil(log(contentScale, 2.0)).toInt()
            .coerceIn(minimumLod, maximumLod)
        val currentLod = previousLod?.coerceIn(minimumLod, maximumLod)
            ?: return idealLod
        if (idealLod == currentLod) return currentLod

        val direction = if (idealLod > currentLod) 1 else -1
        val nextLod = currentLod + direction
        if (nextLod !in minimumLod..maximumLod) return currentLod

        val boundaryScale = 2.0.pow(minOf(currentLod, nextLod))
        val threshold = if (direction > 0) {
            boundaryScale * (1.0 + hysteresis)
        } else {
            boundaryScale * (1.0 - hysteresis)
        }
        val crossed = if (direction > 0) {
            contentScale >= threshold
        } else {
            contentScale <= threshold
        }
        return if (crossed) nextLod else currentLod
    }
}
