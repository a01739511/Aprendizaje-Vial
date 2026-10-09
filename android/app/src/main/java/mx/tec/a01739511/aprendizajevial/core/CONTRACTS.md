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

- Un resultado individual vuelve a `INDIVIDUAL_MAP`; un resultado válido de
  copa inicia la ronda siguiente, y el último vuelve a `MULTIPLAYER_SETUP`.
  La ruta tipada y la sesión validan `sessionId`/`gameId`, por lo que un
  duplicado o callback tardío no avanza la navegación.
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
  `gameId`; `CupFlowController` secuencia los resultados aceptados sin pantallas
  de presentación Android. Cancelar limpia la sesión y vuelve a `HOME`.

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

- `GodotGameRegistry` contiene únicamente descriptores `gameId`/`res://...tscn`;
  resolverlos no carga escenas. `GodotGameHost` conserva una sola sesión
  activa, libera la escena anterior y entrega `GameResult` a través de
  `GameResultDelivery`.
- El registro predeterminado incluye los IDs seleccionables de
  `MiniGameCatalog.default()`, los `gameId` de los lugares individuales y el ID
  diagnóstico `tracer`; todos resuelven hacia la escena temporal.
  `GodotGameRegistryContractTest` impide que una opción o lugar visible quede
  sin destino registrado.
- `GodotMessage` usa `GODOT_CONTRACT_VERSION=1` y distingue `START`,
  `COMPLETED`, `CANCELLED` y `ERROR`. El host ignora duplicados, sesiones
  ajenas y mensajes posteriores a cancelación.

- `GodotGameHost.start` devuelve `CONTRACT_MISMATCH` o `UNKNOWN_GAME` sin
  cargar el bridge; solo un contexto compatible de un registro conocido crea
  una sesión activa.
- `GodotGameHost.receive` exige la versión, `sessionId` y `gameId` activos.
  Entrega una sola vez `COMPLETED`, `CANCELLED` o `ERROR`; callbacks tardíos,
  duplicados o ajenos no consumen la sesión.
- `GodotEngineBridge` es el único límite del motor. La implementación Android
  usa `org.godotengine:godot:4.7.2.stable` desde Maven Central y
  `GodotAndroidEngineBridge`; `UnavailableGodotEngineBridge` queda solo como
  costura de prueba, no como fallback de producción.
- `GameplayPlaceholder` compone la superficie Godot detrás de un overlay blanco
  con el texto `Gameplay` y un botón temporal. El callback `onFinish` es el
  punto de sustitución por el host real de cada minijuego; mientras el
  placeholder exista, el flujo individual vuelve al mapa y el multijugador
  cancela la copa y vuelve a `MULTIPLAYER_SETUP`.
- `GodotGameHost.releaseActiveSession()` es idempotente: una salida libera la
  sesión y la superficie una sola vez, y una recomposición o disposición
  posterior no vuelve a liberar una sesión ya terminada.
- El detalle interno del tracer no es observable desde este árbol Android. La
  evidencia Android se limita al registro lazy, al protocolo versionado, al
  bridge y al placeholder descritos arriba; cualquier afirmación sobre su
  viewport, nodos, física, audio o assets requiere verificar el contenido
  externo del PCK y queda pendiente aquí.
- El paquete consumido por Android es
  `app/src/main/assets/godot/la-ciudad-paciente.pck`, mediante
  `GodotAndroidEngineBridge.MAIN_PACK_PATH`. `:app:assembleDebug` lo incluye
  en el APK en esa ruta; `GodotPckAssetContractTest` confirma que puede abrirse
  desde los assets de la aplicación y que empieza con la cabecera observada
  `GDPC`. La procedencia, frescura y contenido interno del PCK son pendientes
  de un pipeline fuera de este contrato. No se mezcla con
  `app/src/main/assets/individual-map`.
