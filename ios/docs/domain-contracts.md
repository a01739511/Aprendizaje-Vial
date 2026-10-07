# Contratos de dominio

## Lugares y progreso individual

El manifest contiene G2 `ESCUELA` (`cruza-calle`, bounds 9388,2412,512,512), G9 `Laguna urbana` (`puntos-calma`, bounds 2413,8285,512,512) y G11 `Lugar G11` (`frena-tiempo`, bounds 14304,9003,512,512). Cada lugar tiene los niveles `nivel-1` a `nivel-5`. G2 inicia desbloqueado; terminar sus cinco niveles desbloquea G9 y terminar los de G9 desbloquea G11. Sólo niveles completados y el siguiente son seleccionables.

Una selección produce contexto individual versión 1 con sesión, lugar, juego, nivel y dificultad. El progreso sólo acepta `COMPLETED` del contexto activo, con identidad y contrato coincidentes y sin error. Cancelación, error, duplicado, sesión ajena, lanzamiento anterior o contexto mal formado no acreditan nivel. El progreso conserva el máximo completado y se mantiene únicamente en memoria.

## Multijugador y selección

Valores permitidos: 2, 3 o 4 jugadores; `NO_TEAMS` o `TEAMS`; 1, 3 o 5 rondas. El orden fijo de asientos es P1 abajo-derecha, P2 arriba-izquierda, P3 arriba-derecha y P4 abajo-izquierda. En equipos, P1/P3 están a la derecha y P2/P4 a la izquierda.

El catálogo contiene doce IDs versionados: tres de Memorama, tres de Cruza la calle, tres de Puntos de calma y tres de Frena a tiempo. La selección elimina IDs desconocidos y duplicados, conserva el orden recibido, limita la cantidad y permite jugar sólo con el número de rondas exacto. El selector de azar iOS es reproducible para igual entrada y semilla; las pruebas actuales no fijan una secuencia compartida Kotlin/Swift.

## Protocolo de copa

`CupGameLaunchContext` es versión 1; contiene sesión, juego, flujo multijugador, modo, roster ordenado, ronda/total, dificultad y semilla. Una ronda completada válida avanza inmediatamente. La última vuelve a configuración, sin recap, podio o agregado de marcador. Resultado duplicado, ajeno, anterior/futuro, estado ERROR o puntos fuera del roster se rechazan. CANCELLED de la ronda activa cancela la copa e invalida callbacks siguientes. Salida temporal va a setup; Back va a HOME.

El host placeholder muestra `Gameplay`; no ejecuta una actividad de minijuego. El protocolo y el host son límites preparados para reemplazo futuro, no prueba de que exista un motor integrado.

## Referencias iOS

- [MultiplayerSetupDomain.swift](<../Aprendizaje Vial/Aprendizaje Vial/MultiplayerSetupDomain.swift>) y [MiniGameSelectionDomain.swift](<../Aprendizaje Vial/Aprendizaje Vial/MiniGameSelectionDomain.swift>).
- [IndividualPlaces.swift](<../Aprendizaje Vial/Aprendizaje Vial/IndividualPlaces.swift>), [IndividualPlaceProgression.swift](<../Aprendizaje Vial/Aprendizaje Vial/IndividualPlaceProgression.swift>), y [CupGameplayDomain.swift](<../Aprendizaje Vial/Aprendizaje Vial/CupGameplayDomain.swift>).
- [Pruebas unitarias de contratos](<../Aprendizaje Vial Tests/ExecutionCompositionTests.swift>).
