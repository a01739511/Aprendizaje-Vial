package mx.tec.a01739511.aprendizajevial.core.cup

/** Timing contract for the recap: acceleration shortens, but never skips it. */
object CupRecapTiming {
    const val minimumDurationMillis: Long = 1_200L
    const val normalDurationMillis: Long = 3_200L
    const val acceleratedDurationMillis: Long = 1_400L

    fun targetDurationMillis(accelerated: Boolean): Long =
        if (accelerated) acceleratedDurationMillis else normalDurationMillis

    fun canAdvance(elapsedMillis: Long, accelerated: Boolean): Boolean =
        elapsedMillis >= minimumDurationMillis &&
            elapsedMillis >= targetDurationMillis(accelerated)
}
