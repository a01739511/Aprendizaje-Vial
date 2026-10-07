# Límite de Godot

Este checkpoint iOS **no incluye el Framework Godot**, bridge, escenas ni PCK de minijuegos. El contenido del placeholder es sólo la superficie blanca con el rótulo `Gameplay` y acciones temporales; iniciar la copa no implica que un minijuego corra.

Los seams nativos `GameplayHosting` y `CupGameplayHosting` permiten entregar contextos versionados y resultados al `AppComposition`. Las implementaciones actuales son coordinadores placeholder. Mantienen la política de resultados, liberación y salida sin vincular el cliente a un motor externo. No añaden escenas, puntuación acumulada, recap ni podio.

La evidencia local es `testIOSBundleKeepsGodotAndRealMinigameArtifactsOutsideCheckpoint`, los tests de protocolo de copa y los XCUITest del placeholder. Android contiene un host Godot y un PCK, pero eso es referencia de alcance y no código que se deba portar en PS‑15.

Una futura integración requiere un alcance aprobado separado, evaluación del framework/licencias, API de ciclo de vida y pruebas de artefactos. No se infiere el comportamiento interno del PCK a partir del seam iOS.

Referencias iOS: [hosts](<../Aprendizaje Vial/Aprendizaje Vial/GameplayHosting.swift>) y [host de copa](<../Aprendizaje Vial/Aprendizaje Vial/CupGameplayHosting.swift>); [test de frontera](<../Aprendizaje Vial Tests/ExecutionCompositionTests.swift>). Decisión: [ADR 0003](adr/0003-future-godot-seam.md).
