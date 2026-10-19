# Contratos de dominio

## Lugares y progreso individual

El manifest actualizado contiene G2 `ESCUELA` (`cruza-calle`, bounds 2413,8285,512,512) y G9 `Escuela de manejo` (`puntos-calma`, bounds 9388,2412,512,512). G11 se retiró. Cada lugar tiene los niveles `nivel-1` a `nivel-5`; ambos lugares están disponibles desde el inicio y su progreso avanza de forma independiente. En cada lugar sólo los niveles completados y el siguiente son seleccionables. G2 muestra `escuela_frontal.png` y G9 muestra `escuela_manejo_pista.webp`.

Una selección produce contexto individual versión 1 con sesión, lugar, juego, nivel y dificultad. El progreso sólo acepta `COMPLETED` del contexto activo, con identidad y contrato coincidentes y sin error. Cancelación, error, duplicado, sesión ajena, lanzamiento anterior o contexto mal formado no acreditan nivel. El progreso conserva el máximo completado y se mantiene únicamente en memoria.

## Multijugador y selección

Valores permitidos: 2, 3 o 4 jugadores; `NO_TEAMS` o `TEAMS`; 1 o 2 rondas con el catálogo actual. Las rondas 3 y 5 permanecen como hitos configurables cuando haya suficientes minijuegos. El orden fijo de asientos es P1 abajo-derecha, P2 arriba-izquierda, P3 arriba-derecha y P4 abajo-izquierda. En equipos, P1/P3 están a la derecha y P2/P4 a la izquierda.

El catálogo Android actual contiene `memorama` (Memorama) y `carrera-reacciones` (Carrera de Reacciones, con arte temporal de Frena a tiempo). La selección elimina IDs desconocidos y duplicados, conserva el orden recibido, limita la cantidad y permite jugar sólo con el número de rondas exacto. El selector de azar iOS es reproducible para igual entrada y semilla; las pruebas actuales no fijan una secuencia compartida Kotlin/Swift.

El setup permite editar nombres personalizados de hasta 18 caracteres. Las entradas vacías vuelven a `Jugador N`; los nombres se recortan al número de asientos activo y se envían como `display_name` en el roster Godot.

## Protocolo de copa

`CupGameLaunchContext` es versión 1; contiene sesión, juego, flujo multijugador, modo, roster ordenado con nombres, ronda/total, dificultad y semilla. El host envía la secuencia seleccionada al host del PCK Godot; el motor presenta gameplay, recap de cada ronda y podio final. Swift valida el resultado terminal, incluidos puntos, IDs completados y filas del podio, antes de cerrar la ruta. Resultado duplicado, ajeno, anterior/futuro, estado ERROR, puntos negativos o destinatario fuera del roster se rechazan. CANCELLED de la sesión activa cancela la copa e invalida callbacks siguientes. Back también cancela y vuelve a HOME.

La app usa una instancia Godot persistente y un PCK preparado durante el build desde los assets Android. El autoload iOS implementa la interfaz del plugin Android por mailbox JSON; los contratos Swift validan los resultados y el progreso.

## Referencias iOS

- [MultiplayerSetupDomain.swift](<../Aprendizaje Vial/Aprendizaje Vial/MultiplayerSetupDomain.swift>) y [MiniGameSelectionDomain.swift](<../Aprendizaje Vial/Aprendizaje Vial/MiniGameSelectionDomain.swift>).
- [IndividualPlaces.swift](<../Aprendizaje Vial/Aprendizaje Vial/IndividualPlaces.swift>), [IndividualPlaceProgression.swift](<../Aprendizaje Vial/Aprendizaje Vial/IndividualPlaceProgression.swift>), y [CupGameplayDomain.swift](<../Aprendizaje Vial/Aprendizaje Vial/CupGameplayDomain.swift>).
- [Pruebas unitarias de contratos](<../Aprendizaje Vial Tests/ExecutionCompositionTests.swift>).
