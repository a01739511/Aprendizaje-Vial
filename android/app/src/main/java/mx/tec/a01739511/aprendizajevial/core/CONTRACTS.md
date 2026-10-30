# Contratos Android de minijuegos

Android conserva la autoridad de navegación y estado. Godot 4.7.2 se integra
únicamente como host lazy de `GAMEPLAY`, con una sola instancia lógica por
proceso y un PCK separado; no inicializa motor en mapa, popup ni selector.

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
- `CupRoundSelector` usa el seed para seleccionar un orden reproducible de
  `gameId` distintos; exige rondas positivas y un catálogo suficiente. El
  selector de configuración conserva 1, 3 y 5 como puntos por defecto y
  completa los conteos intermedios si el catálogo disponible queda por debajo
  del siguiente punto.
- `CupSession` conserva rondas sin `gameId` repetido y valida los targets de
  puntuación de `COMPLETED` en la ronda activa. No acumula marcador. Rechaza
  resultados duplicados, de otra sesión, de otra ronda o tardíos.
- `CANCELLED` solo cancela si coincide con la sesión y el `gameId` de la ronda
  activa. La cancelación limpia progreso de ronda y rechaza callbacks posteriores; una
  cancelación vieja o posterior a la última ronda no cambia la copa.
- `CupFlowController` avanza de inmediato al siguiente juego; al terminar la
  última ronda vuelve a `MULTIPLAYER_SETUP`. Este checkpoint no acumula marcador
  ni contiene pantallas Android de recapitulación o podio.

## Progreso individual

- `IndividualProgress` solo expone `maxLevelCompleted` por `placeId`;
  `completeLevel` ignora niveles menores o iguales al máximo. Cada lugar
  conserva su secuencia 1–5 de forma independiente; completar un lugar no
  desbloquea ni modifica el progreso de otro. La implementación inyectada de
  `IndividualProgressStore` determina la duración de esos datos.
- `IndividualPlaceProgression` habilita desde el inicio todos los lugares del
  manifest. Dentro de cada lugar solo permite los niveles completados y el
  siguiente. `acceptResult` solo acepta un `GameResult.COMPLETED` que coincida
  con sesión, juego, contexto individual y lugar; resultados cancelados,
  erróneos o incompletos no conceden progreso.
- En producción `AppExecutionState` crea `InMemoryIndividualProgressStore` y
  conserva `IndividualPlaceProgression` durante la ejecución, incluidas las
  recreaciones de Activity por configuración. Un ViewModel nuevo empieza sin
  progreso. `SharedPreferencesIndividualProgressStore` permanece disponible
  como adaptador no conectado, por si se decide incorporar persistencia futura.
  Su namespace sería `individual_progress` y sus claves
  `max_level_completed.<placeId>`.

## Validación del resultado individual

- `IndividualPlaceProgression.acceptResult` exige
  `contractVersion == CONTRACT_VERSION`, `GameFlow.INDIVIDUAL`, estado
  `COMPLETED` y `sessionId`, `gameId`, `placeId`, nivel y dificultad válidos.
- Un resultado `CANCELLED`, `ERROR`, duplicado, tardío, de sesión o juego
  ajenos, de lugar desconocido o de nivel omitido devuelve `false` y no cambia
  el máximo de ese lugar.
- El progreso por lugar es monótono. Sólo el siguiente nivel del mismo lugar
  queda seleccionable; el progreso no se suma entre construcciones.

## Alcance de ejecución y recreación

- `AppExecutionState` es un `ViewModel` asociado a `MainActivity`. Su namespace,
  progreso individual, estado de copa y controlador de audio sobreviven a una
  recreación de Activity por configuración. `onCleared()` cierra el audio.
- El ViewModel no usa `SavedStateHandle` ni almacenamiento externo. Una nueva
  ejecución crea un namespace aleatorio nuevo, estado inicial de progreso y
  copa vacía.
- `AppExecutionStateBoundary` usa el namespace como clave del subárbol Compose
  que contiene `rememberSaveable` y `rememberSaveableStateHolder`. El mismo
  namespace restaura ruta, back stack, ajustes y estado de pantallas durante
  una recreación normal de Activity; un namespace nuevo evita restaurar el
  Bundle de otra ejecución.
