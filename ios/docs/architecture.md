# Arquitectura

## Composición y estado

`Aprendizaje_VialApp` crea una sola instancia viva de `AppComposition` como `StateObject` y entrega la misma instancia a `ContentView`. La composición posee la ruta, overlays, configuración del jugador, selección, progresión individual, controlador de copa y el `AudioSessionController`. Al destruirse libera los hosts activos y cierra la sesión de audio. No serializa estado.

`AppDependencies` concentra los límites reemplazables por pruebas: salida de audio, señal SFX, apertura de URL y semilla aleatoria. Las dependencias de UI test usan salida de audio silenciosa y semilla fija; no cambian el comportamiento de producción.

## Separación

| Capa | Dueño en iOS | Responsabilidad |
| --- | --- | --- |
| Composición y navegación | `AppComposition` | Rutas permitidas, overlays, ciclo de vida y unión de dominios. |
| Políticas y modelos | `MultiplayerSetupDomain`, `MiniGameSelectionDomain`, `CupGameplayDomain`, `IndividualPlaceProgression` | Validación determinista fuera de SwiftUI. |
| Presentación | `ContentView`, `HomeScreen`, vistas de mapa y popup | Interacción, accesibilidad y layout adaptable. |
| Recursos de mapa | `IllustratedMapRendererModel`, stores y coordinador | Decode fuera del hilo principal, selección/carga de tiles y publicación de snapshots. |
| Runtime de juego | `GodotGameplayHost`, `GodotEmbeddedViewController`, `GodotProtocolBridge.gd` | Runtime persistente, PCK, mailbox versionado y hosts de resultados individuales/de copa. |
| Límites externos | `SessionAudioOutput`, `GameplayHosting`, `CupGameplayHosting`, `AppDependencies` | Audio, URLs y hosts reemplazables; UI tests usan fakes y no inicializan Godot. |

```mermaid
flowchart TD
    App[Aprendizaje_VialApp / StateObject] --> C[AppComposition]
    C --> R[AppRoute y estado en memoria]
    C --> D[Dominios: lugares, setup, selección, copa]
    C --> A[AudioSessionController]
    C --> H[GameplayHosting / CupGameplayHosting]
    H --> G[Instancia Godot persistente]
    G --> P[PCK Android + autoload iOS]
    G <--> B[Mailbox JSON del sandbox]
    V[ContentView y features SwiftUI] --> C
    V --> M[Renderer del mapa]
    M --> P[Paquete de recursos versionado]
```

## Límites de mantenimiento

- Cambiar una regla pura en su dominio y su XCTest, no en una vista.
- Cambiar navegación en `AppComposition` y conservar la matriz de destinos probados.
- Cambiar datos de mapa mediante el [pipeline de assets](asset-pipeline.md), no editando tiles manualmente.
- Mantener una sola vista y un solo runtime Godot por proceso; conservar navegación, progresión y validación de resultados bajo los contratos Swift. Ver [integración Godot](godot-boundary.md).

Fuentes locales: [AppComposition.swift](<../Aprendizaje Vial/Aprendizaje Vial/AppComposition.swift>), [AppDependencies.swift](<../Aprendizaje Vial/Aprendizaje Vial/AppDependencies.swift>), [entrada de app](<../Aprendizaje Vial/Aprendizaje Vial/Aprendizaje_VialApp.swift>) y [pruebas de composición](<../Aprendizaje Vial Tests/ExecutionCompositionTests.swift>).
