package mx.tec.a01739511.aprendizajevial.ui.home.map

/** Reconstructs a renderable map from loaded regional pieces. */
class RoadMapRegionAssembler(
    private val columns: Int,
    private val rows: Int,
    private val routes: List<RoadRoute> = emptyList()
) {
    private val tileComposer = RoadMapTileComposer(columns, rows, routes)

    init {
        require(columns > 0) { "The assembled map must have at least one column." }
        require(rows > 0) { "The assembled map must have at least one row." }
    }

    fun assemble(regions: Collection<RoadMapRegion>): RoadMap =
        tileComposer.compose(
            regions.map { region ->
                RoadMapTile(
                    coreBounds = region.coreBounds,
                    columns = region.columns,
                    rows = region.rows,
                    pieces = region.pieces
                )
            }
        )
}
