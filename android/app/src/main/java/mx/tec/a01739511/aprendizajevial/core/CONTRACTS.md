# Contratos Android de minijuegos

Android conserva la autoridad de navegación y estado. Godot 4.7.2 se integra
únicamente como host lazy de `GAMEPLAY`, con una sola instancia lógica por
proceso y un PCK separado; no inicializa motor en mapa, popup, selector ni
recapitulación.

## Registro y lanzamiento

- `GameDefinition` registra un `gameId` en minúsculas con guiones, los flujos
  `INDIVIDUAL`/`MULTIPLAYER`, los modos `NO_TEAMS`/`TEAMS`, las
  `DifficultyConfiguration` y los conteos válidos de jugadores/rondas.
- `GameLaunchContext` transporta `contractVersion`, `sessionId`, `gameId`,
  `GameFlow`, `MultiplayerMode?`, `level`, `difficulty`, `activePlayers`,
  `currentRound`, `totalRounds` y `seed`. Cada `ActivePlayer` conserva su
  `PlayerCorner` y, solo en `TEAMS`, su `teamId`.
- La definición valida un contexto completo con `supports(context)` o
  `requireSupported(context)` antes de entregarlo al host.

## Resultado y copa

- `GameResult` es terminal y usa `COMPLETED`, `CANCELLED` o `ERROR`. Los
  puntos son opcionales y se indexan por jugador/equipo.
- `GameResultDelivery` acepta un único resultado de la combinación
  `sessionId`/`gameId`. Un duplicado, un resultado de otra sesión o cualquier
  resultado posterior a `cancel()` devuelve `false`.
- `CupSession` conserva rondas sin `gameId` repetido y acumula puntos solo de
  resultados completados de la ronda actual. `cancel()` invalida
  `activeSessionId`, limpia puntos y rechaza resultados tardíos.

## Progreso individual

- `IndividualProgress` solo expone `maxLevelCompleted` por `placeId`;
  `completeLevel` ignora niveles menores o iguales al máximo. La implementación
  inyectada de `IndividualProgressStore` determina la duración de esos datos.
- `IndividualPlaceProgression.globalState` expone un `StateFlow` estable con
  máximos por lugar, niveles completados, siguiente nivel global y porcentaje.
  `acceptResult` solo acepta un `GameResult.COMPLETED` que coincida con la
  sesión, juego, contexto individual y lugar; resultados cancelados, erróneos
  o incompletos no conceden progreso.
- En producción se usa `InMemoryIndividualProgressStore`: el progreso vive
  durante la sesión de la app y vuelve a valores iniciales al iniciar una nueva
  ejecución. `SharedPreferencesIndividualProgressStore` permanece disponible
  como adaptador no conectado, por si se decide incorporar persistencia futura.
  Su namespace sería `individual_progress` y sus claves
  `max_level_completed.<placeId>`.

## Rutas

- `AppDestination` conserva los destinos existentes y añade `GAMEPLAY` y
  `RECAP`.
- `AppRoute.Gameplay(GameLaunchContext)` y `AppRoute.Recap(sessionId, result)`
  son las rutas tipadas. El contexto individual puede transportar `placeId`
  además de su nivel; `AppNavigator.currentRoute` conserva esos payloads y
  `AppNavigationSnapshot` puede restaurarlos.
- `AppScreenHost` mantiene `AppBackgroundLayer` fuera de
  `AppScreenStateProvider`; gameplay y recapitulación solo cambian el subtree
  de destino. La entrada usa el fade-in central de 220 ms, sin fade-out ni
  animación/desmontaje del fondo compartido.

## Recorridos finales y políticas transversales

- Un resultado individual vuelve a `INDIVIDUAL_MAP`; un resultado de copa entra
  siempre a `RECAP`. La ruta tipada y la sesión validan `sessionId`/`gameId`,
  por lo que un duplicado o callback tardío no avanza la navegación.
- `AudioSessionController` centraliza playlist y SFX. La playlist comienza al
  terminar intro/inicio, permanece en destinos normales, se detiene en
  gameplay individual y durante toda la copa (incluidos recap y podio), y
  reanuda al volver a `HOME`. Lifecycle pausa/reanuda conservando posición;
  catálogo vacío significa fallback silencioso controlado.
