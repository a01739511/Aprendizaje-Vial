# Inventario histórico de Android `main` para el port iOS

> Esta instantánea describe Android en `cf1a1de` (26 de octubre de 2026); no
> representa el estado actual de `main`. Las referencias vigentes están en la
> [matriz de aceptación](acceptance-matrix.md) y la [trazabilidad](traceability.md).

## Fuente y revisión

- Fuente exacta: `origin/main` en `cf1a1dee8cc3764f76c756071ecf920c346790ee`.
- El worktree de implementación parte de ese commit. El inventario anterior [`aadb0b7`](android-main-inventory-aadb0b7.md) es histórico.
- Los recursos del mapa se compararon desde `android/app/src/main/assets/individual-map/tiles/illustrated/illustrated` y `android/app/src/main/res/drawable-nodpi` de este mismo checkout. `copy_illustrated_map_assets.py --check` confirma cada ruta y byte.
- El paquete Godot del build es `android/app/src/main/assets/godot/la-ciudad-paciente.pck`, SHA-256 `c9805f8e138acc17df5f9617e62178906bc141fb24b71f577d5a4f117a28354d`.
- Suite Godot Framework: `1.4.0-alpha.35`, según `Godot/Framework/addons/vial_minigame_framework/VERSION`.

## Cambios de `main` y su implementación iOS

| Área Android | Cambio de `main` | Adaptación iOS |
|---|---|---|
| HOME existente | Fondo animado y cuartos decorativos; encima, lockup de marca 3:1, dos tarjetas de modo con arte, icono y etiqueta, y fila inferior centrada de INFO/música. Compacto reduce el lockup al 75% y escala radios/cuarto; HOME normal no expone Tienda/Guardar. | `HomeScreen` conserva el orden de capas, la jerarquía de tarjetas y medidas responsivas. `ContentView` aloja el fondo y la transición de intro; los cuartos usan el perfil compacto y las utilidades ocultas no ocupan el layout. |
| Mapa individual existente | Tile renderer por LOD bajo el overlay de lugares y controles. El chrome coloca Back a la izquierda, título centrado independientemente del ancho lateral, indicador acumulado a la derecha y música abajo. El indicador usa anillo más `X/total` (76×38 compacto, 100×46 regular). Gestos transforman el viewport y los marcadores abren el popup asociado. | `IllustratedMapRenderer`, `IllustratedMapLODSelection`, `IndividualMapGestureSurface`, `IndividualMapViewportTransform` y `IndividualMapWorldTransform` separan tiles, LOD, gesto y transformación; `IndividualMapView` monta el chrome, marcadores y popup. `IndividualPlaceProgression.overallProgress` suma el manifest sin mezclar el avance por lugar. Los assets se copian y validan sólo desde este `main`. |
| Popup de lugar existente | Conserva encabezado con cierre, título y progreso, pista de cinco niveles, un botón principal para nivel 1 y dos filas de tarjetas para niveles restantes. Compacto centra el contenido de cada tarjeta y reduce tipografía/padding del distintivo de dificultad. | `IndividualPlacePopupView` separa encabezado, pista, botones de nivel y distintivo; conserva el orden y tamaños compactos, y enlaza los cinco niveles al host individual. Las filas pequeñas usan contenido centrado y etiquetas de dificultad reducidas. |
| Configuración de partida existente | Header compartido con título centrado/Back, música en el borde inferior; tres tarjetas iguales en fila (arte/patrón/icono arriba, título, pregunta, selector abajo). Controles internos: segmentos de jugadores, segmentos Sí/No con puntero, y slider de rondas; CTA ocupa su banda inferior. Radios, borde e iconos escalan en compacto. Las opciones se filtran por capacidades de catálogo. | `MultiplayerSetupView`, `SetupChoiceCard` y sus selectores conservan esa jerarquía, anclas y escala. Los valores visibles y la configuración final se normalizan según jugadores, equipos, minijuegos compatibles y rondas disponibles. |
| Editor de nombres existente | La acción `Nombres` de la tarjeta de jugadores abre diálogo rojo con textura, descripción, campos en dos columnas para el roster activo y acciones inferiores. El ancho depende de tarjetas/viewport; el cuerpo puede desplazarse con teclado. | `PlayerNamesEditorView` reproduce el encabezado, dos columnas, límite/normalización de nombres y botones responsive; el roster confirmado llega a Godot como `display_name`. |
| Selector de minijuegos existente | Header y música comparten el shell. El cuerpo combina ajustes de partida, grilla horizontal adaptable de hasta dos filas y pie de azar/JUGAR. La selección se ordena, muestra distintivos, conserva scroll/fades/barra de avance y sólo permite combinaciones admitidas por el catálogo. | `MiniGameGridLayout`, `MiniGameCard` y `MiniGamesView` mantienen el orden, filtros de roster, pie, estado de scroll, feedback, guía anclada y bloqueo de handoff en tamaños compactos/regulares. |
| Carrete al azar existente | Ordena los carretes en la mejor matriz; limita cuadros a 80% de alto útil para 1–2 rondas y 90% para más rondas. Conserva el carrete durante el handoff y evita doble inicio. | `MiniGameReelLayout` resuelve filas/columnas y tamaño; la vista sostiene los resultados hasta que la transición cubre el cambio a Godot y oculta el chrome compartido durante ese tramo. |
| INFO existente | Popup modal sobre el destino, con backdrop descartable, encabezado morado/logo/cierre, texto introductorio, separador de sección, cuatro rutas en dos filas, botón de enlace externo y mensaje de fallback. Adapta geometría y métricas internas a compacto/regular, desplaza el contenido cuando hace falta y aplica entrada/salida animadas. | `InfoOverlay`, `InfoModalHeader` e `InfoRouteCard` reproducen esa jerarquía; `InfoPopupLayoutPolicy` decide proporciones responsive y `InfoPopupTransitionPolicy` gobierna la entrada/salida. El enlace usa `FundacionAdoInfoLinkAction` y muestra el fallo en el popup. |
| Tienda e inicio de sesión existentes | La tienda ordena header con Back/título/saldo, cuatro filtros, grilla desplazable de dos columnas y tarjetas con ilustración, nombre, descripción, costo y acción. Login conserva header con título/subtítulo/cierre, campos de usuario y contraseña, guardar, recuperar y respuesta local. Son rutas/overlays locales y no acciones visibles en HOME normal. | `StoreView` mantiene saldo/filtro/inventario en `AppComposition`; `StoreItemCard` conserva la estructura de arte, detalle y compra. `LoginOverlay` usa header, campos delineados, scroll y feedback local. Ambas superficies siguen ocultas desde HOME, igual que en la composición Android. |
| Intro, audio y transición Android/Godot | Conserva intro de 1 680 ms; al entrar a Godot, monta el motor detrás de la marca blanca y disuelve esa marca sobre gameplay. La cubierta/fade de audio se coordinan; el botón de música usa transición de 300 ms con curva de volumen coseno. Al volver de gameplay, la música reanuda desde el inicio. | `AdoIntroView`, `GameplayPlatformTransitionPolicy` y `AudioSessionController` reproducen el traspaso, duración/curva de mute y reinicio de pista. |
| Runtime y juegos Godot | El PCK actual contiene Framework `1.4.0-alpha.35`, Memorama con recompensas/audio, Carrera de Reacciones, HUD, cartas de jugador, notificaciones, recap de cada ronda y podio final. Godot controla la secuencia completa de copa y entrega el roster/resultado agregado. | El build integra el runtime Godot iOS y el PCK exacto de `main`. `GodotProtocolBridge.gd` conecta el singleton nativo; Swift valida `passed`, IDs de rondas, puntos y entradas de podio antes de aceptar el resultado. |