- No se conecta DataStore, SharedPreferences, base de datos ni backend.

## Rutas

- `AppDestination` conserva HOME, mapa, setup multijugador, minijuegos, tienda y
  añade `GAMEPLAY`.
- `AppRoute.Gameplay(GameLaunchContext)` es la ruta tipada. El contexto individual puede transportar placeId
  además de su nivel; AppNavigator.currentRoute conserva esos payloads y
  AppNavigationSnapshot puede restaurarlos.
- DefaultAppNavigator.replaceCurrent no agrega una entrada al back stack y
  conserva el payload de la ruta solicitada aunque la entrada previa comparta
  el mismo destino.
- MainActivity usa Back/Escape para cerrar primero INFO o LOGIN, cancelar una
  copa activa y, en los demás destinos, consumir el back stack. En HOME sin
  overlay el handler no intercepta el back del sistema.
- En la composición normal, `AppScreenHost` pasa `showSideUtilities = false` a
  `AprendizajeVialHome`; TIENDA y GUARDAR quedan ocultos. STORE conserva una
  entrada diagnóstica/de prueba y LOGIN no tiene disparador visible de
  producción, aunque ambos destinos/superficies estén implementados.
- `AppScreenHost` mantiene `AppBackgroundLayer` fuera de
  `AppScreenStateProvider`; gameplay solo cambia el subtree
  de destino. La entrada usa el fade-in central de 220 ms, sin fade-out ni
  animación/desmontaje del fondo compartido.

## Recorridos finales y políticas transversales

- Un resultado individual aprobado vuelve a `INDIVIDUAL_MAP`; un resultado
  reprobado no abre progreso. El selector fija el orden de copa y Android lo
  envía completo una sola vez a Godot. El ActivityHost de Godot ejecuta las
  rondas y devuelve marcador y podio finales; Android valida el orden y vuelve
  a `MULTIPLAYER_SETUP` al terminar. La ruta tipada y la sesión validan
  `sessionId`/`gameId`, por lo que un duplicado o callback tardío no avanza
  la navegación.
- `AppExecutionState` posee `AudioSessionController`, que centraliza playlist
  y SFX. La playlist comienza al
  terminar intro/inicio, permanece en destinos normales, se detiene en
  gameplay individual y multijugador, y
  reanuda al volver a `HOME`. Lifecycle pausa/reanuda conservando posición;
  catálogo vacío significa fallback silencioso controlado.
- `FundacionAdoPopup` es el único popup informativo: usa
  `https://www.fundacionado.org/`, muestra error visible si no hay navegador,
  conserva logo placeholder y calcula márgenes iguales. `RoundedPressable`
  centraliza pulsación/ripple redondeado de `Cerrar`, `ALEATORIO` y `JUGAR`.
- `CupRoundSelector` selecciona rondas reproducibles con semilla, sin repetir
  `gameId`; `CupFlowController` entrega la lista elegida una sola vez y
  acepta un resultado final de Godot. Marcador intermedio, recapitulaciones y
  podio pertenecen al ActivityHost. Cancelar limpia la sesión y vuelve a
  `HOME`.

## Lugares individuales (PS-02)

- `IndividualPlaceManifest.default()` es la única fuente de identidad y orden
  para los dos lugares interactivos: `G2` y `G9`. Sus bounds canónicos son
  `G2=(2413,8285,512,512)` y `G9=(9388,2412,512,512)`. El lugar 1 conserva
  `G2`, el nombre `ESCUELA` y su progreso, ahora en la parcela `G9`; el lugar 2
  conserva `G9` y `Escuela de manejo`, ahora en la parcela `G2`.
- Cada `PlaceDefinition` contiene exactamente cinco niveles consecutivos y
  reutiliza su propio `gameId` con configuraciones de dificultad crecientes.
  Ambos lugares están disponibles desde el inicio y conservan el progreso
  por separado.
