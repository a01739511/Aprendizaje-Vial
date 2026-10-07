# Audio y movimiento

## Audio

`AudioSessionController` inicia música sólo después de la intro, respeta el toggle, el destino actual y el ciclo de vida de la escena. En HOME, mapa, setup y selector se permite música; intro y gameplay individual/de copa la mantienen detenida. Al pausar guarda posición y al reanudar retoma la misma pista. Interrupciones del sistema pasan por la misma política. El test confirma que eventos repetidos no duplican salida y que música deshabilitada suprime SFX.

Recursos fijados: `stroll_through_the_grand_plaza.mp3` SHA-256 `158574374945851E811A83529530BA74E131B19B6DA270B56AC0B12675D1BFDC`; `button_press.wav` SHA-256 `9686CEA1F6574842217A7433CB08AFD9E46D8F7FEC7D0E87595D6FEE4A8C6A12`. La salida se abstrae con `SessionAudioOutput`; los tests usan una salida silenciosa o registradora y no reproducen sonido perceptible.

Las acciones habilitadas emiten una señal de confirmación antes de una acción; las deshabilitadas no generan SFX ni navegan. INFO solicita `https://www.fundacionado.org/` y presenta el fallback si el launcher informa que no pudo abrir.

## Movimiento

`MotionProfileResolver` da prioridad a Reduce Motion → OFF; en otro caso Low Power → REDUCED, y default FULL. OFF afecta al fondo ambiental móvil de HOME; no elimina la intro ni el fade intro–HOME. La intro dura 1680 ms, usa viewbox 1920×1080, presenta frame blanco final y llama una vez al completar; el fade dura 420 ms.

Consumers/tokens profile-aware comprobados: `ContentFadeIn` 220 ms; `Selection` 220 ms; `PopupTransition` 150 ms; `MusicMuteLine` 143 ms; `HomeCornerReentry` 500 ms y distancia 1; `MiniGamePlayGuidanceTransition` 220 ms y distancia 32. El único timeout no animado listado es `MiniGamePlayGuidanceTimeout` de 2.5 s. La prueba `testAndroidMotionContractListsExactProfileConsumersAndAnimationTokens` guarda esta lista.

Fuentes: [AudioSession.swift](<../Aprendizaje Vial/Aprendizaje Vial/AudioSession.swift>), [IntroMotion.swift](<../Aprendizaje Vial/Aprendizaje Vial/IntroMotion.swift>) y [tests de audio/motion](<../Aprendizaje Vial Tests/ExecutionCompositionTests.swift>). Rutas de prueba por contrato: [trazabilidad](traceability.md#intro-motion).
