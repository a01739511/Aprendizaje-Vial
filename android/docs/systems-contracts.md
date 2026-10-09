# Catálogo de sistemas y contratos

| Sistema | Dueño | Entrada | Salida/estado | Lifecycle y errores | Evidencia |
| --- | --- | --- | --- | --- | --- |
| Root/lifecycle | `MainActivity` | callbacks Activity/configuración, intent y namespace | composición, runtime, audio y host | enlaza la Activity nueva al host de proceso; preserva gameplay durante recreación; al terminar descarta la sesión y separa la Activity sin duplicar el engine | [MainActivity.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/MainActivity.kt) |
| Estado de ejecución | `AppExecutionState` | creación por `ViewModelProvider` | namespace, progreso individual, copa y audio en memoria | vive durante la ejecución; no usa `SavedStateHandle` ni persistencia | [AppExecutionState.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/core/runtime/AppExecutionState.kt) |
| Estado saveable de Compose | `AppExecutionStateBoundary` | namespace del ViewModel | navegación, ajustes, overlays y estado saveable de pantallas | se restaura en la misma ejecución; claves distintas descartan el Bundle de una ejecución anterior | [AppExecutionState.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/core/runtime/AppExecutionState.kt), [AppScreenHost.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/ui/home/AppScreenHost.kt) |
| Navegación | `DefaultAppNavigator` | `AppDestination` o `AppRoute` | `currentDestination`, `currentRoute`, snapshot | back, replace, pop root; rutas typed validan payload | [AppNavigator.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/core/navigation/AppNavigator.kt), [AppRoute.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/core/navigation/AppRoute.kt) |
| Host de pantallas | `AppScreenHost` | destino, route, catálogos y callbacks | subtree, background, overlay y estado de warmup | conserva `SaveableStateHolder`; cancela warmup del mapa visible | [AppScreenHost.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/ui/home/AppScreenHost.kt) |
| Runtime | `AppRuntime` | scheduler, cache y registradores | recursos compartidos | `close()` idempotente en orden de dependencias | [AppRuntime.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/core/runtime/AppRuntime.kt) |
| Progreso individual | `AppExecutionState` → `IndividualPlaceProgression` | manifest, store, `GameLaunchContext`, `GameResult` | estados por lugar y progreso global | sólo completa resultado individual válido; máximo monotónico; in-memory por ejecución | [AppExecutionState.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/core/runtime/AppExecutionState.kt), [IndividualPlaceProgression.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/core/places/IndividualPlaceProgression.kt) |
| Mapa | `IndividualMapScreen` + map package | ventana, gestures, manifest y assets | shell, capas, viewport y popup | carga asíncrona; publica ready tras tiles completos o fallback explícito del renderer ilustrado; nunca publica tiles parciales | [IndividualMapScreen.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/ui/home/IndividualMapScreen.kt), [IndividualMapConfiguration.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/ui/home/map/IndividualMapConfiguration.kt) |
| Audio | `AppExecutionState` → `AudioSessionController` | destino, lifecycle, toggle | playlist, SFX y posición de reproducción | conserva el controller en una recreación Activity; pausa/reanuda; cierra en `ViewModel.onCleared()` | [AudioSessionController.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/core/audio/AudioSessionController.kt), [AppAudioDestination.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/core/audio/AppAudioDestination.kt), [AppExecutionState.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/core/runtime/AppExecutionState.kt) |
| Intro, movimiento y controles | `FundacionAdoIntroCanvas`, `AnimationProfileProvider`, `interactiveClickable` | viewport, señales del sistema, gestos y acciones | entrada a HOME, timelines y callbacks de control | la intro consume toque antes de liberar HOME; el fondo móvil queda estático sólo en `OFF`; intro y fade conservan su duración por decisión del director | [audio-animation-controls.md](audio-animation-controls.md), [FundacionAdoIntroCanvas.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/ui/intro/FundacionAdoIntroCanvas.kt), [AnimationProfile.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/core/animation/AnimationProfile.kt) |
| Secuencia multijugador | `CupFlowController`/`CupSession` | configuración, orden de juegos y resultados | ronda activa, siguiente lanzamiento o fin de copa | avanza una vez por resultado válido; cancela y rechaza resultados ajenos, duplicados o tardíos; no acumula marcador | [CupFlowController.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/core/cup/CupFlowController.kt), [CupSession.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/core/cup/CupSession.kt) |
| Godot | `GodotGameHostProcess`/`GodotGameHost`/`GodotAndroidEngineBridge` | `START`, `GameLaunchContext`, callbacks `COMPLETED`/`CANCELLED`/`ERROR`, PCK | `GodotLaunchStatus`, `GameResult`, render surface | un engine/bridge/plugin por proceso; reancla host y contenedor tras recreación; pausa y encola resultados; al terminar cancela la sesión una vez y deja el engine idle; filtra callbacks tardíos | [godot-boundary.md](godot-boundary.md), [GodotGameHost.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/core/gameplay/GodotGameHost.kt) |
| Responsive | `appResponsiveMetrics` y políticas locales de mapa, popups, Fundación Info e intro | restricciones actuales de ventana y viewbox 1920 × 1080 del intro | perfil global compacto si `maxWidth < 760.dp` o `maxHeight < 460.dp`; popup de lugar compacto si `maxHeight < 500.dp`; Fundación Info compacta si ancho **o** alto < 760 dp; el título del mapa cambia a `AFTER_BACK` con aspecto ≥ 2; intro conserva 16:9 y centra el excedente | HOME y setup usan el perfil compartido; cada superficie mide su composición con constraints actuales | [responsive.md](responsive.md), [Responsive.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/ui/theme/Responsive.kt), [FundacionAdoPopupGeometry.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/core/info/FundacionAdoPopupGeometry.kt), [FundacionAdoIntroCanvas.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/ui/intro/FundacionAdoIntroCanvas.kt) |

