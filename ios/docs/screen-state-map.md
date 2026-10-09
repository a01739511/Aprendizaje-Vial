# Mapa de pantallas y estado

`AppRoute` contiene sólo `home`, `individual`, `individualGameplay`, `multiplayerSetup`, `miniGames` y `cupGameplay`. INFO es un overlay sobre el destino actual. La composición rechaza saltos fuera del grafo permitido.

| Estado/ruta | Entrada | Salida | Estado que conserva o restablece |
| --- | --- | --- | --- |
| Intro sobre HOME | Inicio de la app | Completa tras el frame blanco final | Intro de 1 680 ms; el callback sólo ocurre una vez. |
| HOME | Fin de intro / Back | Individual, configuración multijugador, INFO | Música habilitada por defecto; INFO conserva destino. |
| Individual | HOME | Back a HOME, popup de lugar | Progreso vive en `AppComposition` mientras viva esa composición. |
| Gameplay individual | Nivel seleccionable | `Finalizar gameplay` vuelve al mapa; Back también vuelve al mapa | Host individual activo; un resultado válido puede completar progreso. |
| Configuración multijugador | HOME | Back a HOME; siguiente a selección | Entrar desde HOME restablece 2 jugadores, sin equipos y 2 rondas. El catálogo actual ofrece 1 o 2 rondas. |
| Selección de juegos | Configuración válida | Back conserva setup; JUGAR inicia copa | Selección ordenada, única y de cantidad exacta para el total de rondas. |
| Gameplay de copa | Primera ronda seleccionada | Back cancela y va a HOME; al completar o finalizar vuelve a HOME | Mantiene contexto de ronda, jugadores y audio detenido mientras está activo. Al salir, se reinicia la configuración multijugador. |
| INFO | Acción INFO desde HOME | Cerrar restaura HOME | No sustituye la ruta ni reinicia estado. |

`handleBack()` cierra primero INFO o un popup de lugar. Después aplica la ruta padre: mapa/configuración a HOME, gameplay individual al mapa, selector a configuración y gameplay de copa a HOME cancelando la sesión. Una composición nueva empieza vacía; la recreación de una vista con la misma composición no crea otro dueño de estado.

## Grafo verificado

```mermaid
stateDiagram-v2
    [*] --> HOME: intro termina
    HOME --> INDIVIDUAL
    INDIVIDUAL --> GAMEPLAY_INDIVIDUAL: nivel válido
    GAMEPLAY_INDIVIDUAL --> INDIVIDUAL: finalizar / back
    HOME --> MULTIPLAYER_SETUP
    MULTIPLAYER_SETUP --> MINIGAMES: configuración válida
    MINIGAMES --> CUP_GAMEPLAY: selección válida
    CUP_GAMEPLAY --> HOME: completar / finalizar / Back / cancelación
    MINIGAMES --> MULTIPLAYER_SETUP: back
    MULTIPLAYER_SETUP --> HOME: back
    INDIVIDUAL --> HOME: back
```

Fuentes: [política de composición](<../Aprendizaje Vial/Aprendizaje Vial/AppComposition.swift>) y [pruebas de navegación/estado](<../Aprendizaje Vial Tests/ExecutionCompositionTests.swift>). El listado de tests vinculados por contrato está en [trazabilidad](traceability.md).
