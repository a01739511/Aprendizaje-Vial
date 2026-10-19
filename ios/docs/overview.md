# Vista general

La app iOS conserva su shell nativo y delega las actividades de juego a una única instancia persistente de Godot 4.7.2. Android es fuente de referencia para los contratos de gameplay, el contenido Godot y los assets; sus archivos no se modifican durante el build iOS.

La experiencia disponible incluye intro ADO, HOME, INFO, mapa individual con progreso general, setup y selector multijugador adaptables, y los juegos integrados en el PCK Godot de `origin/main`. El mapa ilustrado v5 contiene G2 `ESCUELA` y G9 `Escuela de manejo`, con cinco niveles independientes. El setup acepta 2, 3 o 4 jugadores, equipos, nombres personalizados y la cantidad de rondas disponible para el catálogo.

Swift y Godot intercambian mensajes versión 1 con sesión, juego, roster, configuración y resultado. El host iOS conserva los contratos nativos de progresión y copa; el runtime se mantiene vivo para las reentradas y recibe solicitudes/cancelaciones mediante un mailbox del sandbox de la app.

El target declara iOS 15 como mínimo y sólo orientaciones landscape para iPhone y iPad. Progreso, configuración y nombres pertenecen a la composición viva y no se escriben en almacenamiento persistente. Las vistas locales de tienda e inicio de sesión no se muestran en HOME; tampoco se añade backend ni sincronización.

## Guías

- [Arquitectura](architecture.md) y [mapa de pantallas y estado](screen-state-map.md).
- [Contratos de dominio](domain-contracts.md) y [layouts responsive](responsive-layouts.md).
- [Assets](asset-pipeline.md), [audio y movimiento](audio-motion.md) e [integración Godot](godot-boundary.md).
- [Build y pruebas](build-test.md), [aceptación manual](manual-acceptance.md) y [desviaciones](known-deviations.md).
- [Matriz de trazabilidad](traceability.md).

El catálogo [DocC](<../Aprendizaje Vial/Aprendizaje Vial/AprendizajeVial.docc/AprendizajeVial.md>) describe las APIs públicas de transformación del mapa.
