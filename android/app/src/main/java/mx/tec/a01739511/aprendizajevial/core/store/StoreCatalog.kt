package mx.tec.a01739511.aprendizajevial.core.store

import java.util.Collections

enum class StoreCategory {
    CHARACTERS,
    VEHICLES,
    ACCESSORIES
}

enum class StoreIcon {
    PERSON,
    BUS,
    SHIELD,
    VISIBILITY
}

data class StoreItem(
    val id: String,
    val name: String,
    val description: String,
    val category: StoreCategory,
    val icon: StoreIcon,
    val cost: Int
) {
    init {
        require(id.isNotBlank()) { "Store item id cannot be blank." }
    }
}

class StoreCatalog private constructor(
    items: List<StoreItem>
) {
    val items: List<StoreItem> = Collections.unmodifiableList(items.toList())

    override fun equals(other: Any?): Boolean =
        other is StoreCatalog && items == other.items

    override fun hashCode(): Int = items.hashCode()

    override fun toString(): String = "StoreCatalog(items=$items)"

    companion object {
        fun of(items: List<StoreItem>): StoreCatalog {
            require(items.map { it.id }.toSet().size == items.size) {
                "Store item ids must be unique within a catalog."
            }
            return StoreCatalog(items)
        }

        fun default(): StoreCatalog = of(
            listOf(
                StoreItem(
                    id = "road_patrol",
                    name = "Patrulla vial",
                    description = "Promueve la seguridad en cada camino.",
                    category = StoreCategory.CHARACTERS,
                    icon = StoreIcon.PERSON,
                    cost = 350
                ),
                StoreItem(
                    id = "school_bus",
                    name = "Autobús escolar",
                    description = "Transporte seguro para todos.",
                    category = StoreCategory.VEHICLES,
                    icon = StoreIcon.BUS,
                    cost = 800
                ),
                StoreItem(
                    id = "safety_helmet",
                    name = "Casco seguro",
                    description = "Protección que salva vidas.",
                    category = StoreCategory.ACCESSORIES,
                    icon = StoreIcon.SHIELD,
                    cost = 250
                ),
                StoreItem(
                    id = "reflective_vest",
                    name = "Chaleco reflectante",
                    description = "Visible de día, seguro de noche.",
                    category = StoreCategory.ACCESSORIES,
                    icon = StoreIcon.VISIBILITY,
                    cost = 200
                )
            )
        )
    }
}