### Revisión de interiores por ruta

La comparación cubrió la jerarquía completa de cada pantalla, no sólo la presencia
de controles: capas y anclajes de HOME/mapa, encabezados y pies, agrupación interna
de popup, editor, tarjetas y grillas, controles dentro de las tarjetas de setup,
estados de scroll/azar y los pasos de cubierta durante el cambio a Godot. También
se revisaron sus variantes compacta/regular, alineación, feedback y contenido que
se conserva entre rutas. La guía de aceptación enumera recorridos y tamaños para
revisar en dispositivo; [layouts responsive](responsive-layouts.md) registra sus
medidas locales.

Los hosts iOS usan el contrato START/resultado versión 1. Individual inicia un nivel y retorna `passed`; multijugador envía la secuencia ordenada al host Godot, que coordina las rondas, recap y podio desde el PCK. Al salir del resultado final, el host entrega puntos, IDs completados y podio a Swift. La selección y setup iOS también aplican `min_players`, `max_players` y `team_mode_enabled` del contrato nativo.

## Límites conocidos

- Swift garantiza repetibilidad de la selección aleatoria para la misma seed, pero Kotlin y Swift no prometen el mismo orden entre plataformas.
- No se ejecutaron suites XCTest/XCUITest en esta actualización. La validación de compilación y aceptación en dispositivos se registra en la matriz de aceptación.
- Los estados de tienda/login continúan siendo locales y sin backend, como en Android; sus pantallas no aparecen en HOME.

## Commits funcionales incluidos desde el inventario previo

- `0849403` — Framework compartido `1.4.0-alpha.35`.
- `980316c` — indicador de progreso general del mapa.
- `db3e435` / `5545273` — Memorama final, recompensas y balance de audio.
- `24009a1` / `cf1a1de` — handoff al gameplay y límites adaptables del carrete.
