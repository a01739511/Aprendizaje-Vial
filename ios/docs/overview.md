# Vista general

Esta carpeta describe el checkpoint iOS implementado y cómo mantenerlo. Android es la referencia del comportamiento; las decisiones nativas de iOS se documentan en los ADR y no implican que exista un minijuego real.

La app se limita a intro ADO, HOME, INFO, mapa Individual, configuración Multijugador, selección de juegos y gameplay temporal. HOME expone Individual, Multijugador, INFO y música. El mapa ilustrado v4 contiene G2 `ESCUELA` y G9 `Escuela de manejo`, cada uno con cinco niveles independientes y disponible desde el inicio. El selector refleja los dos minijuegos vigentes: Memorama y Carrera de Reacciones. Con ese catálogo, el setup ofrece 1 o 2 rondas; la copa conserva una superficie de placeholder `Gameplay`.

El target declara iOS 15 como mínimo y sólo orientaciones landscape para iPhone y iPad. Progreso, configuración, sesión de copa y estado de audio pertenecen a la composición viva de la app; no se escriben en almacenamiento persistente. Una composición nueva comienza con valores predeterminados.

No hay minijuegos reales, runtime Godot, cuenta, backend, login, tienda, podio ni recap de copa en este checkpoint. El código de vistas legado no equivale a una ruta visible: el mapa de rutas y el test de destinos de producción son la evidencia.

## Guías

- [Arquitectura](architecture.md) y [mapa de pantallas y estado](screen-state-map.md).
- [Contratos de dominio](domain-contracts.md) y [layouts responsive](responsive-layouts.md).
- [Assets](asset-pipeline.md), [audio y movimiento](audio-motion.md), y [límite de Godot](godot-boundary.md).
- [Build y pruebas](build-test.md), [aceptación manual](manual-acceptance.md) y [desviaciones](known-deviations.md).
- [Matriz de trazabilidad](traceability.md).

El catálogo [DocC](<../Aprendizaje Vial/Aprendizaje Vial/AprendizajeVial.docc/AprendizajeVial.md>) describe el símbolo público de transformación del mapa.
