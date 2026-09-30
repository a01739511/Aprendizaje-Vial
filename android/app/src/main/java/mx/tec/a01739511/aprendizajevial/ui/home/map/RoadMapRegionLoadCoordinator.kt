package mx.tec.a01739511.aprendizajevial.ui.home.map

/** Owns the visible region set and cancels work that no longer serves it. */
interface RoadMapRegionLoadCoordinator : AutoCloseable {
    fun updateViewport(regionIds: Collection<MapRegionId>)

    override fun close()
}
