package mx.tec.a01739511.aprendizajevial.ui.home.map

data class StaticMapDecoration<Frame : Any, Shadow : Any>(
    val frame: Frame,
    val shadow: Shadow
)

data class StaticMapDecorationPresentation<Frame : Any, Shadow : Any>(
    val decoration: StaticMapDecoration<Frame, Shadow>,
    val transform: StaticMapTransform
)

/** Lazily prepares and retains one static frame-and-shadow decoration. */
class StaticMapDecorationRetainer<Frame : Any, Shadow : Any>(
    private val frame: Frame,
    private val prepareShadow: (Frame) -> Shadow
) {
    private val decoration: StaticMapDecoration<Frame, Shadow> by lazy(
        mode = LazyThreadSafetyMode.SYNCHRONIZED
    ) {
        StaticMapDecoration(
            frame = frame,
            shadow = prepareShadow(frame)
        )
    }

    fun current(): StaticMapDecoration<Frame, Shadow> = decoration

    fun present(
        transform: StaticMapTransform
    ): StaticMapDecorationPresentation<Frame, Shadow> =
        StaticMapDecorationPresentation(
            decoration = decoration,
            transform = transform
        )
}