- `IndividualPlaceProgression` deriva la selección de `maxLevelCompleted` para
  el mismo lugar: los niveles completados y el siguiente son seleccionables;
  una repetición nunca reduce el máximo y un nivel omitido no produce ruta.
- `IndividualPlacePopup(placeId, ...)` es el único popup de lugar. Recibe el
  `placeId`, muestra nombre, progreso y los cinco niveles, y entrega una ruta
  `AppRoute.Gameplay` individual al elegir un nivel válido. Los slots
  decorativos `L##` no pertenecen al manifest ni abren popup.
- El arte del popup sigue la identidad estable del lugar y no sus bounds:
  `G2` conserva la fachada de la escuela y `G9` muestra la pista urbana de
  práctica de manejo.

## Host Godot (PS-03/PS-10)

- `GodotGameRegistry` contiene descriptores `gameId`/`res://...tscn` y las
  capacidades declaradas por paquete; resolverlos no carga escenas.
  `GodotGameHost` conserva una sola sesión
  activa, libera la escena anterior y entrega `GameResult` a través de
  `GameResultDelivery`.
- Android carga `assets/godot/minigames/catalog.json` para construir el catálogo
  seleccionable y las rutas reales de cada escena. Los `gameId` de lugares
  individuales y el ID diagnóstico `tracer` conservan registros provisionales
  cuando no tienen paquete propio.
- `GodotMessage` usa `GODOT_CONTRACT_VERSION=1` y distingue `START`,
  `COMPLETED`, `CANCELLED` y `ERROR`. El host ignora duplicados, sesiones
  ajenas y mensajes posteriores a cancelación.

- `GodotGameHost.start` devuelve `CONTRACT_MISMATCH`, `UNKNOWN_GAME` o
  `UNSUPPORTED_CONFIGURATION` sin cargar el bridge; solo un contexto compatible
  de un registro conocido crea una sesión activa.
- `GodotGameHost.receive` exige la versión, `sessionId` y `gameId` activos.
  Entrega una sola vez `COMPLETED`, `CANCELLED` o `ERROR`; callbacks tardíos,
  duplicados o ajenos no consumen la sesión.
- `GodotEngineBridge` es el único límite del motor. La implementación Android
  usa `org.godotengine:godot:4.7.2.stable` desde Maven Central y
  `GodotAndroidEngineBridge`; `UnavailableGodotEngineBridge` queda solo como
  costura de prueba, no como fallback de producción.
- `GodotGameplaySurface` muestra la superficie de render sin un overlay nativo.
  El GameHost de la PCK adapta el protocolo Android al ActivityHost compartido;
  el botón de casa del marco cancela una sesión activa o cierra un resultado
  terminal tras mostrarlo.
- `GodotGameHost.releaseActiveSession()` es idempotente: una salida libera la
  sesión y la superficie una sola vez, y una recomposición o disposición
  posterior no vuelve a liberar una sesión ya terminada.
- Memorama carga su escena real desde el catálogo compartido. La Ciudad
  Paciente (`puntos-calma`) y Cruza La Calle (`cruza-calle`, lugar G2 ESCUELA)
  cargan sus escenas individuales reales; Carrera de Reacciones conserva el
  Tracer provisional. `import_godot_minigame.ps1` actualiza el catálogo
  canónico, la copia en el PCK y el asset leído por Android; no exige cambios de
  Kotlin ni del GameHost para cada paquete nuevo. El PCK usa Framework
  1.4.0-alpha.35 y la exportación valida la cabecera GDPC antes de actualizar el
  asset Android.
- El paquete consumido por Android es
  `app/src/main/assets/godot/la-ciudad-paciente.pck`, mediante
  `GodotAndroidEngineBridge.MAIN_PACK_PATH`. `:app:assembleDebug` lo incluye
  en el APK en esa ruta; `GodotPckAssetContractTest` confirma que puede abrirse
  desde los assets de la aplicación y que empieza con la cabecera observada
  `GDPC`. La procedencia, frescura y contenido interno del PCK son pendientes
  de un pipeline fuera de este contrato. No se mezcla con
  `app/src/main/assets/individual-map`.