## Progreso individual y resultados

`IndividualPlaceProgression` acepta `COMPLETED` con versión de
contrato vigente, identidad de sesión y juego coincidente, lugar válido,
dificultad soportada y nivel seleccionable. `CANCELLED`, `ERROR`, contexto o
identidad ajenos, lugar bloqueado y nivel omitido no cambian el estado.
`completeLevel` mantiene el máximo monótono; el siguiente nivel y los
desbloqueos se derivan del orden del manifest.

## Secuencia de juegos multijugador

`CupFlowController.start` valida la configuración de 2 a 4 jugadores y un
conteo positivo de rondas mediante `MultiplayerSetupConfiguration`; las
opciones parten de los puntos configurados por defecto (1, 3 y 5) y añaden
conteos intermedios cuando el catálogo tiene menos juegos que el siguiente
punto. `CupSession` conserva la lista de rondas sin `gameId` repetido.
`CupRoundSelector` obtiene una secuencia reproducible por seed y sin repetición
desde un catálogo suficiente.

`CupSession.recordResult` exige la sesión y la ronda activa para aceptar
`COMPLETED`, y valida que los IDs de puntuación pertenezcan al roster. No
acumula puntos. Rechaza resultados duplicados, de otra sesión, de otra ronda o
tardíos. `CANCELLED` solo se acepta si el `gameId` identifica la ronda activa;
callbacks de cancelación de una ronda anterior o posteriores a la última ronda
se rechazan. `ERROR` no cambia la fase de la copa.

`CupFlowController` acepta `GAMEPLAY -> GAMEPLAY` al completar una ronda y
`GAMEPLAY -> COMPLETE` al completar la última. Android lanza inmediatamente
el juego siguiente y vuelve a `MULTIPLAYER_SETUP` al terminar. Este checkpoint
no tiene recapitulación, podio ni cálculo Android del marcador acumulado; las
presentaciones y puntuación completas corresponderán al host Godot futuro.

## Navegación, back y payloads

`DefaultAppNavigator` mantiene `currentRoute` como autoridad tipada sobre el
destino visible. `navigate` añade la ruta anterior al back stack; `back`
consume una entrada; `popToRoot` limpia la historia; `replaceCurrent` cambia la
ruta visible sin añadir otra entrada. Cuando la entrada previa comparte
destino, el reemplazo conserva el payload de la ruta solicitada y elimina la
entrada previa redundante.

`MainActivity` registra `BackHandler` cuando hay destino anidado o un overlay.
Back/Escape cierra primero INFO o LOGIN; dentro de una copa cancela la sesión y
vuelve a HOME; los demás destinos consumen el back stack. En HOME sin overlay
el handler queda desactivado y el sistema puede cerrar la Activity.

La ruta `Gameplay` valida su contexto en construcción. Un resultado debe
coincidir con `sessionId` y `gameId` de la ruta activa antes de avanzar;
resultados tardíos o ajenos se ignoran.

La composición normal de HOME pasa `showSideUtilities = false` a
`AprendizajeVialHome`. Por eso no presenta los botones TIENDA y GUARDAR: STORE
sólo tiene una entrada diagnóstica/de prueba, y LOGIN no tiene un disparador
visible de producción, aunque ambas superficies sigan implementadas.

## Contratos transversales

- Los IDs de juego usan minúsculas y guiones; los IDs de lugar usan `G` seguido
  de dígitos.
- `GameLaunchContext` valida flujo, jugadores, esquinas, equipos, rondas,
  dificultad y `placeId` antes del host.
- `GameResultDelivery` acepta la primera coincidencia de sesión y `gameId`;
  una cancelación cierra la puerta a callbacks posteriores.
- El mapa interactivo obtiene identidad, orden, bounds, juego y niveles del
  manifest; la geometría del mapa se construye aparte.
- `SharedPreferencesIndividualProgressStore` existe como adaptador desconectado
  y no es el store de producción observado.

## Fuente local detallada

[CONTRACTS.md](../app/src/main/java/mx/tec/a01739511/aprendizajevial/core/CONTRACTS.md)
conserva la referencia compacta de navegación, resultados, progreso, audio,
mapa y Godot. Esta página añade el catálogo de dueños y las discrepancias que
el contrato compacto no puede resolver por sí solo.
