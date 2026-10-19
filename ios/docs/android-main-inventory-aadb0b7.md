# Inventario de sincronización Android `main`

Fecha de comparación: 2026-10-14.

## Referencias verificadas

- Cuenta autenticada por GitHub CLI: `a01739511`.
- Repositorio remoto: `a01739511/Aprendizaje-Vial`.
- SHA local antes de sincronizar: `c58642d3b6297497731dd369d629716618d1750c`.
- SHA de `main` obtenido con GitHub API y confirmado tras `git fetch`: `aadb0b750d98ed1e77c39e2e67a6cf16e040a9d1`.
- Commits nuevos: `f6d2b3c` (`Android: completa intro y fade de música`) y `aadb0b7` (`Android: dissolve intro over gameplay`).
- El diff del repositorio completo coincide con el diff de `android/`: seis modificaciones, sin archivos añadidos o eliminados, 188 inserciones y 57 eliminaciones.
- Árbol Android local antes de sincronizar: `27f836af62adb33523a08cffbdac0083f404917a`.

## Diferencias nuevas entre el SHA local y el `main` remoto

### 1. `android/app/src/main/java/mx/tec/a01739511/aprendizajevial/MainActivity.kt`

- Se cambia el overlay de transición Android/Godot de una cubierta negra fija a una cubierta configurable: blanca al entrar a Godot y negra al volver a Android.
- Se separa el progreso visual del progreso de audio mediante dos animables coordinados. El fade de audio de entrada dura el fade de cubierta más los 1,680 ms de la intro; el fade de salida usa una curva lineal al entrar al juego.
- Al entrar a Godot se ejecuta `FundacionAdoIntroCanvas` encima del motor ya montado. La transición espera la finalización de la intro, presenta frames del motor detrás de la marca blanca y luego disuelve la marca sobre el minijuego.
- Al salir de Godot se conserva el fade cubierto y la pausa configurada antes de revelar Android.
- Se elimina la espera de disponibilidad del motor antes de solicitar navegación a gameplay. La solicitud pendiente se limpia cuando el destino pasa a `GAMEPLAY`.
- `GodotGameplayHost` recibe `prepareForGameplay` para montar la superficie a tamaño completo durante la preparación de la intro.
- La transición sigue serializada con `Mutex`; la limpieza cancela el overlay, el progreso de audio y la intro en `finally`.

### 2. `android/app/src/main/java/mx/tec/a01739511/aprendizajevial/core/audio/AudioSessionController.kt`

- Al salir de cualquier destino de gameplay (individual o copa) hacia un destino no-juego, la música vuelve a posición `0` y se marca como no pausada antes de reconciliar la sesión.
- Se añade la clasificación de destinos que pertenecen a gameplay.

### 3. `android/app/src/main/java/mx/tec/a01739511/aprendizajevial/core/gameplay/GodotAndroidEngineBridge.kt`

- Se añade un timeout de 30 segundos para que Godot confirme que el minijuego está listo después de iniciar un gameplay pendiente.
- Se cancela ese timeout al recibir readiness, cancelar el inicio, liberar la escena, cerrar el puente o fallar la inicialización.
- Un readiness exitoso limpia el error anterior y despacha el inicio pendiente.
- El error de prewarm e inicialización ahora pasa por una sola rutina de fallo que limpia callbacks y referencias pendientes.

### 4. `android/app/src/main/java/mx/tec/a01739511/aprendizajevial/core/navigation/GameplayPlatformTransitionPolicy.kt`

- El plan deja de llamar a sus tiempos `fadeToBlack`, `blackHold` y `fadeFromBlack`; ahora son `fadeIn`, `coverHold` y `fadeOut`, porque el color de cubierta depende de la dirección del traspaso.
- Conserva la duración derivada de la política de movimiento (75% del token de 220 ms) y las pausas de cubierta de 80 ms, 40 ms o 0 ms según el perfil.

### 5. `android/app/src/main/java/mx/tec/a01739511/aprendizajevial/ui/home/GodotGameplayHost.kt`

- Se añade `prepareForGameplay`, que monta la superficie Godot a tamaño completo antes de que la ruta ya sea gameplay, para evitar enseñar una superficie fría al terminar la intro.

### 6. `android/app/src/main/java/mx/tec/a01739511/aprendizajevial/ui/intro/FundacionAdoIntroCanvas.kt`

- La duración de 1,680 ms pasa a ser una constante interna compartible.
- Se añade `playbackSpeed`, validado como positivo y finito.
- Se añade `holdFinalArtwork`: la intro de entrada a gameplay conserva su marca final y no ejecuta el desplazamiento de salida habitual.

## Pendientes portados de la iteración anterior que vuelven al alcance

- Se incorpora la Tienda y el Inicio de sesión/guardado que antes se habían excluido explícitamente.
- Se conserva la adaptación compacta de inicio, configuración, selector y popups.
- Se conserva la edición de nombres de jugadores y la disposición en fila para uno o dos minijuegos.
- Se conserva la persistencia del ajuste de música y la integración nativa de mapas y Godot.
- Se adapta el nuevo traspaso visual/audio a SwiftUI, AVAudioSession y la superficie Godot integrada en iOS, manteniendo la lógica existente de navegación y sesiones.

## Alcance de la sincronización

La comparación completa no encontró cambios nuevos fuera de los seis archivos Android listados arriba. El checkout se adelantará al SHA remoto completo después de registrar este inventario; la implementación multiplataforma seguirá en `ios/` y conservará el trabajo iOS previo.