- `FundacionAdoPopup` es el único popup informativo: usa
  `https://www.fundacionado.org/`, muestra error visible si no hay navegador,
  conserva logo placeholder y calcula márgenes iguales. `RoundedPressable`
  centraliza pulsación/ripple redondeado de `Cerrar`, `ALEATORIO` y `JUGAR`.
- `CupRoundSelector` selecciona rondas reproducibles con semilla, sin repetir
  `gameId`; `CupRecapScreen` es obligatorio y su interacción solo acelera el
  avance automático. `CupStandings` deriva podio de puntos, conserva empates y
  separa identidades de jugadores y equipos; cancelar limpia la sesión y
  vuelve a `HOME`.

## Lugares individuales (PS-02)

- `IndividualPlaceManifest.default()` es la única fuente de identidad y orden
  para `G2`, `G9` y `G11`. Sus rectángulos canónicos son
  `G2=(4808,1224,1888,1888)`, `G9=(1224,3856,1888,2328)` y
  `G11=(6344,3856,2912,2840)`; `G9` se presenta como la laguna urbana.
- Cada `PlaceDefinition` contiene exactamente cinco niveles consecutivos y
  reutiliza su propio `gameId` con configuraciones de dificultad crecientes.
  `G2` está desbloqueado al inicio; `G9` requiere el nivel 5 de `G2` y `G11`
  requiere el nivel 5 de `G9`.
- `IndividualPlaceProgression` deriva la selección únicamente de
  `maxLevelCompleted`: los niveles completados y el siguiente son
  seleccionables, una repetición nunca reduce el máximo y un lugar bloqueado
  o nivel inválido no produce una ruta.
- `IndividualPlacePopup(placeId, ...)` es el único popup de lugar. Recibe el
  `placeId`, muestra nombre, progreso y los cinco niveles, y entrega una ruta
  `AppRoute.Gameplay` individual al elegir un nivel válido. Los slots
  decorativos `L##` no pertenecen al manifest ni abren popup.

## Host Godot (PS-03/PS-10)

- `GodotGameRegistry` contiene únicamente descriptores `gameId`/`res://...tscn`;
  resolverlos no carga escenas. `GodotGameHost` conserva una sola sesión
  activa, libera la escena anterior y entrega `GameResult` a través de
  `GameResultDelivery`.
- `GodotMessage` usa `GODOT_CONTRACT_VERSION=1` y distingue `START`,
  `COMPLETED`, `CANCELLED` y `ERROR`. El host ignora duplicados, sesiones
  ajenas y mensajes posteriores a cancelación.
- `GodotEngineBridge` es el único límite del motor. La implementación Android
  usa `org.godotengine:godot:4.7.2.stable` desde Maven Central y
  `GodotAndroidEngineBridge`; `UnavailableGodotEngineBridge` queda solo como
  costura de prueba, no como fallback de producción.
- `GameplayPlaceholder` compone la superficie Godot detrás de un overlay blanco
  con el texto `Gameplay` y un botón temporal. El callback `onFinish` es el
  punto de sustitución por el host real de cada minijuego; mientras el
  placeholder exista, ambos flujos dirigen temporalmente al podio.
- `GodotGameHost.releaseActiveSession()` es idempotente: una salida libera la
  sesión y la superficie una sola vez, y una recomposición o disposición
  posterior no vuelve a liberar una sesión ya terminada.
- El tracer usa viewport lógico `2560x1600`, expansión horizontal y zona segura
  adaptativa. Solo admite 2D/2.5D ligera: `Node2D`, `CanvasItem`,
  capas/parallax y shaders 2D pequeños; no usa mundo/cámara 3D, físicas 3D,
  audio ni assets pesados.
- El paquete reproducible es
  `android/app/src/main/assets/godot/la-ciudad-paciente.pck` y se genera con
  `games/shared/core/build_godot_pack.ps1` usando
  `Godot_v4.7.2-stable_win64_console.exe`. No contiene `.godot`, no se mezcla
  con `android/app/src/main/assets/individual-map`, y no se agregan assets
  definitivos.
