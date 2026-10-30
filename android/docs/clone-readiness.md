# Checkpoint Android 1 para clonación iOS

> Histórico: este checkpoint describe el estado registrado el 2026-10-01.
> La integración actual de Godot y los minijuegos se documenta en
> [`godot-boundary.md`](godot-boundary.md); esta guía no describe el estado
> actual del runtime.

## Estado

Este documento fija el comportamiento de Android que debe clonarse en la
primera versión iOS. El checkpoint corresponde al Android actual después de
quitar sus pantallas propias de recapitulación y podio. La revisión física del
APK actualizado sigue siendo el gate final de aceptación del director.

La clonación tiene que reproducir todas las superficies y recorridos accesibles
de este checkpoint. Swift y SwiftUI deben usar la organización nativa de iOS;
no deben copiar la estructura Kotlin. El contrato de producto, el contenido y
los resultados visibles sí deben coincidir con Android.

## Alcance exacto del checkpoint

- Cliente para Fundación ADO, orientado a niñas, niños y adolescentes de 5 a
  15 años.
- Pantalla horizontal en tabletas y móviles. La composición debe adaptarse a
  ambas sin revelar que una clase de tamaño fue prioritaria.
- Intro, HOME, overlay informativo de Fundación ADO, mapa individual,
  selección de lugar y nivel, configuración multijugador, selector de juegos,
  host de gameplay y controles actualmente visibles.
- Flujos individual y multijugador; 2–4 jugadores, con o sin equipos. Las
  rondas usan los puntos configurados (1, 3 y 5 por defecto) y completan los
  valores intermedios cuando el catálogo disponible no alcanza el siguiente
  punto; con los dos minijuegos actuales se ofrecen 1 y 2 rondas.
- Progreso y ajustes en memoria. Una ejecución nueva parte de valores iniciales;
  no hay backend, autenticación de producción ni persistencia.
- Audio, controles, transición, políticas de movimiento y estado de lifecycle
  observables actualmente en Android.
- El host visible de juego conserva el placeholder de Android y el límite de
  conexión Godot existente. Este checkpoint no integra el Framework Godot ni
  minijuegos reales.
- Una copa avanza directamente a la ronda siguiente al aceptar el resultado;
  al terminar la última ronda vuelve a la configuración multijugador. La salida
  temporal del placeholder vuelve a configuración. Back/Escape durante una
  copa cancela y vuelve a HOME.
- No existen pantallas Android de recapitulación o podio en este checkpoint.
  Android tampoco acumula marcador total ni decide la presentación final.
- No agregar accesos visibles a STORE o LOGIN: actualmente no se alcanzan desde
  el recorrido normal de HOME.

## Fuente de verdad Android

El agente de implementación debe leer esta documentación completa antes de
codificar:

- [Pantallas, recorridos y estado](screens-flows.md)
- [Arquitectura y contexto](architecture.md)
- [Catálogo de sistemas y contratos](systems-contracts.md)
- [Audio, animación y controles](audio-animation-controls.md)
- [Contrato responsive](responsive.md)
- [Límite Android–Godot](godot-boundary.md)
- [Glosario](glossary.md)
- [Matriz de trazabilidad](traceability.md)
- [Contratos de core](../app/src/main/java/mx/tec/a01739511/aprendizajevial/core/CONTRACTS.md)

Cuando un detalle no esté descrito, el código y las pruebas Android son la
referencia. No inventar pantallas ni comportamientos para rellenar huecos.

## Límites para esta clonación

- El Android de este checkout es referencia de solo lectura durante la
  implementación iOS.
- Solo modificar `ios/`. No editar Android, Godot ni documentación fuera de
  `ios/` durante el plan de clonación.
- No integrar Framework, escenas, minijuegos ni PCK nuevo de Godot.
- No agregar persistencia, backend, login funcional, firmas ni publicación.
- Mantener el identificador iOS del proyecto existente salvo que un requisito
  comprobado exija otro; no convertir el ID Android en el Bundle ID iOS.
- No exponer rutas Android que no tienen acceso visible en producción.

## Gate para iniciar y declarar completa la clonación

Antes de iniciar, comprobar que el checkout local `ios/` corresponde al SHA
GitHub especificado en el plan TDD. Antes de declararla completa, el agente
debe probar cada criterio del plan, actualizar la documentación iOS y revisar
el diff para confirmar que solo cambió `ios/`.

El APK Android posterior a esta limpieza necesita una comprobación nueva en
emulador y dispositivo físico: arranque, orientación horizontal, intro, HOME,
mapa y popups, progresión individual, configuración y selección multijugador,
avance entre rondas, salida/cancelación, audio, movimiento reducido y tamaños
de tablet/móvil. Las pruebas anteriores a este cambio no reemplazan esa
comprobación.

## Evidencia y pendientes que no alteran el alcance del clone

- El host Godot Android y su protocolo v1 se conservan. Todos los IDs del
  catálogo seleccionable y el ID diagnóstico apuntan al tracer; la pantalla
  visible conserva el overlay placeholder. Esto no demuestra que haya
  minijuegos educativos finales.
- La presencia y el empaquetado del PCK se documentan en
  [godot-boundary.md](godot-boundary.md); no se inspecciona ni se sustituye en
  este checkpoint.
- La firma de distribución Android se difiere.
- La verificación manual física del APK actualizado queda a cargo del director
  antes de aceptar el checkpoint.

Para preparar una clonación posterior al desarrollo real de los minijuegos, se
deberá fijar un checkpoint Android nuevo y elaborar otra matriz de paridad. El
plan actual cubre solo este primer clone.
